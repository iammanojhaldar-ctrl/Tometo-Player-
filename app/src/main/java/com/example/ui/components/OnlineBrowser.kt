package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AudioSourceType
import com.example.data.PlaybackUiState
import com.example.data.Track
import com.example.sources.ExternalPlayers
import com.example.sources.MusicLinks
import com.example.sources.MusicLinks.Service
import com.example.sources.OpenCatalog
import com.example.sources.YouTubeAudio
import com.example.sources.YouTubeProvider
import com.example.sources.youtubeProvider
import com.example.data.formatDuration
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.sources.listeningOrder
import com.example.sources.matchesMusic
import com.example.ui.theme.LocalTometoPalette

fun hasConnection(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    return manager.getNetworkCapabilities(network)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

@Composable
internal fun OnlineBrowser(
    query: String,
    tracks: List<Track>,
    recent: List<Track>,
    playback: PlaybackUiState,
    filter: String,
    onPlay: (Track, List<Track>) -> Unit,
    onFavorite: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onPlaylist: (Track) -> Unit,
    onLocal: () -> Unit,
    startSearch: Boolean = false,
    onLeavePlayer: () -> Unit
) {
    val palette = LocalTometoPalette.current
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val parsed = remember(query) { MusicLinks.fromShare(query) }
    val invalid = parsed == null && MusicLinks.looksLikeLink(query)
    val canOpen = !invalid && query.isNotBlank()
    var message by remember(query) { mutableStateOf("") }


    val online = remember(tracks, query, recent, filter, playback.currentTrack?.id) {
        val ranked = listeningOrder(tracks, recent, playback.currentTrack?.id)
        ranked.filter { it.id in OpenCatalog.byId &&
            (filter=="All" || it.genre == filter) && it.matchesMusic(query) }
    }

    fun launch(service: Service?) {

        val ok = if (service == null) ExternalPlayers.openNewPipe(context, query)
            else ExternalPlayers.open(context, query, service)
        if (ok) {
            message = ""
            onLeavePlayer()
        } else if (service == null) {

            message = "NewPipe isn't installed or can't handle this request. Try YouTube Music."
        } else {
            message = "No compatible app or browser is available."
        }
    }

    val provider = youtubeProvider
    val video = remember(query) { YouTubeAudio.idForLink(query) }
    val showPlayer = canOpen && (video != null || parsed == null)
    var expanded by remember(query) { mutableStateOf(false) }
    val pipe=remember(query) {ExternalPlayers.newPipeIntent(query)?.resolveActivity(context.packageManager)!=null}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("online_scroll"),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(showPlayer && provider!=null) key(query,filter) {
            YouTubePanel(if(filter=="All" || video!=null) query else "$query $filter",video,provider,startSearch,
                tracks,onFavorite,onQueue,onPlaylist) {onPlay(it,listOf(it))}
        }
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(invalid) Text("Enter a song name or a supported music link.",color=palette.textSecondary)
            if(online.isEmpty() && !showPlayer && parsed==null && !invalid) Text("No matches",color=palette.textSecondary)
            if(showPlayer && provider==null) Text("Online search unavailable",color=palette.textSecondary)
            online.forEach { track ->
                val info = OpenCatalog.byId.getValue(track.id)
                Column {
                    TrackRowItem(
                        track = track, isCurrent = playback.currentTrack?.id == track.id,
                        isPlaying = playback.isPlaying,
                        onPlay = {
                            if (hasConnection(context)) {
                                onPlay(track, online)
                            } else {
                                Toast.makeText(context, "Offline · Choose a song from your library", Toast.LENGTH_SHORT).show()
                                onLocal()
                            }
                        },
                        onToggleFavorite = { onFavorite(track) },
                        onAddToQueue = { onQueue(track) },
                        onAddToPlaylist = { onPlaylist(track) }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        listOf("${info.language} · Source" to info.source, info.license to info.licenseUrl)
                            .forEach { (label, url) ->
                                Text(label, color = palette.accent5, style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            runCatching { links.openUri(url) }.onFailure {
                                                Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                                            }
                                        }.padding(12.dp))
                            }
                    }
                }
            }
        }
        if(canOpen) {
            TextButton({expanded=!expanded},Modifier.fillMaxWidth().testTag("external_toggle")) {
                val services=listOfNotNull(
                    "YouTube Music".takeIf {parsed?.service!=Service.SPOTIFY},
                    "Spotify".takeIf {parsed?.service!=Service.YOUTUBE},
                    "NewPipe".takeIf {pipe && parsed?.service!=Service.SPOTIFY})
                Text("Search in another app ("+services.joinToString()+")",Modifier.weight(1f),color=palette.text15)
                Icon(if(expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,"External search")
            }
            if(expanded) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                if(parsed?.service!=Service.SPOTIFY) SourceButton("YouTube Music",true,Modifier.weight(1.4f),"open_youtube"){launch(Service.YOUTUBE)}
                if(parsed?.service!=Service.YOUTUBE) SourceButton("Spotify",true,Modifier.weight(1f),"open_spotify"){launch(Service.SPOTIFY)}
                if(pipe && parsed?.service!=Service.SPOTIFY) SourceButton("NewPipe",true,Modifier.weight(1f),"open_newpipe"){launch(null)}
            }
            if(message.isNotEmpty()) Text(message,color=palette.textSecondary)
        }
    }
}

