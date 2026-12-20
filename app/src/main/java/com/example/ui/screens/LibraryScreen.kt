package com.example.ui.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioSourceType
import com.example.data.LibraryFilter
import com.example.data.PlaybackUiState
import com.example.data.PlaylistWithTracks
import com.example.data.Track
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalTometoPalette

private enum class LibraryTab(val label: String) {
    TRACKS("Tracks"),
    PLAYLISTS("Mixes"),
    HISTORY("History")
}

@Composable
fun LibraryScreen(
    historyIds: List<String>,
    privateMode: Boolean,
    allTracks: List<Track>,
    tracks: List<Track>,
    playlists: List<PlaylistWithTracks>,
    searchQuery: String,
    selectedFilter: LibraryFilter,
    playbackState: PlaybackUiState,
    bottomInsetPadding: PaddingValues,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    onScanDeviceMusic: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onFindSongs: () -> Unit,
    modifier: Modifier = Modifier,
    onRemoveImportedTrack: (Track) -> Unit = {}
) {
    val palette = LocalTometoPalette.current
    var activeTab by rememberSaveable { mutableStateOf(LibraryTab.TRACKS) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("library_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Library | Mixes Glass Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(palette.hoverWash)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LibraryTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) palette.text15 else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { activeTab = tab }
                            .testTag("library_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) palette.blackSurface else palette.textSecondary
                            )
                        }
                    }
                }
            }

            if (activeTab == LibraryTab.HISTORY) {
                val played = androidx.compose.runtime.remember(historyIds, allTracks) {
                    val catalog = allTracks.associateBy { it.id }
                    historyIds.mapNotNull { catalog[it] }
                }
                if (played.isEmpty()) {
                    Text(if (privateMode) "Private listening is on. Turn it off in Settings to view and save history."
                        else "Songs you play will appear here, newest first.",
                        color = palette.textSecondary, modifier = Modifier.padding(12.dp))
                } else {
                    LazyColumn(Modifier.weight(1f).testTag("listening_history"),
                        contentPadding = PaddingValues(bottom = bottomInsetPadding.calculateBottomPadding() + 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(played, key = { it.id }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.isPlaying,
                                onPlay = { onPlayTrack(track, played) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onRemoveImported = if (track.sourceType == AudioSourceType.IMPORTED_DOCUMENT) {
                                    { onRemoveImportedTrack(track) }
                                } else null
                            )
                        }
                    }
                }
            } else if (activeTab == LibraryTab.PLAYLISTS) {
                PlaylistsScreen(
                    allTracks = allTracks,
                    playlists = playlists,
                    playbackState = playbackState,
                    bottomInsetPadding = bottomInsetPadding,
                    onPlayTrack = onPlayTrack,
                    onToggleFavorite = onToggleFavorite,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onCreatePlaylist = onCreatePlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Song or artist",
                                color = palette.textMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.accent5
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.textMuted
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.blackSurface.copy(alpha = 0.72f),
                            unfocusedContainerColor = palette.blackSurface.copy(alpha = 0.52f),
                            focusedBorderColor = palette.accent5,
                            unfocusedBorderColor = palette.glassStroke,
                            focusedTextColor = palette.text15,
                            unfocusedTextColor = palette.text15
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_search_input")
                    )

                    if (selectedFilter == LibraryFilter.DEVICE) IconButton(
                        onClick = onScanDeviceMusic,
                        modifier = Modifier.testTag("library_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = stringResource(R.string.action_scan_device_music),
                            tint = palette.accent5
                        )
                    }

                    if (selectedFilter in listOf(LibraryFilter.DEVICE, LibraryFilter.IMPORTED)) IconButton(
                        onClick = onImportAudioFiles,
                        modifier = Modifier.testTag("library_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = stringResource(R.string.action_import_audio),
                            tint = palette.text15
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryFilter.entries) { filter ->
                        val active = filter == selectedFilter
                        Surface(
                            shape = CircleShape,
                            color = if (active) palette.accent5 else palette.surfaceElevated.copy(alpha = 0.65f),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectFilter(filter) }
                                .testTag("library_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) palette.onAccent else palette.text15
                                )
                            }
                        }
                    }
                }

                if (tracks.isEmpty()) {
                    val searching = searchQuery.isNotBlank()
                    val title = if (searching) "No matching tracks" else when (selectedFilter) {
                        LibraryFilter.DEVICE -> "No phone music yet"
                        LibraryFilter.IMPORTED -> "No imported songs"
                        LibraryFilter.ONLINE -> "No saved YouTube songs"
                        LibraryFilter.FAVORITES -> "No favorites yet"
                    }
                    val detail = if (searching) "Try another title or clear the search." else when (selectedFilter) {
                        LibraryFilter.DEVICE -> "Scan your phone to find music."
                        LibraryFilter.IMPORTED -> "Choose audio files from your phone."
                        LibraryFilter.ONLINE -> "Search for songs on YouTube and play or save them."
                        LibraryFilter.FAVORITES -> "Tap a heart on any song to save it here."
                    }
                    val button = if (searching) "Clear search" else when (selectedFilter) {
                        LibraryFilter.DEVICE -> "Scan music"
                        LibraryFilter.IMPORTED -> "Import audio"
                        else -> "Find songs"
                    }
                    val click = if (searching) { { onSearchQueryChange("") } } else when (selectedFilter) {
                        LibraryFilter.DEVICE -> onScanDeviceMusic
                        LibraryFilter.IMPORTED -> onImportAudioFiles
                        else -> onFindSongs
                    }
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .padding(bottom = bottomInsetPadding.calculateBottomPadding()),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text15)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                            Button(onClick = click, colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent5, contentColor = palette.onAccent),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.height(48.dp).testTag("library_empty_action")) { Text(button) }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            bottom = bottomInsetPadding.calculateBottomPadding() + 18.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.isPlaying,
                                onPlay = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onRemoveImported = if (track.sourceType == AudioSourceType.IMPORTED_DOCUMENT) {
                                    { onRemoveImportedTrack(track) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}
