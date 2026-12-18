package com.example.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.sources.youtubeProvider
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import androidx.media3.common.MediaItem
import androidx.room.withTransaction
import com.example.data.MusicDatabase
import com.example.data.MusicRepository
import com.example.sources.YouTubeAudio
import kotlinx.coroutines.*
import android.content.Context

internal class YouTubeHistory(context: Context, private val db: MusicDatabase) {
    private val repository = MusicRepository(context.applicationContext, db.musicDao())
    private val prefs = context.getSharedPreferences("tometo_profile", Context.MODE_PRIVATE)
    private var lastId: String? = null

    fun transition() { lastId = null }

    fun started(item: MediaItem, duration: Long, playing: Boolean): Job? {
        if (!playing || lastId == item.mediaId) return null
        val id = YouTubeAudio.idForMedia(item.localConfiguration?.uri?.toString() ?: return null) ?: return null
        if (item.mediaId != "yt_$id") return null
        lastId = item.mediaId
        if (prefs.getBoolean("private", false)) return null
        val metadata = item.mediaMetadata
        val track = YouTubeAudio.track(id, metadata.title?.toString().orEmpty(),
            metadata.artist?.toString().orEmpty(), duration)
        // Finish the short disk write even if Android releases the session.
        return writes.launch {
            try {
                db.withTransaction {
                    repository.rememberYouTube(track)
                    repository.recordPlay(track.id)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { android.util.Log.w("Tometo", "Could not save playback history", e) }
        }
    }

    private companion object {
        val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Media3 calls the resolver on its loader thread. Never put an expiring URL in a MediaItem.
        val sources = ResolvingDataSource.Factory(DefaultDataSource.Factory(this), AudioResolver(youtubeProvider))
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(sources))
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val history = YouTubeHistory(applicationContext, MusicDatabase.getInstance(applicationContext))
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                val changed = events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
                if (changed) history.transition()
                if (changed || events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                    val item = player.currentMediaItem ?: return
                    history.started(item, player.duration, player.isPlaying)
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

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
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
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