@Composable
private fun SourceButton(label: String, enabled: Boolean, modifier: Modifier, tag: String, action: () -> Unit) {
    val p = LocalTometoPalette.current
    Button(onClick = action, enabled = enabled, modifier = modifier.heightIn(min = 48.dp).testTag(tag),
        shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = p.accent5, contentColor = p.onAccent,
            disabledContainerColor = p.hoverWash, disabledContentColor = p.textMuted
        )) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/** A new query or dismissal leaves this composition and cancels any pending autoplay. */
@Composable
internal fun YouTubePanel(
    query: String,
    video: String?,
    provider: YouTubeProvider,
    startSearch:Boolean=false,
    tracks:List<Track>,favorite:(Track)->Unit,queue:(Track)->Unit,playlist:(Track)->Unit,
    onPlay: (Track) -> Unit
) {
    val palette = LocalTometoPalette.current
    val scope = rememberCoroutineScope()
    val latestPlay by rememberUpdatedState(onPlay)
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(emptyList<Track>()) }
    var message by remember { mutableStateOf("") }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    fun request(id: String?) {
        if (busy) return
        keyboard?.hide()
        busy = true
        message = if (id == null) "Searching ${provider.label}…" else "Opening audio…"
        scope.launch {
            try {
                if (id == null) {
                    results = withContext(Dispatchers.IO) { provider.search(query) }
                    message = if (results.isEmpty()) "No playable results. Try another name or a video link." else ""
                } else {
                    val selected = withContext(Dispatchers.IO) { provider.resolve(id) }
                    message = ""
                    latestPlay(selected.track)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = if (id == null) com.example.sources.SOURCE_DOWN.replace("YouTube",provider.label)
                    else "এই গানটি এখন চালানো যাচ্ছে না। অন্য গান বা My Files চেষ্টা করো।"
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LaunchedEffect(startSearch) { if(startSearch && video==null && results.isEmpty() && message.isEmpty()) request(null) }

        SourceButton(
            if (video == null) "Search ${provider.label}" else "Play ${provider.label} audio",
            !busy, Modifier.fillMaxWidth(), if (video == null) "yt_search" else "yt_play"
        ) { request(video) }
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.accent5)
        Text(message.ifBlank { "Experimental · NewPipeExtractor · Only play content you have permission to stream." },
            style = MaterialTheme.typography.bodySmall, color = palette.textSecondary,
            modifier = Modifier.testTag("yt_status"))
        if(results.isNotEmpty()) Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            results.distinctBy {it.id}.forEach { hit ->
                val id=YouTubeAudio.idForMedia(hit.uriString) ?: return@forEach
                val song=tracks.firstOrNull {it.id==hit.id} ?: hit
                TrackRowItem(song,false,false,{request(id)},{favorite(song)},{queue(song)},{playlist(song)},Modifier.testTag("yt_result_$id"))
            }
        }
    }
}
