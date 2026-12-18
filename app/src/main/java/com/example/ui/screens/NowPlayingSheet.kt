package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EqPreset
import com.example.data.PlaybackUiState
import com.example.data.RepeatMode
import com.example.data.Track
import com.example.data.formatDuration
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.LocalTometoPalette

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onOpenVoiceDj: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val track = playbackState.currentTrack

    var showEqSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val liveFraction = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val displayedFraction = if (isScrubbing) scrubPositionFraction else liveFraction
    val displayedPositionMs = (displayedFraction * durationMs).toLong()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors = palette.canvasColors))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.accent5.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_screen")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 640.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("now_playing_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse player",
                            tint = palette.text15,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "NOW PLAYING",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent5
                        )
                        if (track != null && track.album.isNotBlank()) {
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenVoiceDj,
                        modifier = Modifier.testTag("now_playing_voice_dj_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.primary20.copy(alpha = 0.35f))
                                .border(1.dp, palette.accent5, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.action_voice_dj),
                                tint = palette.accent5,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            AlbumArtwork(
                                track = track,
                                isSpinningVinyl = true,
                                isPlaying = playbackState.isPlaying,
                                modifier = Modifier.size(260.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1.2f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            TrackMetadataRow(
                                track = track,
                                onToggleFavorite = { track?.let(onToggleFavorite) },
                                onAddToPlaylist = { track?.let(onAddToPlaylist) }
                            )
                            WaveformAndScrubber(
                                playbackState = playbackState,
                                displayedFraction = displayedFraction,
                                displayedPositionMs = displayedPositionMs,
                                onScrubChange = { frac ->
                                    isScrubbing = true
                                    scrubPositionFraction = frac
                                },
                                onScrubFinished = {
                                    onSeekTo((scrubPositionFraction * durationMs).toLong())
                                    isScrubbing = false
                                }
                            )
                            TransportControlsRow(
                                playbackState = playbackState,
                                onToggleShuffle = onToggleShuffle,
                                onSkipPrevious = onSkipPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onCycleRepeat = onCycleRepeat
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AlbumArtwork(
                            track = track,
                            isSpinningVinyl = true,
                            isPlaying = playbackState.isPlaying,
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .size(240.dp)
                        )

                        TrackMetadataRow(
                            track = track,
                            onToggleFavorite = { track?.let(onToggleFavorite) },
                            onAddToPlaylist = { track?.let(onAddToPlaylist) }
                        )

                        WaveformAndScrubber(
                            playbackState = playbackState,
                            displayedFraction = displayedFraction,
                            displayedPositionMs = displayedPositionMs,
                            onScrubChange = { frac ->
                                isScrubbing = true
                                scrubPositionFraction = frac
                            },
                            onScrubFinished = {
                                onSeekTo((scrubPositionFraction * durationMs).toLong())
                                isScrubbing = false
                            }
                        )

                        TransportControlsRow(
                            playbackState = playbackState,
                            onToggleShuffle = onToggleShuffle,
                            onSkipPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onCycleRepeat = onCycleRepeat
                        )
                    }
                }

                // Bottom Utility Bar (Speed, EQ, Sleep Timer, Queue)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                    val nextSpeed = speeds[(speeds.indexOfFirst { it == playbackState.playbackSpeed } + 1) % speeds.size]
                    UtilityPillButton(
                        icon = Icons.Rounded.Speed,
                        label = "${playbackState.playbackSpeed}x",
                        isActive = playbackState.playbackSpeed != 1.0f,
                        onClick = { onSetSpeed(nextSpeed) },
                        testTag = "speed_button"
                    )
                    UtilityPillButton(
                        icon = Icons.Rounded.Equalizer,
                        label = playbackState.eqPreset.label,
                        isActive = playbackState.eqPreset != EqPreset.FLAT,
                        onClick = { showEqSheet = true },
                        testTag = "equalizer_button"
                    )
                    val timerText = playbackState.sleepTimerRemainingMs?.let {
                        val mins = ((it + 59_999L) / 60_000L).toInt()
                        "${mins}m"
                    } ?: "Timer"
                    UtilityPillButton(
                        icon = Icons.Rounded.Bedtime,
                        label = timerText,
                        isActive = playbackState.sleepTimerRemainingMs != null,
                        onClick = { showSleepDialog = true },
                        testTag = "sleep_timer_button"
                    )
                    UtilityPillButton(
                        icon = Icons.Rounded.QueueMusic,
                        label = "Queue (${playbackState.queue.size})",
                        isActive = false,
                        onClick = { showQueueSheet = true },
                        testTag = "queue_button"
                    )
                }
            }
        }
    }

    if (showEqSheet) {
        EqualizerBottomSheet(
            activePreset = playbackState.eqPreset,
            eqSupported = playbackState.eqSupported,
            onSelectPreset = onSelectEqPreset,
            onDismiss = { showEqSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            playbackState = playbackState,
            onJumpToIndex = onJumpToQueueIndex,
            onRemoveFromQueue = onRemoveFromQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            currentRemainingMs = playbackState.sleepTimerRemainingMs,
            onSelectMinutes = { mins ->
                onSetSleepTimer(mins)
                showSleepDialog = false
            },
            onDismiss = { showSleepDialog = false }
        )
    }
}

