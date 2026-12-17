package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlaybackUiState
import com.example.data.RepeatMode
import com.example.data.Track
import com.example.data.formatDuration
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.TometoVinylSleeve
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.LocalTometoPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tometo Player Hero Stage + Glass Deck + Up Next grid.
 * Faithfully ports `<section class="stage">` and `<section class="upcoming">` from Tometo_Player.html.
 */
@Composable
fun HomeScreen(
    allTracks: List<Track>,
    playbackState: PlaybackUiState,
    isFocusMode: Boolean,
    bottomInsetPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleFocusMode: () -> Unit,
    onOpenCoverZoom: (Track) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenAiSearch: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current
    val currentTrack = playbackState.currentTrack ?: allTracks.firstOrNull()

    val upNextTracks = remember(allTracks, currentTrack?.id) {
        if (allTracks.isEmpty()) {
            emptyList()
        } else {
            val currentIdx = allTracks.indexOfFirst { it.id == currentTrack?.id }.coerceAtLeast(0)
            (1 until allTracks.size).map { offset ->
                allTracks[(currentIdx + offset) % allTracks.size]
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("player_stage_screen")
    ) {
        val isWide = maxWidth >= 740.dp
        val isFourCol = maxWidth >= 980.dp
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    start = if (isWide) 32.dp else 18.dp,
                    end = if (isWide) 32.dp else 18.dp,
                    top = if (isWide) 20.dp else 10.dp,
                    bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1200.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (isWide) 28.dp else 22.dp)
                ) {
                    // Hero Stage: Vinyl + Glass Deck
                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = if (isFocusMode) 36.dp else 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(42.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                TometoVinylSleeve(
                                    track = currentTrack,
                                    isPlaying = playbackState.isPlaying,
                                    onCoverClick = { currentTrack?.let(onOpenCoverZoom) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            TometoGlassDeck(
                                track = currentTrack,
                                playbackState = playbackState,
                                isFocusMode = isFocusMode,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipPrevious = onSkipPrevious,
                                onSkipNext = onSkipNext,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onSetVolume = onSetVolume,
                                onToggleMute = onToggleMute,
                                onToggleFavorite = { currentTrack?.let(onToggleFavorite) },
                                onOpenOptions = { currentTrack?.let(onOpenTrackOptions) },
                                onOpenAiSearch = onOpenAiSearch,
                                onToggleFocusMode = onToggleFocusMode,
                                modifier = Modifier.weight(1.06f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (isFocusMode) 18.dp else 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            TometoVinylSleeve(
                                track = currentTrack,
                                isPlaying = playbackState.isPlaying,
                                onCoverClick = { currentTrack?.let(onOpenCoverZoom) },
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                            )

                            TometoGlassDeck(
                                track = currentTrack,
                                playbackState = playbackState,
                                isFocusMode = isFocusMode,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipPrevious = onSkipPrevious,
                                onSkipNext = onSkipNext,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onSetVolume = onSetVolume,
                                onToggleMute = onToggleMute,
                                onToggleFavorite = { currentTrack?.let(onToggleFavorite) },
                                onOpenOptions = { currentTrack?.let(onOpenTrackOptions) },
                                onOpenAiSearch = onOpenAiSearch,
                                onToggleFocusMode = onToggleFocusMode,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Up next section (hidden in Focus Mode)
                    AnimatedVisibility(
                        visible = !isFocusMode && upNextTracks.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Up next",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.text15
                                )
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(Brush.linearGradient(colors = palette.dockColors))
                                        .border(1.dp, palette.glassStroke, RoundedCornerShape(26.dp))
                                        .clickable(onClick = onOpenQueue)
                                        .testTag("stage_view_queue_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QueueMusic,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.action_queue),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.text15
                                        )
                                    }
                                }
                            }

                            val columns = when {
                                isFourCol -> 4
                                isWide -> 2
                                else -> 1
                            }
                            if (columns == 1) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    upNextTracks.forEach { track ->
                                        UpNextGlassTile(
                                            track = track,
                                            onClick = { onPlayTrack(track, allTracks) }
                                        )
                                    }
                                }
                            } else {
                                val rows = upNextTracks.chunked(columns)
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            rowItems.forEach { track ->
                                                UpNextGlassTile(
                                                    track = track,
                                                    onClick = { onPlayTrack(track, allTracks) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(columns - rowItems.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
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
private fun TometoGlassDeck(
    track: Track?,
    playbackState: PlaybackUiState,
    isFocusMode: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenAiSearch: () -> Unit,
    onToggleFocusMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current
    val durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 1L
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedPosMs = (displayedFraction * durationMs).toLong()

    val deckShape = RoundedCornerShape(28.dp)
    val specularBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (palette.isDark) 0.55f else 0.90f),
            Color.White.copy(alpha = 0.08f),
            Color.Transparent,
            palette.accent5.copy(alpha = if (palette.isDark) 0.40f else 0.25f)
        )
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = deckShape,
                ambientColor = palette.shadeShadow,
                spotColor = palette.shadeShadow
            )
            .clip(deckShape)
            .background(Brush.linearGradient(colors = palette.deckColors))
            .border(1.dp, specularBrush, deckShape)
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Column {
            // Topline: 5-bar animated equalizer + NOW PLAYING
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniEqualizerBars(
                        isPlaying = playbackState.isPlaying && !playbackState.isBuffering,
                        barColor = palette.accent5
                    )
                    Text(
                        text = when {
                            playbackState.isBuffering -> "BUFFERING"
                            else -> "NOW PLAYING"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 2.1.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.text15
                    )
                }

                playbackState.sleepTimerRemainingMs?.let { rem ->
                    val mins = ((rem + 59_999L) / 60_000L).toInt()
                    Text(
                        text = "${mins}m timer",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent5
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Track Title & Artist + Blue Heart & More actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val titleText = track?.title ?: "Afterglow"
                    Text(
                        text = titleText,
                        style = if (titleText.length > 16) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.displaySmall
                        },
                        color = palette.text15,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track?.artist ?: "Aren Vale",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Electric Blue Heart (#0066FF inside --heartBed circle)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("deck_favorite_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.heartBed)
                            .border(1.dp, palette.outlineSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (track?.isFavorite == true) {
                                Icons.Rounded.Favorite
                            } else {
                                Icons.Rounded.FavoriteBorder
                            },
                            contentDescription = stringResource(R.string.action_favorite),
                            tint = palette.heart,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // More options (•••)
                IconButton(
                    onClick = onOpenOptions,
                    modifier = Modifier.testTag("deck_more_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.35f))
                            .border(1.dp, palette.outlineSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = palette.text15,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 92-Bar Interactive Waveform + Timestamps
            WaveformVisualizer(
                progress = displayedFraction,
                isPlaying = playbackState.isPlaying,
                seedKey = track?.id ?: "afterglow",
                waveform = track?.waveform.orEmpty(),
                barHeight = 52.dp,
                showCursor = true,
                onSeekFraction = { frac ->
                    isScrubbing = true
                    scrubFraction = frac
                },
                onSeekFinished = {
                    onSeekTo((scrubFraction * durationMs).toLong())
                    isScrubbing = false
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayedPosMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = palette.textSecondary
                )
                Text(
                    text = formatDuration(durationMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = palette.textMuted
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Transport row: Shuffle, Previous, Glowing Play Cap, Next, Repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeToggleButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.action_shuffle),
                    isActive = playbackState.shuffleEnabled,
                    onClick = onToggleShuffle,
                    testTag = "stage_shuffle_button"
                )

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.testTag("stage_previous_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.action_previous),
                        tint = palette.text15,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Glowing Play Cap (#play)
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = palette.accent5.copy(alpha = 0.4f),
                            spotColor = palette.accent5.copy(alpha = 0.4f)
                        )
                        .clip(CircleShape)
                        .background(palette.accent5)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("stage_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (playbackState.isPlaying) {
                            stringResource(R.string.action_pause)
                        } else {
                            stringResource(R.string.action_play)
                        },
                        tint = palette.onAccent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("stage_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = palette.text15,
                        modifier = Modifier.size(30.dp)
                    )
                }

                ModeToggleButton(
                    icon = if (playbackState.repeatMode == RepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = stringResource(R.string.action_repeat),
                    isActive = playbackState.repeatMode != RepeatMode.OFF,
                    onClick = onCycleRepeat,
                    testTag = "stage_repeat_button"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = palette.outlineSubtle)
            Spacer(modifier = Modifier.height(8.dp))

            // Aux bar: Mute + Volume slider, AI Search pill, Focus expand/collapse
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("stage_mute_button")
                ) {
                    Icon(
                        imageVector = if (playbackState.isMuted || playbackState.volume <= 0.01f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (playbackState.isMuted) "Unmute" else "Mute",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Slider(
                    value = if (playbackState.isMuted) 0f else playbackState.volume,
                    onValueChange = onSetVolume,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.text15,
                        activeTrackColor = palette.text15,
                        inactiveTrackColor = palette.rail
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stage_volume_slider")
                )

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.55f),
                                    Color.White.copy(alpha = if (palette.isDark) 0.03f else 0.25f)
                                )
                            )
                        )
                        .border(1.dp, palette.glassStroke, RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenAiSearch)
                        .testTag("stage_ai_search_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = palette.accent5,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_ai_search),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
                            color = palette.text15,
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFocusMode,
                    modifier = Modifier.testTag("stage_focus_button")
                ) {
                    Icon(
                        imageVector = if (isFocusMode) {
                            Icons.Rounded.CloseFullscreen
                        } else {
                            Icons.Rounded.OpenInFull
                        },
                        contentDescription = if (isFocusMode) "Collapse player" else "Expand player",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalTometoPalette.current
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) palette.accent5 else palette.textSecondary,
                modifier = Modifier.size(23.dp)
            )
        }
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(palette.accent5)
            )
        }
    }
}

@Composable
private fun MiniEqualizerBars(
    isPlaying: Boolean,
    barColor: Color
) {
    val baseHeights = remember { listOf(8f, 16f, 11f, 19f, 7f) }
    val delays = remember { listOf(0f, -0.49f, -0.21f, -0.41f, -0.38f) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    elapsedSec += (frameNanos - lastNanos) / 1_000_000_000f
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = Modifier.size(width = 27.dp, height = 20.dp)) {
        val barWidth = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val maxH = size.height
        for (i in baseHeights.indices) {
            val scaleY = if (isPlaying) {
                val wave = sin(((elapsedSec + delays[i]) / 0.86f) * (2.0 * PI)).toFloat()
                0.79f + 0.35f * wave
            } else {
                0.85f
            }
            val barH = ((baseHeights[i] / 20f) * maxH * scaleY).coerceIn(3.dp.toPx(), maxH)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, (maxH - barH) / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun UpNextGlassTile(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current
    val shape = RoundedCornerShape(19.dp)

    Surface(
        shape = shape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(colors = palette.dockColors))
            .border(1.dp, palette.glassStroke, shape)
            .clickable(onClick = onClick)
            .testTag("upcoming_tile_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AlbumArtwork(
                track = track,
                cornerRadius = 12.dp,
                modifier = Modifier.size(52.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text15,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                color = palette.textMuted
            )
        }
    }
}
