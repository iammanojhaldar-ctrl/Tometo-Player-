package com.example.ui.screens
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioToolsSheet(
    playbackState: PlaybackUiState,
    onDismiss: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current

    var showEqSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest=onDismiss,containerColor=palette.surfaceElevated) {
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Audio tools",style=MaterialTheme.typography.headlineSmall,color=palette.text15)
            val speeds=listOf(.75f,1f,1.25f,1.5f)
            TextButton({onSetSpeed(speeds[(speeds.indexOf(playbackState.playbackSpeed)+1)%speeds.size])}) {
                Text("Playback speed · ${playbackState.playbackSpeed}×")
            }
            if(playbackState.eqSupported) TextButton({showEqSheet=true}) {Text("Equalizer · ${playbackState.eqPreset.label}")}
            TextButton({showSleepDialog=true}) { Text("Sleep Timer") }
            if(playbackState.queue.isNotEmpty()) TextButton({showQueueSheet=true}) { Text("Queue") }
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
internal fun SleepTimerDialog(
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
