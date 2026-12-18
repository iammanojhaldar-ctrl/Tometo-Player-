package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.unit.*
import androidx.compose.runtime.*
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
import com.example.sources.localQueue
import com.example.sources.matchesMusic
import com.example.data.formatDuration
import com.example.ui.theme.LocalTometoPalette

enum class SearchModalTab(val label: String) {
    LIBRARY("Library"),
    ONLINE("Online"),
    AI_SEARCH("Tometo")
}

@Composable
fun SearchScreen(
    playRequest:suspend (String)->String, startSearch:Boolean, handleAction:(String)->String, findSong:(String)->Unit,
    hub: MusicAI,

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
    recent: List<Track>,
    onExternalPlayback: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack=onDismiss)
    val p=LocalTometoPalette.current
    val ai=activeTab==SearchModalTab.AI_SEARCH
    val library=activeTab==SearchModalTab.LIBRARY
    val local=remember(tracks){localQueue(tracks)}
    var language by remember(activeTab) { mutableStateOf("All") }
    val pool=if(library) local else tracks.filter { it.id in com.example.sources.OpenCatalog.byId }
    val matches=pool.filter {it.matchesMusic(query)}
    val filter=language.takeIf {key->matches.any {it.genre==key}} ?: "All"
    val results=matches.filter {filter=="All" || it.genre==filter}
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(if(ai)"🍅 Tometo AI" else "Search",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,
                fontSize=if(ai) 19.sp else 24.sp,color=p.text15)
            if(ai) com.example.recognition.Identify(findSong,true)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(27.dp)).background(p.hoverWash).padding(4.dp)) {
            SearchModalTab.entries.forEach { tab ->
                val active=activeTab==tab
                Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                    .background(if(active)p.accent5 else Color.Transparent)
                    .clickable {onSelectTab(tab)}.heightIn(min=44.dp).testTag("search_tab_"+tab.name.lowercase()),
                    contentAlignment=Alignment.Center) {
                    Text(tab.label,color=if(active)p.onAccent else p.text15)
                }
            }
        }
        if(ai) {
            TometoChat(hub,handleAction,playRequest,findSong,onOpenVoiceDj)
        } else {
            OutlinedTextField(query,{language="All";onQueryChange(it)},singleLine=true,shape=RoundedCornerShape(24.dp),
                modifier=Modifier.fillMaxWidth().testTag(if(library)"library_query" else "online_query"),
                placeholder={Text("Song or artist")},leadingIcon={Icon(Icons.Rounded.Search,null)},
                trailingIcon={Row {
                    if(query.isNotEmpty()) IconButton({onQueryChange("")}) {Icon(Icons.Rounded.Close,"Clear")}
                    com.example.recognition.Identify(findSong)
                }})
            com.example.ui.screens.LanguagePills(matches,filter){language=it}
            if(library) {
                LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(results.isEmpty()) item {Text(if(local.isEmpty()) "Scan or import music in My Files." else "No matches",color=p.textMuted)}
                    items(results,key={it.id}) { song ->
                        TrackRowItem(song,false,false,{onPlayTrack(song,results)},{onToggleFavorite(song)},
                            {onAddToQueue(song)},{onAddToPlaylist(song)})
                    }
                }
            } else OnlineBrowser(query,tracks,recent,playbackState,filter,onPlayTrack,onToggleFavorite,
                onAddToQueue,onAddToPlaylist,{onSelectTab(SearchModalTab.LIBRARY)},startSearch,onExternalPlayback)
        }
    }
}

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
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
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
            if(track.fallbackCoverRes!=null || !track.artworkUriString.isNullOrBlank())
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
                label = "Audio tools",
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
