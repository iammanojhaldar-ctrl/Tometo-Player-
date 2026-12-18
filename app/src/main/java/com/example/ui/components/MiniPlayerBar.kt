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
              onTheme: () -> Unit, onSettings: () -> Unit, onVoice: () -> Unit, petAtStart: Boolean = false) {
    val p = LocalTometoPalette.current
    val expanded = destination == AppDestination.PLAYER
    val narrow = LocalConfiguration.current.screenWidthDp < 372 || LocalDensity.current.fontScale > 1.12f
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(66.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (expanded) {
            IconButton(onClick = onBack,modifier = Modifier.testTag("collapse_player")) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Close player",tint=p.text15)
            }
        }
        Row(Modifier.weight(1f).clickable(onClick=if(expanded) onBack else onHome)
            .testTag("brand_home_button"),verticalAlignment = Alignment.CenterVertically) {
            if(petAtStart) {
                Spacer(Modifier.width(51.dp))
            } else if(!expanded) {
                TometoBrandLogo(tint=p.accent5,modifier=Modifier.size(31.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(when(destination){
                AppDestination.FILES -> "My Files"
                AppDestination.LIBRARY -> "Library"
                AppDestination.PLAYER -> "Now playing"
                else -> "Tometo Player"
            }, style=MaterialTheme.typography.headlineSmall, fontSize=if(narrow) 17.sp else 20.sp,
                fontWeight=FontWeight.Bold, color=p.text15, maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Row(Modifier.liquid(p,28.dp)) {
            if (!narrow || !petAtStart && !expanded && LocalConfiguration.current.screenWidthDp >= 350) IconButton(onClick=onVoice,modifier=Modifier.testTag("voice_dj")) {
                Icon(Icons.Rounded.GraphicEq,"Voice DJ", tint=p.accent5)
            }
            IconButton(onClick=onTheme,modifier=Modifier.testTag("top_bar_theme_toggle")) {
                Icon(if(p.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    if(p.isDark) "Use light mode" else "Use dark mode", tint=p.text15, modifier=Modifier.size(21.dp))
            }
            IconButton(onClick=onSettings,modifier=Modifier.testTag("top_bar_settings_button")) {
                Icon(Icons.Rounded.Settings,"Settings",tint=p.text15,modifier=Modifier.size(21.dp))
            }
        }
    }
}

/** The backdrop is recorded once below the dock. Blur a cropped portion, never the text. */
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
                 onNavigate:(AppDestination)->Unit, onSearch:()->Unit,
                 onToggle:()->Unit,onNext:()->Unit,onLike:(Track)->Unit) {
    val p=LocalTometoPalette.current
    val track=state.currentTrack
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
                            IconButton(onClick=onNext,modifier=Modifier.testTag("mini_player_next_button")) {
                                Icon(Icons.Rounded.SkipNext,"Next",tint=p.text15,modifier=Modifier.size(25.dp))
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
                        Triple("Search",Icons.Rounded.Search,null),
                        Triple("Library",Icons.Rounded.LibraryMusic,AppDestination.LIBRARY),
                        Triple("My Files",Icons.Rounded.Folder,AppDestination.FILES)).forEach { (name,icon,route) ->
                        val active=route==destination
                        val ink=if(active) p.accent5 else p.textSecondary
                        Column(Modifier.weight(1f).heightIn(min=54.dp).clip(RoundedCornerShape(24.dp))
                            .background(if(active)p.accent5.copy(if(p.isDark).11f else .10f) else Color.Transparent)
                            .semantics { selected=active }.clickable(role=Role.Tab) { if(route==null) onSearch() else onNavigate(route) }
                            .testTag("nav_"+(route?.name?.lowercase()?:"search")+"_button").padding(vertical=5.dp),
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
