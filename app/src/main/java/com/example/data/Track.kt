package com.example.data

import androidx.annotation.DrawableRes

enum class AudioSourceType {
    BUNDLED,
    DEVICE_MEDIA_STORE,
    IMPORTED_DOCUMENT,
    ONLINE
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class EqPreset(val label: String, val bandOffsetsDb: List<Int>) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0)),
    TOMATO_BASS("Tomato Bass", listOf(5, 3, 0, 1, 2)),
    WARM_VINYL("Warm Vinyl", listOf(3, 2, 1, -1, -2)),
    VOCAL_CLARITY("Vocal Lift", listOf(-2, 0, 4, 3, 1)),
    LATE_NIGHT("Late Night", listOf(2, 1, 0, 2, 3))
}

enum class LibraryFilter(val label: String) {
    DEVICE("Phone"),
    IMPORTED("Imported"),
    ONLINE("YouTube"),
    FAVORITES("Favorites")
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val uriString: String,
    val artworkUriString: String? = null,
    @DrawableRes val fallbackCoverRes: Int? = null,
    val sourceType: AudioSourceType = AudioSourceType.DEVICE_MEDIA_STORE,
    val isFavorite: Boolean = false,
    val waveform: List<Int> = emptyList(),
    val lastPositionMs: Long = 0L,
    // Keep local export identities stable when display tags are cleaned up.
    val originalTags: Pair<String,String>? = null
)

data class PlaylistWithTracks(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val tracks: List<Track>
)

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val canSkipNext: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 0.68f,
    val isMuted: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqSupported: Boolean = true,
    val sleepTimerRemainingMs: Long? = null,
    val isControllerReady: Boolean = false,
    val audioSessionId: Int = 0
)

fun formatDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
