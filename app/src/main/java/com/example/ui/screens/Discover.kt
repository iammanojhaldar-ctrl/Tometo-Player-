package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppDestination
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
                override fun onCapabilitiesChanged(network:Network, caps:NetworkCapabilities) = check()
                override fun onLost(network:Network) = check()
            }
            check()
            runCatching { connectivity?.registerDefaultNetworkCallback(callback) }
            awaitClose { runCatching { connectivity?.unregisterNetworkCallback(callback) } }
        }.distinctUntilChanged().conflate()
    }
    return updates.collectAsState(initial=hasConnection(context)).value
}

internal val languages = linkedMapOf("All" to "All", "Bengali" to "বাংলা", "Hindi" to "हिन्दी",
    "Bhojpuri" to "भोजपुरी", "Kannada" to "ಕನ್ನಡ", "Malayalam" to "മലയാളം",
    "Telugu" to "తెలుగు", "Odia" to "ଓଡ଼ିଆ")

internal fun homePool(all: List<Track>, online: Boolean, language: String): List<Track> {
    if (online) {
        val streams = all.filter { it.sourceType == AudioSourceType.ONLINE && (language=="All" || it.genre==language) }
        if (streams.isNotEmpty()) return streams
    }
    val local = localQueue(all).filter { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE }
    return local
}

internal fun dailyQueue(pool:List<Track>, day:Int, recent:List<Track>) =
    listeningOrder(pool.shuffled(Random(day)),recent,null)

