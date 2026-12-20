package com.example

import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.screens.*
import com.example.ui.theme.TometoMusicTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], qualifiers="w320dp-h640dp-mdpi")
class LayoutTest {
    @Test fun meterReadsOnlyRemainingSamplesWithoutConsumingAudio() {
        val frame = java.nio.ByteBuffer.wrap(byteArrayOf(0,0,0,64,0,-64,0))
        frame.position(2)
        assertEquals(.5f,com.example.player.pcmLevel(frame),.001f)
        assertEquals(2,frame.position())
        assertEquals(0f,com.example.player.pcmLevel(java.nio.ByteBuffer.allocate(0)),.001f)
    }
    @get:Rule val screen=createComposeRule()
    private val song=testSongs.first().copy(durationMs=100000)
    private val state=PlaybackUiState(currentTrack=song,queue=listOf(song),durationMs=100000)

    @Test fun disabledNextWhenNoSuccessor() {
        screen.setContent {
            TometoMusicTheme {
                NowPlayingScreen(state,PaddingValues(0.dp),{},{},{},{},{},{},{},{},{})
            }
        }
        screen.onNodeWithTag("stage_next_button").performScrollTo().assertIsNotEnabled()
    }

    @Test fun seekAndTransport() {
        var position=0L
        val actions=mutableListOf<String>()
        screen.setContent {
            TometoMusicTheme {
                NowPlayingScreen(state.copy(canSkipNext=true),PaddingValues(0.dp),{actions.add("play")},{actions.add("prev")},
                    {actions.add("next")},{position=it},{actions.add("shuffle")},{actions.add("repeat")},
                    {actions.add("like")},{actions.add("timer")},{actions.add("queue")})
            }
        }
        screen.onNodeWithTag("hero_cover_zoom_button").assertDoesNotExist()
        val wave=screen.onNodeWithTag("waveform_visualizer").performScrollTo()
        wave.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(.25f) }
        screen.runOnIdle { assertEquals(25000L,position) }
        wave.performTouchInput { click(center) }
        screen.runOnIdle {assertTrue("tap $position",position in 49000L..51000L)}
        wave.performTouchInput { down(centerLeft); moveTo(centerRight, 250); cancel() }
        screen.runOnIdle { assertTrue("cancel $position", position in 49000L..51000L) }
        wave.performTouchInput { swipe(centerLeft,centerRight,400) }
        screen.runOnIdle {assertTrue("drag $position",position>90000)}
        listOf("shuffle","previous","play_pause","next","repeat").forEach {
            screen.onNodeWithTag("stage_"+it+"_button").performScrollTo().performClick()
        }
        screen.runOnIdle {assertEquals(listOf("shuffle","prev","play","next","repeat"),actions)}
    }

    @Test fun noPreloadedShelvesOrDuplicateCurrentSong() {
        var chosen:Track?=null
        screen.setContent {
            TometoMusicTheme {
                Discover(testSongs,listOf(song),listOf(song),state,true,{},
                    rememberLazyListState(),0.dp,{t,_->chosen=t},{},Modifier)
            }
        }
        screen.onNodeWithText("Pick up where you left off").assertDoesNotExist()
        screen.onNodeWithText("Made for you").assertDoesNotExist()
        screen.onNodeWithText("Trending in your library").assertDoesNotExist()
        screen.onNodeWithTag("surprise").performClick()
        screen.runOnIdle {assertNotNull(chosen);assertNotEquals(song.id,chosen?.id)}
    }
}
