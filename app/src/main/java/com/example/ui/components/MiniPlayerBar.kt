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

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.*
import android.os.Build

@Composable
fun AppHeader(destination: AppDestination, onHome: () -> Unit, onBack: () -> Unit,
              onSettings: () -> Unit, openAssistant:()->Unit, live:Boolean, track:Track?, options:(Track)->Unit, router:Boolean=false) {
    val p=LocalTometoPalette.current
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(66.dp).padding(horizontal=12.dp),
        verticalAlignment=Alignment.CenterVertically) {
        val assistant: @Composable () -> Unit = {
            IconButton(openAssistant,Modifier.testTag("top_bar_tometo")
                .background(if(live) p.accent5.copy(.16f) else Color.Transparent,CircleShape)) {
                when {
                    live && com.example.ai.LiveService.muted -> Icon(Icons.Rounded.MicOff,"Live controls, microphone muted",tint=p.accent5)
                    live -> Icon(Icons.Rounded.GraphicEq,"Live controls",tint=p.accent5)
                    destination==AppDestination.TOMETO -> Icon(Icons.Rounded.Mic,"Gemini Live",tint=p.accent5)
                    else -> Icon(Icons.Rounded.ChatBubbleOutline,"Tometo AI",tint=p.accent5)
                }
            }
        }
        if(destination==AppDestination.PLAYER) {
            IconButton(onBack,Modifier.testTag("collapse_player")) {Icon(Icons.Rounded.KeyboardArrowDown,"Close player",tint=p.text15)}
            val source=when(track?.sourceType) {
                AudioSourceType.ONLINE -> "YouTube"
                AudioSourceType.IMPORTED_DOCUMENT -> "Imports"
                else -> "Library"
            }
            Text("Playing from $source",Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=p.text15)
            assistant()
            if(track!=null) IconButton({options(track)}) {Icon(Icons.Rounded.MoreVert,"More options",tint=p.text15)}
        } else {
            Row(Modifier.weight(1f).clickable(onClick=onHome),verticalAlignment=Alignment.CenterVertically) {
                TometoBrandLogo(tint=p.accent5,modifier=Modifier.size(31.dp))
                Spacer(Modifier.width(7.dp))
                Text(when(destination) {
                    AppDestination.SEARCH -> "Search"
                    AppDestination.TOMETO -> "Tometo AI"
                    AppDestination.LIBRARY -> "Library"
                    else -> "Tometo Music"
                },fontSize=if(LocalConfiguration.current.screenWidthDp<372) 17.sp else 20.sp,
                    fontWeight=FontWeight.Bold,color=p.text15,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            if(live || destination!=AppDestination.TOMETO || !router) assistant()
            IconButton(onSettings,Modifier.testTag("top_bar_settings_button")) {Icon(Icons.Rounded.Settings,"Settings",tint=p.text15)}
        }
    }
}

@Composable
private fun BoxScope.RefractedLayer(backdrop: GraphicsLayer) {
    val surface = LocalTometoPalette.current.surfaceElevated
    if (Build.VERSION.SDK_INT < 31) {
        // Keep scrolling labels from showing through the dock on older devices.
        Box(Modifier.matchParentSize().background(surface.copy(.88f)))
        return
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.matchParentSize().onGloballyPositioned { origin = it.positionInRoot() }
        .blur(20.dp).drawWithContent {
            if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                translate(-origin.x, -origin.y) { drawLayer(backdrop) }
            } else {
                drawRect(surface.copy(.88f))
            }
        })
}

@Composable
fun FloatingDock(destination: AppDestination, backdrop: GraphicsLayer, state:PlaybackUiState,
                 onNavigate:(AppDestination)->Unit,
                 onToggle:()->Unit,onNext:()->Unit,onLike:(Track)->Unit,hideMiniPlayer:Boolean=false) {
    val p=LocalTometoPalette.current
    val track=state.currentTrack.takeIf {destination!=AppDestination.PLAYER && !hideMiniPlayer}
    val shape=RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=13.dp, vertical=8.dp),
        contentAlignment=Alignment.Center) {
        Box(Modifier.widthIn(max=600.dp).fillMaxWidth().shadow(16.dp,shape).clip(shape)) {
            RefractedLayer(backdrop)
            Column(Modifier.fillMaxWidth().liquid(p,30.dp,true).padding(6.dp)) {
                if(track!=null) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(p.hoverWash)) {
                        Row(Modifier.height(60.dp).fillMaxWidth().clickable { onNavigate(AppDestination.PLAYER) }
                            .testTag("mini_player_bar").padding(horizontal=9.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            AlbumArtwork(track,Modifier.size(42.dp),11.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(track.title, style=MaterialTheme.typography.titleSmall, fontWeight=FontWeight.Bold,
                                    color=p.text15,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Text(track.artist,style=MaterialTheme.typography.bodySmall,color=p.textSecondary,
                                    maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                            IconButton(onClick={onLike(track)},modifier=Modifier.testTag("mini_favourite")) {
                                Icon(if(track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    if(track.isFavorite) "Unlike" else "Like",tint=if(track.isFavorite)p.heart else p.text15,
                                    modifier=Modifier.size(22.dp))
                            }
                            IconButton(onClick=onToggle,modifier=Modifier.testTag("mini_player_play_pause_button")) {
                                if(state.isBuffering) CircularProgressIndicator(Modifier.size(24.dp),p.accent5,2.dp)
                                else Icon(if(state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    if(state.isPlaying)"Pause" else "Play",tint=p.text15,modifier=Modifier.size(29.dp))
                            }
                            IconButton(onClick=onNext,enabled=state.canSkipNext,modifier=Modifier.testTag("mini_player_next_button")) {
                                Icon(Icons.Rounded.SkipNext,"Next",tint=p.text15.copy(alpha=if(state.canSkipNext) 1f else .38f),modifier=Modifier.size(25.dp))
                            }
                        }
                        val fraction=(state.positionMs.toFloat()/state.durationMs.coerceAtLeast(1)).coerceIn(0f,1f)
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal=16.dp).height(2.dp).background(p.outlineSubtle)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(p.accent5))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    listOf(Triple("Home",Icons.Rounded.Home,AppDestination.HOME),
                        Triple("Search",Icons.Rounded.Search,AppDestination.SEARCH),
                        Triple("Library",Icons.Rounded.LibraryMusic,AppDestination.LIBRARY)).forEach { (name,icon,route) ->
                        val active=route==destination
                        val ink=if(active) p.accent5 else p.textSecondary
                        Column(Modifier.weight(1f).heightIn(min=54.dp).clip(RoundedCornerShape(24.dp))
                            .background(if(active)p.accent5.copy(if(p.isDark).11f else .10f) else Color.Transparent)
                            .semantics { selected=active }.clickable(role=Role.Tab) { onNavigate(route) }
                            .testTag("nav_"+route.name.lowercase()+"_button").padding(vertical=5.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                            Icon(icon,null,modifier=Modifier.size(23.dp),tint=ink)
                            Text(name,fontSize=11.sp,lineHeight=15.sp,fontWeight=FontWeight.SemiBold,color=ink,
                                maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
