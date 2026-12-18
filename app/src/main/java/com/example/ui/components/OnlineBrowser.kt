package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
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
    onQuery: (String) -> Unit,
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
    var missing by remember(query) { mutableStateOf(false) }
    var filter by rememberSaveable(query) { mutableStateOf("") }
    val online = remember(tracks, query, recent, filter, playback.currentTrack?.id) {
        val ranked = listeningOrder(tracks, recent, playback.currentTrack?.id)
        ranked.filter { it.id in OpenCatalog.byId &&
            (filter.isBlank() || it.genre == filter) && it.matchesMusic(query) }
    }

    fun launch(service: Service?) {
        missing = false
        val ok = if (service == null) ExternalPlayers.openNewPipe(context, query)
            else ExternalPlayers.open(context, query, service)
        if (ok) {
            message = ""
            onLeavePlayer()
        } else if (service == null) {
            missing = true
            message = "NewPipe isn't installed or can't handle this request. Try YouTube Music."
        } else {
            message = "No compatible app or browser is available."
        }
    }

    OutlinedTextField(
        value = query, onValueChange = { onQuery(it.take(4096)) },
        modifier = Modifier.fillMaxWidth().testTag("online_query"),
        shape = RoundedCornerShape(20.dp), singleLine = true,
        placeholder = { Text("Song, artist or shared link", color = palette.textMuted) },
        leadingIcon = { Icon(Icons.Rounded.Search, "Search", tint = palette.accent5) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) {
                Icon(Icons.Rounded.Close, "Clear", tint = palette.textMuted)
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.text15, unfocusedTextColor = palette.text15,
            focusedContainerColor = palette.hoverWash, unfocusedContainerColor = palette.hoverWash,
            focusedBorderColor = palette.accent5, unfocusedBorderColor = palette.glassStroke
        )
    )
    val provider = youtubeProvider
    val video = remember(query) { YouTubeAudio.idForLink(query) }
    val showPlayer = canOpen && (video != null || parsed == null)
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).testTag("online_scroll"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.fillMaxWidth().clip(shape)
                    .background(Brush.linearGradient(palette.sheetColors))
                    .border(1.dp, palette.glassStroke, shape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showPlayer && provider == null) Text(com.example.sources.SOURCE_DOWN,color=palette.text15)
                if (showPlayer && provider != null) {
                    key(query) {
                        YouTubePanel(query, video, provider, startSearch=startSearch, onPlay = { onPlay(it, listOf(it)) })
                    }
                    HorizontalDivider(color = palette.glassStroke)
                }
                Text(if (parsed != null) "Open link in" else "Search in another app",
                    fontWeight = FontWeight.Bold, color = palette.text15)
                if (invalid) {
                    Text("Use a YouTube video or playlist, a full Spotify link, or a song name.",
                        color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (parsed?.service != Service.SPOTIFY) {
                            SourceButton("YouTube Music", canOpen, Modifier.weight(1f), "open_youtube") {
                                launch(Service.YOUTUBE)
                            }
                        }
                        if (parsed?.service != Service.YOUTUBE) {
                            SourceButton("Spotify", canOpen, Modifier.weight(1f), "open_spotify") {
                                launch(Service.SPOTIFY)
                            }
                        }
                    }
                    if (parsed?.service != Service.SPOTIFY) {
                        SourceButton("Open in NewPipe", canOpen, Modifier.fillMaxWidth(), "open_newpipe") {
                            launch(null)
                        }
                    }
                    val info = when {
                        !canOpen -> "Enter a name or paste a link. Only the app you choose receives it."
                        parsed?.service == Service.SPOTIFY -> "Spotify handles playback under your account."
                        video == null && parsed?.service == Service.YOUTUBE -> "For in-app audio, share one video from the playlist."
                        else -> "These apps handle playback separately. YouTube Music may require Premium."
                    }
                    Text(message.ifEmpty { info }, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    if (missing) TextButton(onClick = {
                        if (!ExternalPlayers.showProject(context)) message = "No browser available."
                    }) { Text("NewPipe on GitHub", color = palette.accent5) }
                }
            }
        }
        if (parsed == null && !invalid) {
            item {
                Text(if (query.isBlank()) "Play here · Indian selections" else "Play here · ${online.size} matches",
                    style = MaterialTheme.typography.titleMedium, color = palette.text15,
                    fontWeight = FontWeight.Bold)
                Text("Online recordings · Credits below each track",
                    style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
            if (query.isBlank()) item {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("") + OpenCatalog.recordings.map { it.language }.distinct()) { lang ->
                        FilterChip(
                            selected = filter == lang, onClick = { filter = lang },
                            label = { Text(lang.ifBlank { "All" }) },
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = palette.text15, selectedContainerColor = palette.accent5,
                                selectedLabelColor = palette.onAccent
                            )
                        )
                    }
                }
            }
            if (online.isEmpty()) item {
                Text("No matching recording in this collection. Try another app above or search your files.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
            item {
                TextButton(onClick = onLocal, modifier = Modifier.testTag("online_local")) {
                    Icon(Icons.Rounded.LibraryMusic, null, tint = palette.accent5)
                    Spacer(Modifier.width(8.dp))
                    Text("Search offline library", color = palette.accent5)
                }
            }
            items(online, key = { it.id }) { track ->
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
        Text("Play in Tometo", color = palette.text15, fontWeight = FontWeight.Bold)
        SourceButton(
            if (video == null) "Search ${provider.label}" else "Play ${provider.label} audio",
            !busy, Modifier.fillMaxWidth(), if (video == null) "yt_search" else "yt_play"
        ) { request(video) }
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.accent5)
        Text(message.ifBlank { "Experimental · NewPipeExtractor · Only play content you have permission to stream." },
            style = MaterialTheme.typography.bodySmall, color = palette.textSecondary,
            modifier = Modifier.testTag("yt_status"))
        results.forEach { track ->
            val id = YouTubeAudio.idForMedia(track.uriString) ?: return@forEach
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(palette.hoverWash)
                .clickable(enabled = !busy, onClickLabel = "Play audio") { request(id) }
                .testTag("yt_result_$id").padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, null, tint = palette.accent5)
                Column(Modifier.weight(1f)) {
                    Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis, color = palette.text15,
                        style = MaterialTheme.typography.titleSmall)
                    Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Text(formatDuration(track.durationMs), style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted)
            }
        }
    }
}
