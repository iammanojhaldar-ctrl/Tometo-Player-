package com.example.ui.screens

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.components.*
import com.example.sources.*
import android.net.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Calendar
import kotlin.random.Random

@Composable
fun onlineState(): Boolean {
    val context = LocalContext.current.applicationContext
    val connectivity = remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    val updates = remember(connectivity) {
        callbackFlow {
            fun check() {
                val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
                trySend(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            }
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = check()
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = check()
                override fun onLost(network: Network) = check()
            }
            check()
            runCatching { connectivity?.registerDefaultNetworkCallback(callback) }
            awaitClose { runCatching { connectivity?.unregisterNetworkCallback(callback) } }
        }.distinctUntilChanged().conflate()
    }
    return updates.collectAsState(initial = hasConnection(context)).value
}

private fun isUserOfflineTrack(track: Track): Boolean =
    (track.sourceType == AudioSourceType.DEVICE_MEDIA_STORE ||
        track.sourceType == AudioSourceType.IMPORTED_DOCUMENT) && track.isAutomaticMusic()

internal fun homePool(all: List<Track>, online: Boolean): List<Track> {
    if (online) {
        val streams = all.filter { it.isSavedYouTube() }
        if (streams.isNotEmpty()) return streams
    }
    return localQueue(all).filter(::isUserOfflineTrack)
}

internal fun dailyQueue(pool: List<Track>, day: Int, recent: List<Track>, current: String? = null): List<Track> {
    val ranked = listeningOrder(pool.distinctBy { it.id }.shuffled(Random(day)), recent, current)
    // Interleave repeated artists within a short window, preserving preference order elsewhere.
    val result = ranked.toMutableList()
    for (i in 1 until result.size) {
        val last = result[i-1].artist
        if (!knownTag(last) || !result[i].artist.equals(last,true)) continue
        val next = (i+1 until minOf(result.size,i+7)).firstOrNull {
            result[it].id != current && !result[it].artist.equals(last,true)
        } ?: continue
        java.util.Collections.swap(result,i,next)
    }
    return result
}

internal data class Shelves(val library: List<Track>, val previous: Track?,
    val trending: List<Track>, val personal: List<Track>)

