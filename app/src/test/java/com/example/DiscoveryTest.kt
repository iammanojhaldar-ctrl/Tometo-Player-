package com.example

import com.example.data.AudioSourceType.*
import com.example.ui.screens.*
import com.example.ui.components.safePosition
import org.junit.Test
import org.junit.Assert.*

class DiscoveryTest {
    private val web = testSongs
    private val device = web[0].copy(id = "phone", sourceType = DEVICE_MEDIA_STORE)
    private val sample = device.copy(id = "demo", sourceType = BUNDLED)
    private val imported = device.copy(id = "imported", sourceType = IMPORTED_DOCUMENT)
    private val recording = imported.copy(id = "recording", title = "Call Recording 123",
        uriString = "content://documents/document/primary%3ARecordings%2Fcall.mp3")
    private val tracks = web + listOf(sample, imported, recording, device)

    @Test fun discoveryUsesSavedYouTubeAndSwitchesOffline() {
        assertEquals(web, homePool(tracks, true))
        assertEquals(listOf(imported, device), homePool(tracks, false))
        assertTrue(homePool(web + listOf(sample), false).isEmpty())
    }

    @Test fun mixOrderIsStableWithoutHistoryChanges() {
        assertEquals(dailyQueue(web, 42, emptyList()), dailyQueue(web, 42, emptyList()))
        assertNotEquals(dailyQueue(web, 42, emptyList()), dailyQueue(web, 43, emptyList()))
        assertEquals(web.toSet(), dailyQueue(web, 42, listOf(web.first())).toSet())
    }

    @Test fun danceCyclesAtOneMinute() {
        for (time in listOf(0f, 1.25f, 20f, 59.75f)) {
            assertEquals(time, com.example.ui.components.wrapSeconds(time + 60f), .001f)
            assertEquals(time, com.example.ui.components.wrapSeconds(time + 120f), .001f)
        }
    }

    @Test fun petRemainsReachableWhenDraggedPastAnEdge() {
        val location = safePosition(3f, -2f)
        assertEquals(1f, location.x, 0f)
        assertEquals(0f, location.y, 0f)
    }
}
