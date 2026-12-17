package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.PlaybackUiState
import com.example.data.Track
import com.example.data.formatDuration
import com.example.ui.theme.LocalTometoPalette

enum class SearchModalTab(val label: String) {
    LIBRARY("Library"),
    ONLINE("Online"),
    AI_SEARCH("AI Search")
}

/**
 * Search Dialog matching `.switcher` (`Library | Online | AI Search`), `#query`, `#results`, and Voice DJ launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TometoSearchSheet(
    activeTab: SearchModalTab,
    query: String,
    tracks: List<Track>,
    playbackState: PlaybackUiState,
    onSelectTab: (SearchModalTab) -> Unit,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenVoiceDj: () -> Unit,
    onOpenMultiAiHub: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val matchingTracks = if (query.isBlank()) {
        tracks
    } else {
        val q = query.trim()
        tracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true) ||
                it.genre.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeTab == SearchModalTab.AI_SEARCH) "AI Search" else "Search",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.text15
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("search_modal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Search",
                        tint = palette.textMuted
                    )
                }
            }

            // Segmented Switcher (.switcher)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(27.dp))
                    .background(palette.hoverWash)
                    .border(1.dp, palette.outlineSubtle, RoundedCornerShape(27.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SearchModalTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) palette.text15 else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("search_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) palette.blackSurface else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                SearchModalTab.LIBRARY -> {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text("Song or artist", color = palette.textMuted)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent5)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textMuted)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.blackSurface,
                            unfocusedContainerColor = palette.blackSurface,
                            focusedBorderColor = palette.accent5,
                            unfocusedBorderColor = palette.textMuted,
                            focusedTextColor = palette.text15,
                            unfocusedTextColor = palette.text15
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modal_search_input")
                    )

                    if (matchingTracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching tracks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(matchingTracks, key = { "search_${it.id}" }) { track ->
                                TrackRowItem(
                                    track = track,
                                    isCurrent = playbackState.currentTrack?.id == track.id,
                                    isPlaying = playbackState.isPlaying,
                                    onPlay = {
                                        onPlayTrack(track, matchingTracks)
                                        onDismiss()
                                    },
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onAddToQueue = { onAddToQueue(track) },
                                    onAddToPlaylist = { onAddToPlaylist(track) }
                                )
                            }
                        }
                    }
                }

                SearchModalTab.ONLINE,
                SearchModalTab.AI_SEARCH -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.blackSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.textMuted.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted)
                            Text(
                                text = if (activeTab == SearchModalTab.ONLINE) "Song or artist" else "Describe a mood",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textMuted
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onDismiss()
                            if (activeTab == SearchModalTab.AI_SEARCH) {
                                onOpenVoiceDj()
                            } else {
                                onOpenMultiAiHub()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent5,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(35.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("search_modal_ai_action_button")
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (activeTab == SearchModalTab.AI_SEARCH) {
                                "Launch Gemini Voice DJ"
                            } else {
                                "Multi-AI Hub"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = if (activeTab == SearchModalTab.AI_SEARCH) {
                            "Speak to Gemini Live Voice DJ to play tracks, shuffle, skip, or change themes."
                        } else {
                            "Interface preview only · Use Multi-AI Hub to manage discovery providers."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

/**
 * Cover Art Lightbox Dialog matching `dialog[data-screen=art]` and `.bigArt`.
 */
@Composable
fun CoverArtLightboxDialog(
    track: Track,
    onDismiss: () -> Unit
) {
    val palette = LocalTometoPalette.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.blackSurface)
                .border(1.dp, palette.glassStroke, RoundedCornerShape(26.dp))
                .testTag("cover_art_lightbox")
        ) {
            when {
                track.artworkUriString != null -> {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(track.artworkUriString)
                            .crossfade(true)
                            .build(),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        error = track.fallbackCoverRes?.let { painterResource(id = it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                track.fallbackCoverRes != null -> {
                    Image(
                        painter = painterResource(id = track.fallbackCoverRes),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xDF080808))
                    .testTag("cover_art_lightbox_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close cover art",
                    tint = Color.White
                )
            }
        }
    }
}

/**
 * Track Options Sheet matching `dialog[data-screen=options]` (`Cover art`, `View queue`, plus Playlist & Audio Tools).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    onViewCoverArt: () -> Unit,
    onViewQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Now playing",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text15
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(colors = palette.deckColors))
                    .border(1.dp, palette.glassStroke, RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AlbumArtwork(track = track, cornerRadius = 12.dp, modifier = Modifier.size(54.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text15,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
            }

            OptionMenuRow(
                icon = Icons.Rounded.Image,
                label = "Cover art",
                onClick = {
                    onDismiss()
                    onViewCoverArt()
                }
            )
            OptionMenuRow(
                icon = Icons.Rounded.QueueMusic,
                label = "View queue",
                onClick = {
                    onDismiss()
                    onViewQueue()
                }
            )
            OptionMenuRow(
                icon = Icons.Rounded.PlaylistAdd,
                label = "Add to playlist",
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                }
            )
            OptionMenuRow(
                icon = Icons.Rounded.Tune,
                label = "Equalizer, Speed & Sleep Timer",
                onClick = {
                    onDismiss()
                    onOpenAudioTools()
                }
            )
        }
    }
}

@Composable
private fun OptionMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalTometoPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text15
            )
        }
    }
}