internal fun shelves(tracks: List<Track>, recent: List<Track>, popular: List<Track>,
                     online: Boolean, current: String?, day: Int): Shelves {
    val played = (recent + popular).mapTo(hashSetOf()) { it.id }
    val library = tracks.filter { it.id != current && (isUserOfflineTrack(it) ||
        online && it.isSavedYouTube() && (it.isFavorite || it.id in played)) }.distinctBy { it.id }
    val byId = library.associateBy { it.id }
    val previous = recent.firstOrNull { it.id in byId }
    val trending = popular.mapNotNull { byId[it.id] }.filterNot { it.id == previous?.id }
        .distinctBy { it.id }.take(minOf(12, maxOf(1,library.size / 2)))
    val used = trending.mapTo(hashSetOf()) { it.id }
    previous?.let { used.add(it.id) }
    val personal = if (played.isEmpty() && library.none { it.isFavorite }) emptyList()
        else dailyQueue(library,day,recent).filterNot { it.id in used }
    return Shelves(library,previous,trending,personal)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun Discover(
    tracks: List<Track>,
    recent: List<Track>,
    popular: List<Track>,
    state: PlaybackUiState,
    online: Boolean,
    openOnline: () -> Unit,
    list: LazyListState,
    bottom: Dp,
    onPlay: (Track, List<Track>) -> Unit,
    onFiles: () -> Unit,
    modifier: Modifier = Modifier,
    onResume: (Track, List<Track>) -> Unit = onPlay,
    onBrowseImports: () -> Unit = onFiles
) {
    val p = LocalTometoPalette.current
    val day = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val pool = remember(tracks, online) { homePool(tracks, online) }
    val current = state.currentTrack?.id
    val mix = remember(pool,day,recent,current) { dailyQueue(pool,day,recent,current) }
    val (library,previous,trending,personal) = remember(tracks,recent,popular,online,current,day) {
        shelves(tracks,recent,popular,online,current,day)
    }
    val hasImports = remember(tracks) { tracks.any { it.sourceType == AudioSourceType.IMPORTED_DOCUMENT } }
    val emptyDevice = !online && pool.isEmpty()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 820.dp).fillMaxSize().testTag("discover"), state = list,
            contentPadding = PaddingValues(top = 6.dp, bottom = bottom + 26.dp),
            verticalArrangement = Arrangement.spacedBy(19.dp)) {
            item("daily") {
                Box(Modifier.fillMaxWidth().padding(horizontal = 17.dp).heightIn(min = 218.dp)
                    .liquid(p, 29.dp).testTag("daily_mix")) {
                    SleeveScene(day, Modifier.matchParentSize(), hero = true)
                    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 19.dp, bottom = 18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (online) Icons.Rounded.AutoAwesome else Icons.Rounded.OfflineBolt, null,
                                Modifier.size(16.dp), tint = p.accent5)
                            Spacer(Modifier.width(7.dp))
                            Text(if (online) "FOR YOU" else "OFFLINE", color = p.accent5, letterSpacing = 1.9.sp,
                                fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(if (online) "Daily Mix" else if (emptyDevice) "Offline Mix" else "My Music",
                            style = MaterialTheme.typography.displaySmall, color = p.text15, fontSize = 37.sp, fontWeight = FontWeight.Bold,
                            lineHeight = 42.sp, letterSpacing = (-1.25).sp, maxLines = 2)
                        Text(when {
                            emptyDevice && hasImports -> "Open your imported audio"
                            emptyDevice -> "Scan your phone for music"
                            !online -> "${pool.size} on this device"
                            mix.isEmpty() -> "Find music on YouTube"
                            else -> "${mix.size} tracks · Your library"
                        }, color = p.textSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Spacer(Modifier.height(30.dp))
                        if (online && mix.isEmpty()) Button(openOnline) { Text("Search YouTube") }
                        if (mix.isNotEmpty()) FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            Button(onClick = { onPlay(mix.first(), mix) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("play_daily_mix"),
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent5, contentColor = p.onAccent),
                                contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(22.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Play mix", fontWeight = FontWeight.Bold)
                            }
                            if (mix.size > 1) TextButton(onClick = {
                                val song = mix.filterNot { it.id == state.currentTrack?.id }.ifEmpty { mix }.random()
                                onPlay(song, mix)
                            }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.heightIn(min=48.dp).liquid(p,24.dp).testTag("surprise")) {
                                Text("Surprise me", color = p.text15)
                            }
                        }
                    }
                }
            }
            if (emptyDevice) item { TextButton(onFiles) { Text("Find songs on this phone") } }
            if (mix.isEmpty() && hasImports) item { TextButton(onBrowseImports) { Text("Browse imported audio") } }
            if (previous != null) item("continue") {
                val resumeQueue = remember(previous,library) {
                    listOf(previous) + library.filter { it.id != previous.id &&
                        it.isSavedYouTube() == previous.isSavedYouTube() }
                }
                ShelfTitle("Pick up where you left off")
                Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp).liquid(p, 20.dp)
                    .clickable { onResume(previous, resumeQueue) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AlbumArtwork(previous, Modifier.size(52.dp), 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { SongCaption(previous) }
                    Text(
                        if (previous.lastPositionMs > 0L)
                            "${formatDuration(previous.lastPositionMs)} / ${formatDuration(previous.durationMs)}"
                        else formatDuration(previous.durationMs),
                        color = p.textMuted
                    )
                    Icon(Icons.Rounded.PlayArrow, "Resume", Modifier.padding(8.dp), tint = p.accent5)
                }
            }
            if (personal.isNotEmpty()) item("made_for_you") {
                ShelfTitle("Made for you")
                SongRail(personal, onPlay, featured = true)
            }
            if (trending.isNotEmpty()) item("top") {
                ShelfTitle("Trending in your library")
                SongRail(trending, onPlay)
            }
        }
    }
}

@Composable private fun ShelfTitle(title: String) {
    val p = LocalTometoPalette.current
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
            fontSize = 21.sp, letterSpacing = (-.7).sp, color = p.text15)
    }
}

@Composable private fun SongCaption(song: Track) {
    val p = LocalTometoPalette.current
    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
        color = p.text15, fontWeight = FontWeight.Bold)
    Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
        color = p.textMuted)
}

@Composable private fun SongRail(songs: List<Track>, onPlay: (Track, List<Track>) -> Unit, featured: Boolean = false) {
    val edge = if (featured) 165.dp else 132.dp
    LazyRow(contentPadding = PaddingValues(horizontal = 17.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(songs.take(16), key = { it.id }) { song ->
            Column(Modifier.width(edge).clickable { onPlay(song, songs) }.testTag("mix_" + song.id)) {
                Box {
                    AlbumArtwork(song, Modifier.size(edge), 19.dp)
                    Box(Modifier.align(Alignment.BottomEnd).padding(9.dp).size(33.dp)
                        .clip(CircleShape).background(Color(0xB4111A23)),
                        contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp), tint = Color.White) }
                }
                Spacer(Modifier.height(8.dp))
                SongCaption(song)
            }
        }
    }
}
