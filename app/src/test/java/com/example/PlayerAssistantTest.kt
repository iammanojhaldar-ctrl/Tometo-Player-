package com.example

import com.example.ai.*
import com.example.sources.*
import com.example.data.*
import org.junit.Test
import org.junit.Assert.*
import java.io.IOException

class PlayerAssistantTest {
    @Test fun commandsAndLanguageMatching() {
        assertEquals("Poojya Janani",directPlay("Play Poojya Janani"))
        assertEquals("বাংলা গান",directPlay("বাংলা গান চালাও"))
        assertNull(directPlay("Why is my song not playing?"))
        assertEquals("Bengali",catalogMatch(OpenCatalog.tracks,"একটা বাংলা গান",true)?.genre)
        assertEquals("web_ggma",catalogMatch(OpenCatalog.tracks,"Poojya Janani GeetGanga",true)?.id)
        assertNull(catalogMatch(OpenCatalog.tracks,"Poojya Janani",false))
        val local=OpenCatalog.tracks.first().copy(sourceType=AudioSourceType.DEVICE_MEDIA_STORE)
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
