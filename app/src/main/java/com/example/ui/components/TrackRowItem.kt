package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.AudioSourceType
import com.example.data.Track
import com.example.data.formatDuration
import com.example.ui.theme.LocalTometoPalette

@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    onRemoveImported: (() -> Unit)? = null
) {
    val palette = LocalTometoPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) {
                    Brush.linearGradient(
                        colors = listOf(
                            palette.accent5.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                            palette.deckColors.last()
                        )
                    )
                } else {
                    Brush.linearGradient(colors = palette.deckColors)
                }
            )
            .clickable(onClick = onPlay)
            .testTag("track_row_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                AlbumArtwork(
                    track = track,
                    cornerRadius = 12.dp,
                    modifier = Modifier.size(52.dp)
                )
                if (isCurrent) {
                    val pulse = if (isPlaying) rememberInfiniteTransition(label="Now playing").animateFloat(
                        0f, 1f, infiniteRepeatable(tween(680),RepeatMode.Reverse),label="Meter") else null
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(palette.surfaceElevated.copy(.92f))
                        .semantics { stateDescription=if(isPlaying) "Playing" else "Paused" },contentAlignment=Alignment.Center) {
                        Canvas(Modifier.size(18.dp)) {
                            val t=pulse?.value ?: 0f
                            repeat(if(isPlaying) 3 else 2) { i ->
                                val x=size.width*(if(isPlaying) (i+1)/4f else (i+1)/3f)
                                val h=size.height*(if(!isPlaying) .32f else when(i){0->.15f+.23f*t;1->.44f-.25f*t;else->.19f+.12f*t})
                                drawLine(palette.accent5,androidx.compose.ui.geometry.Offset(x,center.y-h),
                                    androidx.compose.ui.geometry.Offset(x,center.y+h),3.dp.toPx(),androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) palette.accent5 else palette.text15,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "· ${formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("favorite_button_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if(track.isFavorite) "Unlike" else "Like",
                    tint = if (track.isFavorite) palette.heart else palette.rail,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("track_more_button_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = palette.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Play next", color = palette.text15) },
                        leadingIcon = {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = palette.accent5)
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to playlist", color = palette.text15) },
                        leadingIcon = {
                            Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = palette.text15)
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylist()
                        }
                    )
                    if (track.sourceType == AudioSourceType.IMPORTED_DOCUMENT && onRemoveImported != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from library", color = palette.tomato) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.tomato)
                            },
                            onClick = {
                                menuExpanded = false
                                onRemoveImported()
                            },
                            modifier = Modifier.testTag("remove_imported_${track.id}")
                        )
                    }
                }
            }
        }
    }
}
