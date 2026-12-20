package com.example.ui.components

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlaybackUiState
import com.example.data.Track
import com.example.sources.ExternalPlayers
import com.example.sources.MusicLinks
import com.example.sources.MusicLinks.Service
import com.example.sources.YouTubeAudio
import com.example.sources.YouTubeProvider
import com.example.sources.youtubeProvider
import com.example.sources.listeningOrder
import com.example.sources.isSavedYouTube
import com.example.ui.theme.LocalTometoPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onPlay: (Track, List<Track>) -> Unit,
    onFavorite: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onPlaylist: (Track) -> Unit,
    onLocal: () -> Unit,
    startSearch: Boolean = false,
    onLeavePlayer: () -> Unit,
    getCachedSearch: (String) -> Pair<List<Track>, String>? = { null },
    onCacheSearch: (String, List<Track>, String) -> Unit = { _, _, _ -> }
) {
    val palette = LocalTometoPalette.current
    val context = LocalContext.current
    val parsed = remember(query) { MusicLinks.fromShare(query) }
    val invalid = parsed == null && MusicLinks.looksLikeLink(query)
    val canOpen = !invalid && query.isNotBlank()
    var message by remember(query) { mutableStateOf("") }

    val online = remember(tracks, recent, playback.currentTrack?.id) {
        val ranked = listeningOrder(tracks, recent, playback.currentTrack?.id)
        ranked.filter { it.isSavedYouTube() }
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
    val pipe = remember(query) { ExternalPlayers.newPipeIntent(query)?.resolveActivity(context.packageManager) != null }
    val external: @Composable () -> Unit = {
        if (canOpen) {
            TextButton({ expanded = !expanded }, Modifier.fillMaxWidth().testTag("external_toggle")) {
                val services = listOfNotNull(
                    "YouTube Music".takeIf { parsed?.service != Service.SPOTIFY },
                    "Spotify".takeIf { parsed?.service != Service.YOUTUBE },
                    "NewPipe".takeIf { pipe && parsed?.service != Service.SPOTIFY })
                Text("Search in another app (" + services.joinToString() + ")", Modifier.weight(1f), color = palette.text15)
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "External search")
            }
            if (expanded) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (parsed?.service != Service.SPOTIFY) SourceButton("YouTube Music", true, Modifier.fillMaxWidth(), "open_youtube") { launch(Service.YOUTUBE) }
                if (parsed?.service != Service.YOUTUBE) SourceButton("Spotify", true, Modifier.fillMaxWidth(), "open_spotify") { launch(Service.SPOTIFY) }
                if (pipe && parsed?.service != Service.SPOTIFY) SourceButton("NewPipe", true, Modifier.fillMaxWidth(), "open_newpipe") { launch(null) }
            }
            if (message.isNotEmpty()) Text(message, color = palette.textSecondary)
        }
    }
    if (showPlayer && provider != null) key(query) {
            YouTubePanel(
                query = query,
                video = video,
                provider = provider,
                startSearch = startSearch,
                tracks = tracks,
                fallbackQueue = online,
                favorite = onFavorite,
                queue = onQueue,
                playlist = onPlaylist,
                connected = { hasConnection(context) },
                getCachedSearch = getCachedSearch,
                onCacheSearch = onCacheSearch,
                currentId = playback.currentTrack?.id, playing = playback.isPlaying, footer = external,
                onPlay = onPlay
            )
    } else LazyColumn(Modifier.fillMaxSize().testTag("online_scroll"),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item {
            if (invalid) Text("Enter a song name or a supported music link.", color = palette.textSecondary)
            if (query.isBlank() && online.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top=14.dp).liquid(palette,28.dp).padding(22.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.GraphicEq,null,Modifier.size(44.dp),tint=palette.accent5)
                    Text("Find your next song",style=MaterialTheme.typography.headlineSmall,color=palette.text15)
                    Text("Type a song or artist, paste a link, or tap the waveform to identify music.",
                        color=palette.textSecondary)
                }
            } else if(query.isBlank()) Text("Recently played",style=MaterialTheme.typography.titleLarge,color=palette.text15)
            if (showPlayer && provider == null) Text("Online search unavailable", color = palette.textSecondary)
        }
        if(query.isBlank()) items(online.distinctBy { it.id },key={it.id}) { track ->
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
        }
        item { external() }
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
    startSearch: Boolean = false,
    tracks: List<Track>,
    fallbackQueue: List<Track> = emptyList(),
    favorite: (Track) -> Unit,
    queue: (Track) -> Unit,
    playlist: (Track) -> Unit,
    connected: () -> Boolean = { true },
    getCachedSearch: (String) -> Pair<List<Track>, String>? = { null },
    onCacheSearch: (String, List<Track>, String) -> Unit = { _, _, _ -> },
    currentId: String? = null,
    playing: Boolean = false,
    footer: @Composable () -> Unit = {},
    onPlay: (Track, List<Track>) -> Unit
) {
    val palette = LocalTometoPalette.current
    val scope = rememberCoroutineScope()
    val latestPlay by rememberUpdatedState(onPlay)
    val latestCache by rememberUpdatedState(onCacheSearch)
    val cached = remember(query) { getCachedSearch(query) }
    var busy by remember { mutableStateOf(false) }
    var results by remember(query) { mutableStateOf(cached?.first.orEmpty()) }
    var message by remember(query) { mutableStateOf(cached?.second.orEmpty()) }
    var hasSearched by remember(query) { mutableStateOf(cached != null) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    fun request(id: String?, automatic: Boolean = false) {
        if (busy) return
        if (!connected()) {
            message = "Offline · Check your connection or play phone music in Library."
            return
        }
        if (!automatic) keyboard?.hide()
        busy = true
        message = if (id == null) "Searching ${provider.label}…" else "Opening audio…"
        scope.launch {
            try {
                if (id == null) {
                    val fetched = withContext(Dispatchers.IO) { provider.search(query) }
                    results = fetched
                    message = if (fetched.isEmpty()) "No playable results. Try another name or a video link." else ""
                    hasSearched = true
                    latestCache(query, fetched, message)
                } else {
                    val selected = withContext(Dispatchers.IO) { provider.resolve(id) }
                    message = ""
                    val resultTracks = results.distinctBy { it.id }.map { hit ->
                        tracks.firstOrNull { it.id == hit.id } ?: hit
                    }
                    val playQueue = (listOf(selected.track) + resultTracks + fallbackQueue).distinctBy { it.id }
                    latestPlay(selected.track, playQueue)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = if (!connected()) "Offline · Check your connection or play phone music in Library."
                else if (id == null) "Could not reach YouTube. Retry or play a song in Library."
                else "Could not play this song. Try another result or your library."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(query, startSearch) {
            if (video == null && query.isNotBlank() && !hasSearched) {
                if (!startSearch) kotlinx.coroutines.delay(750)
                if (!hasSearched && results.isEmpty() && message.isEmpty() && !busy) {
                    request(null, automatic = true)
                }
            }
        }

    LazyColumn(Modifier.fillMaxSize().testTag("online_scroll"),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item {
            if(video!=null) SourceButton("Play YouTube audio", !busy, Modifier.fillMaxWidth(), "yt_play") { request(video) }
            if(busy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=palette.accent5)
            if(message.isNotBlank()) Text(message,style=MaterialTheme.typography.bodySmall,color=palette.textSecondary,modifier=Modifier.testTag("yt_status"))
            if(!busy && video==null && message.isNotBlank() && results.isEmpty())
                TextButton({request(null)},Modifier.testTag("yt_retry")) { Text("Retry") }
        }
        if(results.isNotEmpty()) item {
            Text("YouTube results",style=MaterialTheme.typography.titleLarge,color=palette.text15,
                modifier=Modifier.padding(start=6.dp,top=10.dp))
        }
        items(results.distinctBy { it.id },key={it.id}) { hit ->
            val id=YouTubeAudio.idForMedia(hit.uriString) ?: return@items
            val song=tracks.firstOrNull { it.id==hit.id } ?: hit
            TrackRowItem(song,currentId==song.id,playing,{request(id)},{favorite(song)},{queue(song)},{playlist(song)},Modifier.testTag("yt_result_$id"))
        }
        item { footer() }
    }
}
