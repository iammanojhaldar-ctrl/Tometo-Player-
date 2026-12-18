package com.example.ui.components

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

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import android.provider.Settings
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.delay

internal fun safePosition(x:Float,y:Float) = Offset(x.coerceIn(0f,1f), y.coerceIn(0f,1f))

@Composable
fun PetLayer(state:PlaybackUiState,large:Boolean,roam:Boolean,top:Dp,bottom:Dp,reset:Int,atStart:Boolean=false,onTap:()->Unit) {
    val density=LocalDensity.current
    val context=LocalContext.current
    val motion=remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f }
    var x by rememberSaveable(reset) { mutableFloatStateOf(-1f) }
    var y by rememberSaveable(reset) { mutableFloatStateOf(-1f) }
    var moving by remember { mutableStateOf(false) }
    var asleep by remember { mutableStateOf(false) }
    var touch by remember { mutableIntStateOf(0) }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isPlaying, state.isBuffering, touch, large, state.currentTrack?.id) {
        asleep=false
        if(!state.isPlaying && !state.isBuffering) { delay(30000); asleep=true }
    }
    LaunchedEffect(roam,moving,asleep,motion,large,state.isPlaying) {
        if (!roam || moving || asleep || !motion) return@LaunchedEffect
        while(true) {
            delay(38)
            clock=(clock+if(state.isPlaying) .021f else .012f)%(2*PI.toFloat())
        }
    }
    // Header and transport buttons stay outside the drag area. The pet can also
    // park beside the wordmark when scrolling past the mix or browsing files.
    val status = (top - 66.dp).coerceAtLeast(0.dp)
    BoxWithConstraints(Modifier.fillMaxSize().padding(top=status,bottom=bottom+6.dp)) {
        if(maxHeight<118.dp) return@BoxWithConstraints
        val side = when {
            atStart -> 50.dp
            large -> minOf(112.dp,maxWidth*.282f)
            else -> 84.dp
        }.coerceAtMost(maxHeight-67.dp)
        val width = with(density){(maxWidth-side).toPx().coerceAtLeast(1f)}
        val height = with(density){(maxHeight-side).toPx().coerceAtLeast(1f)}
        val header = with(density){66.dp.toPx()}
        val heroWidth = minOf(820.dp,maxWidth)
        val baseX = with(density) {
            when {
                atStart -> 10.dp
                large -> (maxWidth-heroWidth)*.5f + (heroWidth-side)*.862f
                else -> (maxWidth-side-17.dp).coerceAtLeast(0.dp)
            }.toPx()
        }
        val baseY = with(density){(if(atStart) 8.dp else if(large) 134.dp else 93.dp).toPx()}
        fun position(): Offset {
            val active = roam && !moving && motion && !asleep
            val parked = atStart && x<0
            val range = when {
                !active -> 0f
                parked -> 2f
                large && x<0 -> minOf(27f,heroWidth.value*.065f)
                else -> 6f
            }
            val rise = if(parked) 2f else if (state.isPlaying) 10f else 6f
            val dx = range*sin(clock)*density.density
            val dy = if(active) rise*cos(clock*2)*density.density else 0f
            val px = if(x<0) baseX else x*width
            val py = if(y<0) baseY else header + y*(height-header)
            return Offset((px+dx).coerceIn(0f,width),(py+dy).coerceIn(if(parked)0f else header,height))
        }
        val touchArea=Modifier.offset {
            val here=position()
            IntOffset(here.x.roundToInt(),here.y.roundToInt())
        }.size(side).pointerInput(width,height,atStart) {
            detectDragGestures(onDragStart={
                val from = position()
                moving=true
                touch++
                x=from.x/width
                y=((from.y-header)/(height-header).coerceAtLeast(1f)).coerceIn(0f,1f)
            },onDragEnd={moving=false},onDragCancel={moving=false}) { change,delta ->
                change.consume()
                val next=safePosition(x+delta.x/width,y+delta.y/(height-header).coerceAtLeast(1f))
                x=next.x
                y=next.y
            }
        }
        Box(touchArea) {
            if (asleep) Text("z Z",color=LocalTometoPalette.current.text15,
                fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.TopEnd))
            TometoMascotButton(state.isPlaying,state.isBuffering,state.positionMs,
                onClick={touch++;onTap()},buttonSize=side,speed=state.playbackSpeed,sleeping=asleep,
                energy=when(state.currentTrack?.genre) {
                    "Chillstep","Bengali","Neo-Soul","Ambient Pop" -> .82f
                    "Electronic","Bhojpuri" -> 1.26f
                    else -> 1f
                })
        }
    }
}

@Composable
fun PetChat(pick:Track?,online:Boolean,onChoose:()->Unit,onVoice:()->Unit,onReset:()->Unit,onClose:()->Unit) {
    val p=LocalTometoPalette.current
    val context=LocalContext.current
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var supported by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val speaker=runCatching { TextToSpeech(context.applicationContext) { status ->
            supported=status==TextToSpeech.SUCCESS
        } }.getOrNull()
        engine=speaker
        onDispose { speaker?.stop();speaker?.shutdown() }
    }
    val line=if(online)"একটা গান বেছেছি, শুনবে?" else "নেট নেই। ফোনের গান শুনবে?"
    Dialog(onDismissRequest=onClose) {
        Column(Modifier.fillMaxWidth().liquid(p,28.dp,true).padding(20.dp).testTag("pet_chat"),
            verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Tometo",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,color=p.text15)
                IconButton(onClick=onClose){ Icon(Icons.Rounded.Close,"Close",tint=p.text15) }
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(line,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,color=p.text15)
                IconButton(onClick={
                    val voice=engine
                    val languages=listOf("bn","en")
                    val local=languages.firstNotNullOfOrNull { lang ->
                        voice?.voices?.firstOrNull { it.locale.language==lang && !it.isNetworkConnectionRequired }
                    }
                    if (voice!=null && local!=null) {
                        voice.voice=local
                        voice.speak(if(local.locale.language=="bn") line else "I picked a song for you. Want to listen?",
                            TextToSpeech.QUEUE_FLUSH,null,"tometo-greeting")
                    } else android.widget.Toast.makeText(context,"No offline voice installed",android.widget.Toast.LENGTH_SHORT).show()
                },enabled=supported) { Icon(Icons.Rounded.VolumeUp,"Read aloud",tint=p.accent5) }
            }
            if(pick!=null) Row(Modifier.fillMaxWidth().liquid(p,18.dp).clickable(onClick=onChoose)
                .testTag("pet_play_pick").padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                AlbumArtwork(pick,Modifier.size(46.dp),12.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(pick.title,color=p.text15,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold)
                    Text(pick.artist,color=p.textSecondary,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.PlayArrow,"Play pick",tint=p.accent5)
            }
            Button(onClick=onVoice,modifier=Modifier.fillMaxWidth()) { Text("Talk to Voice DJ") }
            TextButton(onClick=onReset,modifier=Modifier.fillMaxWidth().testTag("pet_reset")) { Text("Reset Tometo’s position") }
        }
    }
}
