package com.example

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.screens.Discover
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppDestination
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="w412dp-h892dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ListeningSurfaceTest {
    @get:Rule val screen=createComposeRule()

    private lateinit var root: android.view.View

    @Test fun themesAndPlayerWithoutLanguageSelector() {
        var isDark by mutableStateOf(true)
        var chosen: Track?=null
        val state=PlaybackUiState(currentTrack=testSongs.first().copy(isFavorite=true),
            durationMs=245310,positionMs=62000)
        screen.setContent {
            root=androidx.compose.ui.platform.LocalView.current
            val layer=rememberGraphicsLayer()
            TometoMusicTheme(palette=if(isDark) TometoPalettes.NightCyanDark else TometoPalettes.MintForestLight) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().drawWithContent {
                    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        drawContent()
                        return@drawWithContent
                    }
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }) {
                        TometoOceanBackdrop()
                        Discover(testSongs,testSongs.drop(1),testSongs.drop(4),state,true,{},
                            rememberLazyListState(),150.dp,{t,_->chosen=t},{},Modifier.padding(top=66.dp))
                    }
                    AppHeader(AppDestination.HOME,{}, {}, {},{},false,state.currentTrack,{})
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        FloatingDock(AppDestination.HOME,layer,state,{},{},{},{})
                    }
                    PetLayer(state,true,false,66.dp,150.dp,0)
                }
            }
        }
        screen.onNodeWithTag("tomato_mascot_button").assertIsDisplayed()
        screen.onNodeWithTag("top_bar_tometo").assertIsDisplayed()
        capture("dark")
        screen.onNodeWithTag("top_bar_theme_toggle").assertDoesNotExist()
        screen.runOnIdle {isDark=false}
        capture("light")
        val friend=screen.onNodeWithTag("tomato_mascot_button")
        val oldX = friend.fetchSemanticsNode().boundsInRoot.left
        friend.performTouchInput { swipeLeft() }
        assertTrue(friend.fetchSemanticsNode().boundsInRoot.left < oldX - 20)
        screen.onNodeWithTag("language_Hindi").assertDoesNotExist()
        screen.onNodeWithTag("play_daily_mix").performClick()
        screen.runOnIdle { assertFalse(isDark); assertTrue(testSongs.any { it == chosen }) }
    }

    @Test fun dockShowsMiniPlayerOnAllTabsButNotDuringTypingOrFullPlayer() {
        var tab by mutableStateOf(AppDestination.HOME)
        var typing by mutableStateOf(false)
        var opened=false
        var toggled=false
        val state=PlaybackUiState(currentTrack=testSongs.first(), durationMs=120000)
        screen.setContent {
            TometoMusicTheme(palette=TometoPalettes.NightCyanDark) {
                FloatingDock(tab,rememberGraphicsLayer(),state,{ opened=it==AppDestination.PLAYER },
                    {toggled=true},{},{},hideMiniPlayer=typing)
            }
        }
        for(destination in listOf(AppDestination.HOME,AppDestination.SEARCH,AppDestination.LIBRARY,AppDestination.TOMETO)) {
            screen.runOnIdle { tab=destination }
            screen.onNodeWithTag("mini_player_bar").assertIsDisplayed()
            screen.onNodeWithTag("mini_player_play_pause_button").performClick()
            screen.runOnIdle { assertTrue(toggled);toggled=false }
        }
        screen.onNodeWithTag("mini_player_bar").performClick()
        screen.runOnIdle {assertTrue(opened); typing=true}
        screen.onNodeWithTag("mini_player_bar").assertDoesNotExist()
        screen.runOnIdle {typing=false;tab=AppDestination.PLAYER}
        screen.onNodeWithTag("mini_player_bar").assertDoesNotExist()
    }

    private fun capture(theme:String) {
        if(System.getenv("TOMETO_CAPTURE")!="1") return
        val image=screen.runOnIdle {
            val target=android.graphics.Bitmap.createBitmap(root.width,root.height,android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(target))
            target
        }
        val folder=java.io.File("build/reports/tometo").apply { mkdirs() }
        java.io.File(folder,"$theme.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
        }
    }
}
