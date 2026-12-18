package com.example

import com.example.ai.*
import com.example.sources.*
import com.example.data.*
import org.junit.Test
import org.junit.Assert.*
import java.io.IOException

class PlayerAssistantTest {
    @Test fun controlsRejectMissingPlayersAndUnknownActions() {
        val ready=PlaybackUiState(isControllerReady=true)
        assertNotNull(controlError("resume",ready))
        assertNotNull(controlError("next",PlaybackUiState()))
        val loaded=ready.copy(currentTrack=testSongs.first())
        assertNotNull(controlError("unknown",loaded))
        assertNull(controlError("pause",loaded))
    }

    @Test fun commandsAndLanguageMatching() {
        assertEquals("Test 0",directPlay("Play Test 0"))
        assertEquals("বাংলা গান",directPlay("বাংলা গান চালাও"))
        assertNull(directPlay("Why is my song not playing?"))
        assertNull(catalogMatch(testSongs,"একটা বাংলা গান",true))
        assertEquals(testSongs.first().id,catalogMatch(testSongs,"Test 0",true)?.id)
        assertNull(catalogMatch(testSongs,"Test 0",false))
        val local=testSongs.first().copy(sourceType=AudioSourceType.DEVICE_MEDIA_STORE)
        assertEquals(local,catalogMatch(listOf(local),local.title,false))
        assertNull(catalogMatch(listOf(local.copy(sourceType=AudioSourceType.IMPORTED_DOCUMENT)),local.title,true))
    }

    @Test fun onlineResolvesBeforePlayingAndRetriesAnotherMatch() {
        val first=YouTubeAudio.track("aaaaaaaaaaa","Rain","Singer",50000)
        val second=YouTubeAudio.track("bbbbbbbbbbb","Rain audio","Singer",50000)
        val provider=object:YouTubeProvider {
            override fun search(query:String)=listOf(first,second)
            override fun resolve(id:String):AudioResult {
                if(id=="aaaaaaaaaaa") throw IOException()
                return AudioResult(second,"https://rr1.googlevideo.com/videoplayback?itag=140")
            }
            override fun invalidate(id:String){}
        }
        assertEquals(second,resolveSong(provider,"Rain Singer"))
        assertEquals("resolve",assertThrows(SourceIssue::class.java){resolveSong(provider,"Unrelated")}.stage)
        assertEquals("disabled",assertThrows(SourceIssue::class.java){resolveSong(null,"Rain")}.stage)
    }
}