@Composable
private fun TrackMetadataRow(
    track: Track?,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val palette = LocalTometoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track?.title ?: "Select a Track",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text15,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track?.let { "${it.artist} · ${it.genre}" } ?: "Tometo Music",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("now_playing_favorite")) {
            Icon(
                imageVector = if (track?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.action_favorite),
                tint = if (track?.isFavorite == true) palette.heart else palette.rail
            )
        }
        IconButton(onClick = onAddToPlaylist, modifier = Modifier.testTag("now_playing_add_playlist")) {
            Icon(
                imageVector = Icons.Rounded.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = palette.text15
            )
        }
    }
}

@Composable
private fun WaveformAndScrubber(
    playbackState: PlaybackUiState,
    displayedFraction: Float,
    displayedPositionMs: Long,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit
) {
    val palette = LocalTometoPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WaveformVisualizer(
            progress = displayedFraction,
            isPlaying = playbackState.isPlaying,
            seedKey = playbackState.currentTrack?.id ?: "tometo",
            waveform = playbackState.currentTrack?.waveform.orEmpty()
        )
        Slider(
            value = displayedFraction,
            onValueChange = onScrubChange,
            onValueChangeFinished = onScrubFinished,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent5,
                activeTrackColor = palette.accent5,
                inactiveTrackColor = palette.waveformRest
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("now_playing_seek_slider")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(displayedPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
            Text(
                text = formatDuration(playbackState.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun TransportControlsRow(
    playbackState: PlaybackUiState,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val palette = LocalTometoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("shuffle_button")) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = stringResource(R.string.action_shuffle),
                tint = if (playbackState.shuffleEnabled) palette.accent5 else palette.textMuted,
                modifier = Modifier.size(24.dp)
            )
        }
        IconButton(onClick = onSkipPrevious, modifier = Modifier.testTag("previous_button")) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.action_previous),
                tint = palette.text15,
                modifier = Modifier.size(34.dp)
            )
        }
        Surface(
            shape = CircleShape,
            color = palette.accent5,
            modifier = Modifier
                .size(70.dp)
                .clip(CircleShape)
                .background(palette.accent5)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.30f),
                            Color.Transparent
                        )
                    )
                )
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) {
                        stringResource(R.string.action_pause)
                    } else {
                        stringResource(R.string.action_play)
                    },
                    tint = palette.onAccent,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        IconButton(onClick = onSkipNext, modifier = Modifier.testTag("next_button")) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.action_next),
                tint = palette.text15,
                modifier = Modifier.size(34.dp)
            )
        }
        IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("repeat_button")) {
            Icon(
                imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = stringResource(R.string.action_repeat),
                tint = if (playbackState.repeatMode != RepeatMode.OFF) palette.accent5 else palette.textMuted,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun UtilityPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalTometoPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isActive) {
                    Brush.linearGradient(
                        colors = listOf(
                            palette.accent5.copy(alpha = 0.22f),
                            palette.deckColors.last()
                        )
                    )
                } else {
                    Brush.linearGradient(colors = palette.deckColors)
                }
            )
            .border(
                1.dp,
                if (isActive) palette.accent5 else palette.glassStroke,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) palette.accent5 else palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.text15,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqualizerBottomSheet(
    activePreset: EqPreset,
    eqSupported: Boolean,
    onSelectPreset: (EqPreset) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("5-Band Equalizer", style = MaterialTheme.typography.headlineSmall, color = palette.text15)
            if (!eqSupported) {
                Text(
                    text = "Hardware DSP equalizer is unavailable on this audio output, showing visual curve preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }

            // Visual 5-band bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.background50)
                    .border(1.dp, palette.outlineSubtle, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                activePreset.bandOffsetsDb.forEachIndexed { idx, db ->
                    val fraction = ((db + 6f) / 12f).coerceIn(0.15f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .width(20.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accent5)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(bandLabels[idx], style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EqPreset.entries.forEach { preset ->
                    val selected = preset == activePreset
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) palette.accent5 else palette.background50,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .border(1.dp, palette.outlineSubtle, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPreset(preset) }
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) palette.onAccent else palette.text15
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    playbackState: PlaybackUiState,
    onJumpToIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Up Next (${playbackState.queue.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text15
            )
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(playbackState.queue) { index, item ->
                    val isCurrent = index == playbackState.currentIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) palette.primary20.copy(alpha = 0.25f) else palette.background50,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isCurrent) palette.accent5 else palette.outlineSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onJumpToIndex(index) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(track = item, cornerRadius = 8.dp, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) palette.accent5 else palette.text15,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 1
                                )
                            }
                            if (!isCurrent) {
                                IconButton(onClick = { onRemoveFromQueue(index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove from queue",
                                        tint = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(
    currentRemainingMs: Long?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTometoPalette.current
    val options = listOf(5, 15, 30, 45, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
        titleContentColor = palette.text15,
        textContentColor = palette.text15,
        title = { Text("Sleep Timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentRemainingMs != null) {
                    Text(
                        text = "Active: ${formatDuration(currentRemainingMs)} remaining",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent5
                    )
                }
                options.forEach { mins ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.background50,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectMinutes(mins) }
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text("$mins minutes", color = palette.text15)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (currentRemainingMs != null) {
                Button(
                    onClick = { onSelectMinutes(null) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent5,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Turn Off")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textMuted)
            }
        }
    )
}
