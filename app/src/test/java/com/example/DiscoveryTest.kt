package com.example

import com.example.data.AudioSourceType.*
import com.example.sources.OpenCatalog
import com.example.ui.screens.*
import com.example.ui.components.safePosition
import org.junit.Test
import org.junit.Assert.*

class DiscoveryTest {
    private val web = OpenCatalog.tracks
    private val device = web[0].copy(id = "phone", sourceType = DEVICE_MEDIA_STORE)
    private val sample = device.copy(id = "demo", sourceType = BUNDLED)
    private val voice = device.copy(id = "private", sourceType = IMPORTED_DOCUMENT)
    private val tracks = web + listOf(sample,voice,device)

    @Test fun discoveryUsesRequestedLanguageAndSwitchesOffline() {
        assertEquals(web,homePool(tracks,true,"All"))
        for(lang in languages.keys.drop(1)) {
            val chosen=homePool(tracks,true,lang)
            assertTrue(chosen.isNotEmpty() && chosen.all { it.genre==lang })
        }
        assertEquals(listOf(device),homePool(tracks,false,"Bengali"))
        assertEquals(listOf(sample),homePool(web+listOf(sample,voice),false,"All"))
    }

    @Test fun mixOrderIsStableWithoutHistoryChanges() {
        assertEquals(dailyQueue(web,42,emptyList()),dailyQueue(web,42,emptyList()))
        assertNotEquals(dailyQueue(web,42,emptyList()),dailyQueue(web,43,emptyList()))
        assertEquals(web.toSet(),dailyQueue(web,42,listOf(web.first())).toSet())
    }

    @Test fun aiKeysAreSessionOnlyAndUrlsAreValidated() {
        val hub=com.example.ui.components.MusicAI()
        assertEquals("https://host.example/v1/chat/completions",hub.endpoint("https://host.example/v1/").toString())
        for (uri in listOf("http://plain.example", "https://me@host.example", "https://host.example?key=foo")) {
            assertTrue(runCatching { hub.endpoint(uri) }.isFailure)
        }
        hub.profiles["Custom"]=com.example.ui.components.MusicAI.Provider("Test","https://example.com","test","dummy")
        hub.active="Custom"
        hub.forget("Custom")
        assertTrue(hub.active.isEmpty() && hub.profiles.isEmpty())
    }

    @Test fun danceCyclesAtOneMinute() {
        for (time in listOf(0f,1.25f,20f,59.75f)) {
            assertEquals(time,com.example.ui.components.wrapSeconds(time + 60f),.001f)
            assertEquals(time,com.example.ui.components.wrapSeconds(time + 120f),.001f)
        }
    }

    @Test fun petRemainsReachableWhenDraggedPastAnEdge() {
        val location=safePosition(3f,-2f)
        assertEquals(1f, location.x, 0f)
        assertEquals(0f, location.y, 0f)
    }
}
