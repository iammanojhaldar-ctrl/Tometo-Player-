package com.example.player

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.AudioSourceType
import com.example.data.EqPreset
import com.example.data.PlaybackUiState
import com.example.data.RepeatMode
import com.example.data.Track
import com.example.sources.YouTubeAudio
import com.example.sources.localQueue
import com.example.sources.youtubeProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.data.isAutomaticMusic

private const val TAG = "MusicPlayerController"

class MusicPlayerController(
    private val context: Context,
    private val onPlaybackFailure: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var equalizer: Equalizer? = null
    private var positionJob: Job? = null
    private var sleepTimerUiJob: Job? = null
    private var trackCatalogById: Map<String, Track> = emptyMap()
    private var lastOrderedTracks: List<Track> = emptyList()
    private var lastNonZeroVolume: Float = 0.68f

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            syncSleepTimerFromExtras(extras)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            val track = _state.value.currentTrack
            val online = track?.sourceType == AudioSourceType.ONLINE
            val video = track?.uriString?.let(YouTubeAudio::idForMedia)
            if (video != null) youtubeProvider?.invalidate(video)
            onPlaybackFailure(when {
                video != null -> com.example.sources.SOURCE_DOWN
                online -> "Stream unavailable. Retry or open Library → Phone."
                else -> "Could not play this file. Check file access."
            })
            stopPositionPolling()
            syncFromPlayer()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromPlayer()
            if (isPlaying) {
                startPositionPolling()
            } else {
                stopPositionPolling()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
            if (playbackState == Player.STATE_ENDED) {
                stopPositionPolling()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = mapRepeatMode(repeatMode)) }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            _state.update { it.copy(audioSessionId = audioSessionId) }
            attachEqualizer(audioSessionId)
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                controller.volume = if (_state.value.isMuted) 0f else _state.value.volume
                _state.update { it.copy(isControllerReady = true) }
                syncSleepTimerFromExtras(controller.sessionExtras)
                if (controller.mediaItemCount == 0 && lastOrderedTracks.isNotEmpty()) {
                    prepareInitialQueue(lastOrderedTracks)
                } else {
                    syncFromPlayer()
                }
                if (controller.isPlaying) {
                    startPositionPolling()
                }
            }.onFailure { e ->
                Log.e(TAG, "Failed to connect MediaController", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateCatalog(tracks: List<Track>) {
        lastOrderedTracks = localQueue(tracks).filter { it.isAutomaticMusic() }
        val merged = trackCatalogById.toMutableMap()
        tracks.forEach { merged[it.id] = it }
        // Remove stale imported tracks that are no longer in the repository catalog
        val currentIds = tracks.mapTo(mutableSetOf()) { it.id }
        merged.keys.removeAll { id ->
            id.startsWith("saf_") && id !in currentIds
        }
        trackCatalogById = merged
        val controller = mediaController
        if (controller != null && controller.mediaItemCount == 0 && lastOrderedTracks.isNotEmpty()) {
            prepareInitialQueue(lastOrderedTracks)
        } else {
            syncFromPlayer()
        }
    }

    private fun prepareInitialQueue(tracks: List<Track>) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        controller.setMediaItems(tracks.map { it.toMediaItem() }, 0, 0L)
        controller.prepare()
        syncFromPlayer()
    }

    fun playTrack(track: Track, queue: List<Track>, startPositionMs: Long = 0L) {
        val controller = mediaController ?: return
        val baseQueue = (if (queue.any { it.id == track.id }) queue else listOf(track) + queue)
            .filter { it.id == track.id || it.isAutomaticMusic() }
            .distinctBy { it.id }
        val resolvedQueue = if (baseQueue.size == 1 && track.isAutomaticMusic()) {
            val sameTypeFallback = trackCatalogById.values.filter {
                it.id != track.id && it.sourceType == track.sourceType && it.isAutomaticMusic()
            }
            (baseQueue + sameTypeFallback).distinctBy { it.id }
        } else {
            baseQueue
        }
        trackCatalogById = trackCatalogById + resolvedQueue.associateBy { it.id }
        val startIndex = resolvedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val mediaItems = resolvedQueue.map { it.toMediaItem() }

        controller.setMediaItems(mediaItems, startIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        controller.play()
        syncFromPlayer()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            val first = lastOrderedTracks.firstOrNull() ?: return
            playTrack(first, lastOrderedTracks)
            return
        }
        if (controller.isPlaying || (controller.playWhenReady && controller.playbackState == Player.STATE_BUFFERING)) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun pause() {
        mediaController?.pause()
    }

    fun resume() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0) {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val target = positionMs.coerceAtLeast(0L)
        controller.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
            return
        }
        if (controller.repeatMode == Player.REPEAT_MODE_ONE) return
        if (controller.mediaItemCount == 1 && _state.value.currentTrack?.isAutomaticMusic() == true) {
            val currentId = controller.currentMediaItem?.mediaId
            val currentType = _state.value.currentTrack?.sourceType
            val fallback = trackCatalogById.values
                .filter { it.id != currentId && it.isAutomaticMusic() && (currentType == null || it.sourceType == currentType) }
                .ifEmpty { lastOrderedTracks.filter { it.id != currentId } }
                .distinctBy { it.id }
            if (fallback.isNotEmpty()) {
                trackCatalogById = trackCatalogById + fallback.associateBy { it.id }
                controller.addMediaItems(fallback.map { it.toMediaItem() })
                controller.seekToNextMediaItem()
                controller.play()
                syncFromPlayer()
            }
            return
        }
        if (controller.mediaItemCount > 1 && controller.repeatMode == Player.REPEAT_MODE_ALL) {
            controller.seekTo(0, 0L)
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 1 && controller.repeatMode == Player.REPEAT_MODE_ALL) {
            controller.seekTo(controller.mediaItemCount - 1, 0L)
            controller.play()
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            lastNonZeroVolume = clamped
        }
        val muted = clamped <= 0.01f
        mediaController?.volume = if (muted) 0f else clamped
        _state.update { it.copy(volume = clamped, isMuted = muted) }
    }

    fun toggleMute() {
        val currentlyMuted = _state.value.isMuted || _state.value.volume <= 0.01f
        if (currentlyMuted) {
            val restored = lastNonZeroVolume.coerceIn(0.1f, 1f)
            mediaController?.volume = restored
            _state.update { it.copy(volume = restored, isMuted = false) }
        } else {
            if (_state.value.volume > 0.01f) {
                lastNonZeroVolume = _state.value.volume
            }
            mediaController?.volume = 0f
            _state.update { it.copy(volume = 0f, isMuted = true) }
        }
    }

    fun addToQueueNext(track: Track) {
        trackCatalogById = trackCatalogById + (track.id to track)
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track, listOf(track))
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        syncFromPlayer()
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount && index != controller.currentMediaItemIndex) {
            controller.removeMediaItem(index)
            syncFromPlayer()
        }
    }

    fun removeTrackByIdFromQueue(trackId: String) {
        trackCatalogById = trackCatalogById - trackId
        val controller = mediaController ?: return
        for (i in controller.mediaItemCount - 1 downTo 0) {
            if (controller.getMediaItemAt(i).mediaId == trackId) {
                if (i == controller.currentMediaItemIndex && controller.mediaItemCount == 1) {
                    controller.stop()
                    controller.clearMediaItems()
                } else {
                    controller.removeMediaItem(i)
                }
            }
        }
        syncFromPlayer()
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.play()
        }
    }

    fun applyEqualizerPreset(preset: EqPreset) {
        _state.update { it.copy(eqPreset = preset) }
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            for (band in 0 until bands) {
                val offsetDb = preset.bandOffsetsDb.getOrElse(band) { 0 }
                val targetMb = (offsetDb * 100).coerceIn(minLevel, maxLevel).toShort()
                eq.setBandLevel(band.toShort(), targetMb)
            }
            eq.enabled = preset != EqPreset.FLAT
        }.onFailure { e ->
            Log.w(TAG, "Unable to apply equalizer preset", e)
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        val safeMinutes = minutes?.takeIf { it > 0 } ?: 0
        val controller = mediaController
        if (controller != null) {
            val args = Bundle().apply {
                putInt(PlaybackService.EXTRA_SLEEP_TIMER_MINUTES, safeMinutes)
            }
            controller.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_SLEEP_TIMER, Bundle.EMPTY),
                args
            )
        }
        if (safeMinutes <= 0) {
            stopSleepTimerUiTicker()
            _state.update { it.copy(sleepTimerRemainingMs = null) }
        } else {
            startSleepTimerUiTicker(System.currentTimeMillis() + safeMinutes * 60_000L)
        }
    }

    private fun syncSleepTimerFromExtras(extras: Bundle) {
        val endEpochMs = extras.getLong(PlaybackService.EXTRA_SLEEP_END_EPOCH_MS, 0L)
        if (endEpochMs > System.currentTimeMillis()) {
            startSleepTimerUiTicker(endEpochMs)
        } else {
            stopSleepTimerUiTicker()
            _state.update { it.copy(sleepTimerRemainingMs = null) }
        }
    }

    private fun startSleepTimerUiTicker(endEpochMs: Long) {
        sleepTimerUiJob?.cancel()
        sleepTimerUiJob = scope.launch {
            while (isActive) {
                val remaining = (endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    _state.update { it.copy(sleepTimerRemainingMs = null) }
                    break
                }
                _state.update { it.copy(sleepTimerRemainingMs = remaining) }
                delay(1_000L)
            }
        }
    }

    private fun stopSleepTimerUiTicker() {
        sleepTimerUiJob?.cancel()
        sleepTimerUiJob = null
    }

    private fun attachEqualizer(audioSessionId: Int) {
        if (audioSessionId == 0) return
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = _state.value.eqPreset != EqPreset.FLAT
            }
            _state.update { it.copy(eqSupported = true) }
            applyEqualizerPreset(_state.value.eqPreset)
        }.onFailure { e ->
            Log.w(TAG, "Hardware Equalizer unavailable on this audio session", e)
            _state.update { it.copy(eqSupported = false) }
        }
    }

    private fun syncFromPlayer() {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        val queue = (0 until count).mapNotNull { idx ->
            val item = controller.getMediaItemAt(idx)
            val video = item.mediaId.removePrefix("yt_").takeIf {
                item.mediaId.startsWith("yt_") && it.matches(Regex("[a-zA-Z0-9_-]{11}"))
            }
            trackCatalogById[item.mediaId] ?: video?.let {
                YouTubeAudio.track(it, item.mediaMetadata.title?.toString().orEmpty(),
                    item.mediaMetadata.artist?.toString().orEmpty(),
                    if (idx == controller.currentMediaItemIndex) controller.duration else 0L)
            } ?: Track(
                id = item.mediaId,
                title = item.mediaMetadata.title?.toString() ?: "Unknown Track",
                artist = item.mediaMetadata.artist?.toString() ?: "Unknown Artist",
                album = item.mediaMetadata.albumTitle?.toString() ?: "",
                genre = "Audio",
                durationMs = controller.duration.takeIf { it > 0L } ?: 0L,
                uriString = item.localConfiguration?.uri?.toString().orEmpty()
            )
        }
        val currentIdx = controller.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = queue.getOrNull(currentIdx)
        val duration = controller.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        _state.update { prev ->
            prev.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = mapRepeatMode(controller.repeatMode)
            )
        }
    }

    private fun startPositionPolling() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val dur = controller.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = dur,
                            isBuffering = controller.playbackState == Player.STATE_BUFFERING
                        )
                    }
                }
                val power = context.getSystemService(android.os.PowerManager::class.java)
                delay(when { power?.isInteractive == false -> 1500L; power?.isPowerSaveMode == true -> 500L; else -> 150L })
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun mapRepeatMode(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
        artworkUriString?.let { metadataBuilder.setArtworkUri(Uri.parse(it)) }

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun release() {
        stopPositionPolling()
        // Only stop the UI ticker; the actual sleep timer stays alive inside PlaybackService.
        stopSleepTimerUiTicker()
        runCatching { equalizer?.release() }
        equalizer = null
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        scope.cancel()
    }
}
