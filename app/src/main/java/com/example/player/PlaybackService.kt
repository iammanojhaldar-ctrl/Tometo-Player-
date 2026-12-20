package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.room.withTransaction
import com.example.MainActivity
import com.example.data.MusicDatabase
import com.example.data.MusicRepository
import com.example.sources.YouTubeAudio
import com.example.sources.youtubeProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*

internal class YouTubeHistory(context: Context, private val db: MusicDatabase) {
    private val repository = MusicRepository(context.applicationContext, db.musicDao())
    private val prefs = context.getSharedPreferences("tometo_profile", Context.MODE_PRIVATE)
    private var lastId: String? = null
    private var savedId: String? = null
    private var pending: Job? = null

    private fun persist(block: suspend () -> Unit): Job {
        val previous = pending
        return writes.launch {
            try {
                previous?.join()
                if (!prefs.getBoolean("private", false)) block()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { android.util.Log.w("Tometo", "Could not save playback history", e) }
        }.also { pending = it }
    }

    fun checkpoint(id: String?, position: Long, duration: Long): Job? {
        if (prefs.getBoolean("private", false)) { savedId = null; return null }
        if (id == null || id != savedId) return null
        val played = System.currentTimeMillis()
        val safe = if (position < 1000 || duration > 5000 && position >= duration - 3000) 0L else position
        return persist {
            db.musicDao().updatePlaybackPosition(id, safe, played)
        }
    }

    fun transition() { lastId = null; savedId = null }

    fun started(item: MediaItem, duration: Long, playing: Boolean): Job? {
        if (!playing || lastId == item.mediaId) return null
        val uri = item.localConfiguration?.uri ?: return null
        val id = YouTubeAudio.idForMedia(uri.toString())
        if (id != null) {
            if (item.mediaId != "yt_$id") return null
        } else if (uri.scheme != "content" ||
            !(item.mediaId.startsWith("ms_") || item.mediaId.startsWith("saf_"))) return null
        lastId = item.mediaId
        if (prefs.getBoolean("private", false)) return null
        val metadata = item.mediaMetadata
        savedId = item.mediaId
        val track = id?.let { YouTubeAudio.track(it, metadata.title?.toString().orEmpty(),
            metadata.artist?.toString().orEmpty(), duration) }
        return persist {
            db.withTransaction {
                if (item.mediaId.startsWith("saf_") &&
                    db.musicDao().importedIdForUri(uri.toString()) != item.mediaId) return@withTransaction
                if (track != null) repository.rememberYouTube(track)
                repository.recordPlay(item.mediaId)
            }
        }
    }

    private companion object {
        val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

class PlaybackService : MediaSessionService() {

    companion object {
        const val COMMAND_SET_SLEEP_TIMER = "com.example.player.COMMAND_SET_SLEEP_TIMER"
        const val EXTRA_SLEEP_TIMER_MINUTES = "sleep_timer_minutes"
        const val EXTRA_SLEEP_END_EPOCH_MS = "sleep_end_epoch_ms"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null
    private var checkpointJob: Job? = null
    private var mediaSession: MediaSession? = null
    private lateinit var history: YouTubeHistory
    private val account by lazy { getSharedPreferences("gemini_secret", Context.MODE_PRIVATE) }
    private val switchProfile = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, field ->
        if (field == "uid") {
            mediaSession?.player?.apply {
                stop()
                clearMediaItems()
            }
            sleepTimerJob?.cancel()
            history = YouTubeHistory(applicationContext, MusicDatabase.getInstance(applicationContext))
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Media3 calls the resolver on its loader thread. Never put an expiring URL in a MediaItem.
        val sources = ResolvingDataSource.Factory(DefaultDataSource.Factory(this), AudioResolver(youtubeProvider))
        val player = ExoPlayer.Builder(this, MeteredRenderers(this))
            .setMediaSourceFactory(DefaultMediaSourceFactory(sources))
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .build()

        history = YouTubeHistory(applicationContext, MusicDatabase.getInstance(applicationContext))
        account.registerOnSharedPreferenceChangeListener(switchProfile)
        player.addListener(object : Player.Listener {
            private var lastDuration = 0L

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId) {
                    history.checkpoint(oldPosition.mediaItem?.mediaId, oldPosition.positionMs, lastDuration)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                checkpointJob?.cancel()
                checkpointJob = if (!isPlaying) null else serviceScope.launch {
                    while (isActive && player.isPlaying) {
                        delay(5000)
                        if (player.isPlaying) history.checkpoint(player.currentMediaItem?.mediaId,
                            player.currentPosition,player.duration)
                    }
                }
            }

            override fun onEvents(player: Player, events: Player.Events) {
                val changed = events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
                if (changed) history.transition()
                lastDuration = player.duration
                val item = player.currentMediaItem ?: return
                if (changed || events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                    history.started(item, player.duration, player.isPlaying)
                }
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) ||
                    events.contains(Player.EVENT_POSITION_DISCONTINUITY) ||
                    player.playbackState == Player.STATE_ENDED) {
                    history.checkpoint(item.mediaId,
                        if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition, player.duration)
                }
            }
        })
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sleepTimerCommand = SessionCommand(COMMAND_SET_SLEEP_TIMER, Bundle.EMPTY)
        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                if (controller.uid != android.os.Process.myUid()) {
                    if (!controller.isTrusted) return MediaSession.ConnectionResult.reject()
                    val transport = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        .remove(Player.COMMAND_SET_MEDIA_ITEM)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailablePlayerCommands(transport)
                        .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS)
                        .build()
                }
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(sleepTimerCommand)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == COMMAND_SET_SLEEP_TIMER) {
                    if (controller.uid != android.os.Process.myUid())
                        return Futures.immediateFuture(SessionResult(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED))
                    val minutes = args.getInt(EXTRA_SLEEP_TIMER_MINUTES, -1)
                    if (minutes !in 0..1440)
                        return Futures.immediateFuture(SessionResult(androidx.media3.session.SessionError.ERROR_BAD_VALUE))
                    updateSleepTimer(minutes)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(callback)
            .build()
    }

    private fun updateSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            mediaSession?.setSessionExtras(Bundle.EMPTY)
            return
        }
        val endEpochMs = System.currentTimeMillis() + minutes * 60_000L
        mediaSession?.setSessionExtras(
            Bundle().apply { putLong(EXTRA_SLEEP_END_EPOCH_MS, endEpochMs) }
        )
        sleepTimerJob = serviceScope.launch {
            val delayMs = (endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(delayMs)
            mediaSession?.player?.pause()
            mediaSession?.setSessionExtras(Bundle.EMPTY)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        account.unregisterOnSharedPreferenceChangeListener(switchProfile)
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        serviceScope.cancel()
        mediaSession?.run {
            history.checkpoint(player.currentMediaItem?.mediaId, player.currentPosition, player.duration)
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
