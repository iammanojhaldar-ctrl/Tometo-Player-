package com.example.ui.screens

import com.example.ui.components.liquid
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.MoreVert
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.PlaybackUiState
import com.example.data.PlaylistWithTracks
import com.example.data.Track
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalTometoPalette

@Composable
fun PlaylistsScreen(
    allTracks: List<Track>,
    playlists: List<PlaylistWithTracks>,
    playbackState: PlaybackUiState,
    bottomInsetPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current
    val favoriteTracks = allTracks.filter { it.isFavorite }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showFavoritesDetail by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

    var rename by remember { mutableStateOf<PlaylistWithTracks?>(null) }
    var deleting by remember { mutableStateOf<PlaylistWithTracks?>(null) }
    rename?.let { list ->
        CreatePlaylistDialog(initialName=list.name, onConfirm={ onRenamePlaylist(list.id, it); rename=null },
            onDismiss={rename=null})
    }
    var options by remember { mutableStateOf<PlaylistWithTracks?>(null) }
    options?.let { list ->
        PlaylistPanel(list.name,{options=null}) {
            TextButton({options=null;rename=list},Modifier.fillMaxWidth()) { Text("Rename") }
            TextButton({options=null;deleting=list},Modifier.fillMaxWidth()) { Text("Delete") }
        }
    }
    deleting?.let { list ->
        PlaylistPanel("Delete playlist?",{deleting=null}) {
            Text("“${list.name}” will be removed from your library. Your music files will stay on this phone.",color=palette.textSecondary)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                TextButton({deleting=null}) { Text("Cancel") }
                TextButton({ deleting=null; onDeletePlaylist(list.id) },Modifier.testTag("confirm_delete_playlist")) { Text("Delete") }
            }
        }
    }
    val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }

    if (showFavoritesDetail) {
        BackHandler { showFavoritesDetail = false }
        PlaylistDetailContent(
            title = "Favorites",
            subtitle = "${favoriteTracks.size} saved tracks",
            tracks = favoriteTracks,
            playbackState = playbackState,
            bottomInsetPadding = bottomInsetPadding,
            onBack = { showFavoritesDetail = false },
            onPlayAll = {
                favoriteTracks.firstOrNull()?.let { onPlayTrack(it, favoriteTracks) }
            },
            onPlayTrack = { track -> onPlayTrack(track, favoriteTracks) },
            onToggleFavorite = onToggleFavorite,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onRemoveFromList = { track -> onToggleFavorite(track) }
        )
        return
    }

    if (activePlaylist != null) {
        BackHandler { selectedPlaylistId = null }
        PlaylistDetailContent(
            title = activePlaylist.name,
            subtitle = "${activePlaylist.tracks.size} tracks",
            tracks = activePlaylist.tracks,
            playbackState = playbackState,
            bottomInsetPadding = bottomInsetPadding,
            onBack = { selectedPlaylistId = null },
            onPlayAll = {
                activePlaylist.tracks.firstOrNull()?.let { onPlayTrack(it, activePlaylist.tracks) }
            },
            onPlayTrack = { track -> onPlayTrack(track, activePlaylist.tracks) },
            onToggleFavorite = onToggleFavorite,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onRemoveFromList = { track ->
                onRemoveTrackFromPlaylist(activePlaylist.id, track.id)
            }
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("playlists_screen"),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Collections & Mixes",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text15
                )
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent5,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_create_playlist))
                }
            }
        }

        // Favorites Collection Card (5-045 Electric Blue #0066FF heart in both themes)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(colors = palette.deckColors))
                    .clickable { showFavoritesDetail = true }
                    .testTag("favorites_collection_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.heartBed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = palette.heart,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Liked Songs",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text15
                        )
                        Text(
                            text = "${favoriteTracks.size} favorite tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    if (favoriteTracks.isNotEmpty()) {
                        IconButton(
                            onClick = { onPlayTrack(favoriteTracks.first(), favoriteTracks) }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play favorites",
                                tint = palette.accent5
                            )
                        }
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(colors = palette.deckColors))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Create your first playlist",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text15
                        )
                        Text(
                            text = "Tap New Playlist above or use the menu on any track to build a custom mix.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                }
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(colors = palette.deckColors))
                        .clickable { selectedPlaylistId = playlist.id }
                        .testTag("playlist_card_${playlist.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (playlist.tracks.isNotEmpty()) {
                            AlbumArtwork(
                                track = playlist.tracks.first(),
                                cornerRadius = 12.dp,
                                modifier = Modifier.size(52.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.secondary10),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = palette.text15
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.text15,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playlist.tracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }

                        if (playlist.tracks.isNotEmpty()) {
                            IconButton(
                                onClick = { onPlayTrack(playlist.tracks.first(), playlist.tracks) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${playlist.name}",
                                    tint = palette.accent5
                                )
                            }
                        }

                        IconButton({ options=playlist },Modifier.testTag("playlist_options_${playlist.id}")) {
                            Icon(Icons.Rounded.MoreVert,"Options for ${playlist.name}",tint=palette.text15)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun PlaylistDetailContent(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    playbackState: PlaybackUiState,
    bottomInsetPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onRemoveFromList: (Track) -> Unit
) {
    val palette = LocalTometoPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_detail_back")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.text15
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.text15)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
            if (tracks.isNotEmpty()) {
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent5,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Play All")
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomInsetPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No songs in this collection yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomInsetPadding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tracks, key = { it.id }) { track ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TrackRowItem(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            onPlay = { onPlayTrack(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onRemoveFromList(track) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ${track.title}",
                                tint = palette.textMuted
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
private fun PlaylistPanel(title:String, dismiss:()->Unit, body:@Composable ()->Unit) {
    val p=LocalTometoPalette.current
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=p.surfaceElevated.copy(.94f),
        contentColor=p.text15,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(16.dp).liquid(p,24.dp).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(title,style=MaterialTheme.typography.titleLarge,color=p.text15,maxLines=2,overflow=TextOverflow.Ellipsis)
            body()
        }
    }
}

@Composable
fun CreatePlaylistDialog(initialName:String?=null,onConfirm:(String)->Unit,onDismiss:()->Unit) {
    val p=LocalTometoPalette.current
    var name by rememberSaveable(initialName) { mutableStateOf(initialName.orEmpty()) }
    PlaylistPanel(if(initialName==null) "New Playlist" else "Rename playlist",onDismiss) {
        OutlinedTextField(name,{name=it.take(200)},label={Text("Playlist name")},singleLine=true,
            modifier=Modifier.fillMaxWidth().testTag("playlist_name_input"))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
            TextButton(onDismiss) { Text("Cancel") }
            Button({onConfirm(name.trim())},enabled=name.isNotBlank() && name.trim()!=initialName,
                colors=ButtonDefaults.buttonColors(containerColor=p.accent5,contentColor=p.onAccent),
                modifier=Modifier.testTag("confirm_create_playlist")) {
                Text(if(initialName==null) "Create" else "Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistWithTracks>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreate by remember { mutableStateOf(false) }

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
                text = "Add \"${track.title}\" to Playlist",
                style = MaterialTheme.typography.titleMedium,
                color = palette.text15
            )
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent5,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create New Playlist")
            }

            playlists.forEach { playlist ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.background50.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectPlaylist(playlist.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(playlist.name, style = MaterialTheme.typography.titleSmall, color = palette.text15)
                        Text("${playlist.tracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                showCreate = false
                onCreateAndAdd(name)
            },
            onDismiss = { showCreate = false }
        )
    }
}
