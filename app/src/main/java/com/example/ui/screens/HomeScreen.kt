package com.example.ui.screens

import com.example.ui.components.liquid
import com.example.ui.components.likePulse
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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

import androidx.compose.runtime.key
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.*

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    bottomInsetPadding: PaddingValues,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onTimer:(Int?)->Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track=playbackState.currentTrack ?: return
    var timer by remember { mutableStateOf(false) }
    if(timer) SleepTimerDialog(playbackState.sleepTimerRemainingMs,{onTimer(it);timer=false},{timer=false})
    BoxWithConstraints(modifier.fillMaxSize().padding(bottomInsetPadding),contentAlignment=Alignment.TopCenter) {
        val art=(maxHeight-320.dp).coerceIn(180.dp,460.dp)
        Column(Modifier.widthIn(max=520.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal=16.dp,vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            TometoVinylSleeve(track,playbackState.isPlaying,Modifier.widthIn(max=art).fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            key(track.id) {
                val palette = LocalTometoPalette.current
                val durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track.durationMs.coerceAtLeast(1L)
                var isScrubbing by remember { mutableStateOf(false) }
                var scrubFraction by remember { mutableFloatStateOf(0f) }

                val liveFraction = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
                val displayedPosMs = (displayedFraction * durationMs).toLong()
                Column(Modifier.fillMaxWidth().liquid(palette,32.dp,true).padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val titleText = track.title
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
                            text = track.artist,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Electric Blue Heart (#0066FF inside --heartBed circle)
                    IconButton(
                        onClick = {onToggleFavorite(track)},
                        modifier = Modifier.semantics { stateDescription=if(track.isFavorite) "Liked" else "Not liked" }.testTag("deck_favorite_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(palette.heartBed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (track?.isFavorite == true) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = if(track.isFavorite) "Unlike" else "Like",
                                tint = palette.heart,
                                modifier = Modifier.size(21.dp).likePulse(track.isFavorite)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))

                // 92-Bar Interactive Waveform + Timestamps
                WaveformVisualizer(
                    progress = displayedFraction,
                    isPlaying = playbackState.isPlaying,
                    seedKey = track.id,
                    waveform = track.waveform.orEmpty(),
                    barHeight = 52.dp,
                    showCursor = true,
                    onSeekFraction = { frac ->
                        isScrubbing = true
                        scrubFraction = frac
                    },
                    onSeekCancelled = { isScrubbing = false },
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
                        onClick = onSkipNext, enabled = playbackState.canSkipNext,
                        modifier = Modifier.testTag("stage_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.action_next),
                            tint = palette.text15.copy(alpha=if(playbackState.canSkipNext) 1f else .38f),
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

                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    if(playbackState.queue.isNotEmpty()) TextButton(onOpenQueue){Text("Queue")}
                    TextButton({timer=true}){Text(playbackState.sleepTimerRemainingMs?.let { "${(it+59999)/60000}m" } ?: "Sleep Timer")}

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
