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

@Composable
internal fun LanguagePills(tracks:List<Track>, language:String, select:(String)->Unit) {
    val p=LocalTometoPalette.current
    val available=OpenCatalog.recordings.map { it.language }.distinct().filter { key -> tracks.any { it.genre==key } }
    if(available.isEmpty()) return
    LazyRow(contentPadding=PaddingValues(horizontal=17.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items(listOf("All")+available) { key ->
            val active=language==key
            Box(Modifier.clip(CircleShape).background(if(active)p.accent5 else p.hoverWash)
                .clickable {select(key)}.testTag("language_"+key).heightIn(min=44.dp)
                .padding(horizontal=17.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
                Text(key,style=MaterialTheme.typography.labelLarge,color=if(active)p.onAccent else p.text15,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}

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
    list: LazyListState, bottom: Dp, onPlay: (Track,List<Track>)->Unit,
    onFiles:()->Unit,  modifier:Modifier=Modifier
) {
    val p = LocalTometoPalette.current
    val day = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val pool = remember(tracks,online,language) { homePool(tracks,online,language) }
    val mix = remember(pool,day,recent) { dailyQueue(pool,day,recent) }
    val local = remember(tracks) { localQueue(tracks).filter { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE } }
    val library = local.filter { it.id!=state.currentTrack?.id && (!online || language=="All" || it.genre==language) }
    val byId=library.associateBy {it.id}
    val previous=recent.firstOrNull { song ->
        song.id!=state.currentTrack?.id && tracks.any {it.id==song.id} &&
        (song.id in byId || online && song.sourceType==AudioSourceType.ONLINE && (language=="All" || song.genre==language))
    }
    val trending=popular.mapNotNull {byId[it.id]}.filterNot {it.id==previous?.id}.distinctBy {it.id}.take(12)
    val personal=library.filterNot {it.id==previous?.id || it in trending}
    val emptyDevice = !online && local.none { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE }
    Box(modifier.fillMaxSize(), contentAlignment=Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max=820.dp).fillMaxSize().testTag("discover"),state=list,
            contentPadding=PaddingValues(top=6.dp,bottom=bottom+26.dp),
            verticalArrangement=Arrangement.spacedBy(19.dp)) {
            item("daily") {
                Box(Modifier.fillMaxWidth().padding(horizontal=17.dp).heightIn(min=196.dp)
                    .liquid(p,29.dp).testTag("daily_mix")) {
                    SleeveScene(day, Modifier.matchParentSize(),hero=true)
                    Column(Modifier.fillMaxWidth().padding(start=14.dp,end=10.dp,top=19.dp,bottom=18.dp)) {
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
                            language!="All" -> language+"  ·  "+pool.size+" tracks"
                            else -> "Across seven languages"
                        },color=p.textSecondary,style=MaterialTheme.typography.bodyMedium,maxLines=2)
                        Spacer(Modifier.height(19.dp))
                        if(mix.isNotEmpty()) Row(verticalAlignment=Alignment.CenterVertically) {
                        Button(onClick={onPlay(mix.first(),mix)},
                            modifier=Modifier.heightIn(min=46.dp).testTag("play_daily_mix"),
                            colors=ButtonDefaults.buttonColors(containerColor=p.accent5,contentColor=p.onAccent),
                            contentPadding=PaddingValues(horizontal=10.dp)) {
                            Icon(Icons.Rounded.PlayArrow,null,Modifier.size(22.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Play mix",fontWeight=FontWeight.Bold)
                        }
                        if(mix.size>1) TextButton(onClick={
                            val song=mix.filterNot {it.id==state.currentTrack?.id}.ifEmpty {mix}.random()
                            onPlay(song,mix)
                        },contentPadding=PaddingValues(horizontal=6.dp),modifier=Modifier.testTag("surprise")) {
                            Text("Surprise me",color=p.text15)
                        }
                        }
                    }
                }
            }
            if(online) item("languages") {LanguagePills(tracks.filter {it.id in OpenCatalog.byId},language,selected)}
            if(emptyDevice) item { TextButton(onFiles) {Text("Find songs on this phone")} }
            if(previous!=null) item("continue") {
                ShelfTitle("Pick up where you left off")
                Row(Modifier.fillMaxWidth().padding(horizontal=17.dp).liquid(p,20.dp)
                    .clickable { onPlay(previous,listOf(previous)) }.padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                    AlbumArtwork(previous,Modifier.size(52.dp),12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { SongCaption(previous) }
                    Text(formatDuration(previous.durationMs),color=p.textMuted)
                    Icon(Icons.Rounded.PlayArrow,"Play",Modifier.padding(8.dp),tint=p.accent5)
                }
            }
            if(personal.isNotEmpty()) item("made_for_you") {
                ShelfTitle("Made for you")
                SongRail(dailyQueue(personal,day,recent),onPlay)
            }
            if(trending.isNotEmpty()) item("top") {
                ShelfTitle("Trending in your library")
                SongRail(trending,onPlay)
            }
        }
    }
}

@Composable private fun ShelfTitle(title:String) {
    val p=LocalTometoPalette.current
    Row(Modifier.fillMaxWidth().padding(start=18.dp,end=14.dp,bottom=11.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,
            fontSize=21.sp,letterSpacing=(-.7).sp,color=p.text15)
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
                        .clip(CircleShape).background(Color(0xB4111A23)),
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