@Composable
fun Discover(
    tracks: List<Track>, recent: List<Track>, popular: List<Track>, state: PlaybackUiState,
    online: Boolean, language: String, selected: (String)->Unit,
    list: LazyListState, bottom: Dp, onPlay: (Track,List<Track>)->Unit, onResume:()->Unit,
    onFiles:()->Unit, onSearch:(String)->Unit, onPick:()->Unit, modifier:Modifier=Modifier
) {
    val p = LocalTometoPalette.current
    val day = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val pool = remember(tracks,online,language) { homePool(tracks,online,language) }
    val mix = remember(pool,day,recent) { dailyQueue(pool,day,recent) }
    val local = remember(tracks) { localQueue(tracks).filter { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE } }
    val music = remember(tracks,online,local) {
        (if(online) tracks else local).filterNot { it.sourceType==AudioSourceType.IMPORTED_DOCUMENT }
    }
    val previous = remember(recent,music) { recent.filter { it in music } }
    val trending = remember(popular,music) { popular.filter { it in music } }
    val artists = remember(music) { music.filter { it.artist!="Unknown Artist" }.groupBy { it.artist } }
    val songs = remember(music,day) { music.shuffled(Random(day+2)) }
    val emptyDevice = !online && local.none { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE }
    Box(modifier.fillMaxSize(), contentAlignment=Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max=820.dp).fillMaxSize().testTag("discover"),state=list,
            contentPadding=PaddingValues(top=6.dp,bottom=bottom+26.dp),
            verticalArrangement=Arrangement.spacedBy(19.dp)) {
            item("daily") {
                Box(Modifier.fillMaxWidth().padding(horizontal=17.dp).heightIn(min=196.dp)
                    .liquid(p,29.dp).testTag("daily_mix")) {
                    SleeveScene(day, Modifier.matchParentSize(),hero=true)
                    Column(Modifier.fillMaxWidth(.64f).padding(start=21.dp,top=19.dp,bottom=18.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(if(online) Icons.Rounded.AutoAwesome else Icons.Rounded.OfflineBolt, null,
                                Modifier.size(16.dp),tint=p.accent5)
                            Spacer(Modifier.width(7.dp))
                            Text(if(online) "FOR YOU" else "OFFLINE", color=p.accent5, letterSpacing=1.9.sp,
                                fontSize=11.sp,lineHeight=16.sp,fontWeight=FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(if(online)"Daily Mix" else if(emptyDevice)"Offline Mix" else "My Music",
                            style=MaterialTheme.typography.displaySmall, color=p.text15,fontSize=34.sp,
                            lineHeight=37.sp,letterSpacing=(-1.25).sp,maxLines=2)
                        Text(when{
                            emptyDevice -> "Scan your phone for music"
                            !online -> "${pool.size} on this device"
                            language!="All" -> languages[language].orEmpty()+"  ·  "+pool.size+" tracks"
                            else -> "Across seven languages"
                        },color=p.textSecondary,style=MaterialTheme.typography.bodyMedium,maxLines=2)
                        Spacer(Modifier.height(19.dp))
                        Button(onClick={mix.firstOrNull()?.let { onPlay(it,mix) }},enabled=mix.isNotEmpty(),
                            modifier=Modifier.heightIn(min=46.dp).testTag("play_daily_mix"),
                            colors=ButtonDefaults.buttonColors(containerColor=p.accent5,contentColor=p.onAccent),
                            contentPadding=PaddingValues(horizontal=16.dp)) {
                            Icon(Icons.Rounded.PlayArrow,null,Modifier.size(22.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Play mix",fontWeight=FontWeight.Bold)
                        }
                    }
                }
            }
            if(online) item("languages") {
                LazyRow(contentPadding=PaddingValues(horizontal=17.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    items(languages.keys.toList()) { key ->
                        val on=language==key
                        Box(Modifier.clip(CircleShape).background(if(on)p.accent5 else p.hoverWash)
                            .border(1.dp, if(on)p.accent5 else p.glassStroke,CircleShape)
                            .clickable { selected(key) }.testTag("language_"+key).heightIn(min=42.dp)
                            .padding(horizontal=17.dp, vertical=6.dp),contentAlignment=Alignment.Center) {
                            Text(languages.getValue(key), style=MaterialTheme.typography.labelLarge,
                                color=if(on)p.onAccent else p.text15, fontWeight=FontWeight.SemiBold)
                        }
                    }
                }
            } else if(emptyDevice) item("local_permission") {
                TextButton(onClick=onFiles,modifier=Modifier.padding(horizontal=13.dp)) {
                    Icon(Icons.Rounded.Folder,null)
                    Text("   Find songs on this phone")
                }
            }
            if(previous.isNotEmpty()) item("continue") {
                val song=previous.first()
                ShelfTitle("Continue listening")
                Row(Modifier.fillMaxWidth().padding(horizontal=17.dp).liquid(p,20.dp)
                    .clickable { if(song.id==state.currentTrack?.id) onResume() else onPlay(song,previous) }
                    .padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                    AlbumArtwork(song,Modifier.size(52.dp),12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { SongCaption(song) }
                    Icon(if(song.id==state.currentTrack?.id && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Continue",Modifier.padding(8.dp),tint=p.accent5)
                }
            }
            item("made_for_you") {
                val title=if(online && language!="All") languages[language].orEmpty() + " picks" else "Made for you"
                ShelfTitle(title,if(online)"Search" else "My files") {
                    if(online) onSearch(if(language=="All") "" else "$language songs") else onFiles()
                }
                if (mix.isNotEmpty()) SongRail(mix,onPlay) else Text("No songs yet. Scan your device or import music.", color=p.textSecondary, modifier=Modifier.padding(horizontal=18.dp))
            }
            item("choice") {
                Row(Modifier.fillMaxWidth().padding(horizontal=17.dp).liquid(p,22.dp)
                    .clickable(onClick=onPick).testTag("tometo_choice").padding(15.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(p.accent5.copy(.14f)),
                        contentAlignment=Alignment.Center) { Icon(Icons.Rounded.AutoAwesome,null,tint=p.accent5) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Tometo’s choice",fontWeight=FontWeight.Bold,color=p.text15)
                        Text("Pick a song for me",style=MaterialTheme.typography.bodySmall,color=p.textSecondary)
                    }
                    Icon(Icons.Rounded.ArrowForward,"Pick a song",tint=p.accent5)
                }
            }
            if(trending.isNotEmpty()) item("top") {
                ShelfTitle("Trending in your library")
                SongRail(trending.take(12),onPlay)
            }
            if(songs.isNotEmpty()) item("moods") {
                ShelfTitle("Mood & moments")
                LazyRow(contentPadding=PaddingValues(horizontal=17.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    items(listOf("Slow evenings","Morning light","Unwind")) { label ->
                        val queue = when(label) {
                            "Slow evenings" -> songs.filter { it.genre in setOf("Bengali","Neo-Soul","Chillstep","Ambient Pop") }
                            "Morning light" -> songs.filter { it.genre in setOf("Kannada","Electronic","Telugu","Odia") }
                            else -> songs.filter { it.genre in setOf("Hindi","Malayalam","Bhojpuri","Ambient Pop") }
                        }.ifEmpty { songs }
                        Box(Modifier.width(166.dp).height(94.dp).clip(RoundedCornerShape(18.dp))
                            .clickable { queue.firstOrNull()?.let{ onPlay(it,queue) } }) {
                            SleeveScene(label.hashCode(),Modifier.matchParentSize())
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xD607101B)))))
                            Text(label,color=Color.White,fontWeight=FontWeight.Bold,
                                modifier=Modifier.align(Alignment.BottomStart).padding(12.dp))
                        }
                    }
                }
            }
            if(artists.isNotEmpty()) item("artists") {
                ShelfTitle("Discover artists")
                LazyRow(contentPadding=PaddingValues(horizontal=17.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    items(artists.keys.take(20)) { artist ->
                        val queue = artists.getValue(artist)
                        Column(Modifier.width(102.dp).clickable { onPlay(queue.first(),queue) },
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            AlbumArtwork(queue.first(),Modifier.size(84.dp).clip(CircleShape),44.dp)
                            Spacer(Modifier.height(7.dp))
                            Text(artist,style=MaterialTheme.typography.labelLarge,maxLines=1,color=p.text15,
                                overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if(previous.size>1) item("recent") {
                ShelfTitle("Recently played")
                SongRail(previous.drop(1),onPlay)
            }
        }
    }
}

@Composable private fun ShelfTitle(title:String, action:String?=null,onClick:()->Unit={}) {
    val p=LocalTometoPalette.current
    Row(Modifier.fillMaxWidth().padding(start=18.dp,end=14.dp,bottom=11.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,
            fontSize=21.sp,letterSpacing=(-.7).sp,color=p.text15)
        if(action!=null) Text(action,Modifier.clip(CircleShape).clickable(onClick=onClick)
            .padding(horizontal=6.dp,vertical=6.dp),color=p.accent5,style=MaterialTheme.typography.labelLarge)
    }
}

@Composable private fun SongCaption(song:Track) {
    val p=LocalTometoPalette.current
    Text(song.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall,
        color=p.text15,fontWeight=FontWeight.Bold)
    Text(song.artist,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,
        color=p.textMuted)
}

@Composable private fun SongRail(songs:List<Track>,onPlay:(Track,List<Track>)->Unit) {
    LazyRow(contentPadding=PaddingValues(horizontal=17.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        items(songs.take(16),key={it.id}) { song ->
            Column(Modifier.width(141.dp).clickable { onPlay(song,songs) }.testTag("mix_"+song.id)) {
                Box {
                    AlbumArtwork(song,Modifier.size(141.dp),19.dp)
                    Box(Modifier.align(Alignment.BottomEnd).padding(9.dp).size(33.dp)
                        .clip(CircleShape).background(Color(0xB4111A23)).border(1.dp,Color.White.copy(.36f),CircleShape),
                        contentAlignment=Alignment.Center) {Icon(Icons.Rounded.PlayArrow,null,Modifier.size(20.dp),tint=Color.White)}
                }
                Spacer(Modifier.height(8.dp))
                SongCaption(song)
            }
        }
    }
}
@Composable
fun MyFiles(tracks:List<Track>, state:PlaybackUiState, scanning:Boolean, bottom:Dp,
            scan:()->Unit, importFiles:()->Unit, play:(Track,List<Track>)->Unit, like:(Track)->Unit,
            queue:(Track)->Unit, playlist:(Track)->Unit, modifier:Modifier=Modifier) {
    val p=LocalTometoPalette.current
    var query by rememberSaveable{mutableStateOf("")}
    var manual by rememberSaveable{mutableStateOf(false)}
    val audio=remember(tracks,manual,query) {
        tracks.filter{ it.sourceType == (if(manual) AudioSourceType.IMPORTED_DOCUMENT else AudioSourceType.DEVICE_MEDIA_STORE)
            && it.matchesMusic(query) }
    }
    Box(modifier.fillMaxSize(), contentAlignment=Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max=790.dp).fillMaxSize().testTag("my_files"),
            contentPadding=PaddingValues(start=17.dp,end=17.dp,top=8.dp,bottom=bottom+18.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.fillMaxWidth().liquid(p).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("On this phone",style=MaterialTheme.typography.headlineSmall,color=p.text15)
                    Text("Scan for music. Voice notes and call recordings are filtered by name and folder. Import any audio manually.",
                        style=MaterialTheme.typography.bodyMedium,color=p.textSecondary,modifier=Modifier.fillMaxWidth(.82f))
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Button(onClick={manual=false; scan()},enabled=!scanning,modifier=Modifier.weight(1f).testTag("files_scan")) {
                            Text(if(scanning)"Scanning…" else "Scan music")
                        }
                        OutlinedButton(onClick={manual=true;importFiles()},modifier=Modifier.weight(1f).testTag("files_import"),
                            border=BorderStroke(1.dp,p.accent5.copy(.7f))) { Text("Import") }
                    }
                }
            }
            item {
                OutlinedTextField(query,{query=it},singleLine=true, leadingIcon={Icon(Icons.Rounded.Search,null)},
                    placeholder={ Text("Search this phone") },shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth())
            }
            item {
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    FilterChip(!manual,{manual=false},label={Text("Scanned")})
                    FilterChip(manual,{manual=true},label={Text("Imported")})
                }
            }
            if(audio.isEmpty()) item {
                Text(if(query.isNotBlank())"No matches" else if(manual)"Imported audio appears here." else "Tap Scan music to find your songs.",
                    color=p.textSecondary,modifier=Modifier.padding(10.dp))
            }
            items(audio,key={it.id}) { track ->
                TrackRowItem(track,state.currentTrack?.id==track.id,state.isPlaying,{play(track,audio)},
                    {like(track)},{queue(track)},{playlist(track)})
            }
        }
    }
}
