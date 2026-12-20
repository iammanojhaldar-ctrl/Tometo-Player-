package com.example

import com.example.data.*
import com.example.ui.screens.dailyQueue
import com.example.ui.screens.shelves
import org.junit.Assert.*
import org.junit.Test

class PhaseThreeTest {
    private val phone = testSongs.first().copy(id="ms_1", artist="Anup", title="First",
        genre="Local",sourceType=AudioSourceType.DEVICE_MEDIA_STORE,uriString="content://media/1")

    @Test fun oldBackupMatchesCleanedSong() {
        val old = phone.copy(title="Anup_-_First",artist="Unknown Artist")
        val cleaned = phone.copy(originalTags=old.title to old.artist)
        assertEquals(ListeningBackup.key(old),ListeningBackup.key(cleaned))
    }

    @Test fun privateAudioDoesNotEnterScan() {
        for (name in listOf("-919876543210 2022-12-30 01-28-04.m4a",
            "Caller +91 9876543210 2026_12_20 09_02_01.mp3","20260823_180332.m4a",
            "PTT-20261218-WA0001.opus","Call Recording 42.mp3")) {
            assertFalse(name, DeviceSongPolicy.include("Music/",name,"Unknown","<unknown>",90000))
        }
        assertFalse(DeviceSongPolicy.include("Download/Call Audio/","a.mp3","A","Someone",90000))
        assertTrue(DeviceSongPolicy.include("Music/","20260823_180332.mp3","Named song","Singer",90000))
        assertTrue(DeviceSongPolicy.include("Music/","Call Me Maybe.mp3","Call Me Maybe","Singer",90000))
    }

    @Test fun cleanupPreservesTagsAndUsesFilenameOnlyWhenNeeded() {
        assertEquals("Song Name" to "Singer",songLabels("","<unknown>","01 - Singer - Song_Name.mp3"))
        assertEquals("Song Name" to "Singer",songLabels("","<unknown>","Singer - Song_Name.mp3"))
        assertEquals("জীবন - এক গান" to "শিল্পী",songLabels("জীবন - এক গান","শিল্পী","xyz.mp3"))
        assertEquals("Untitled track" to "Unknown Artist",songLabels("ReelAudio-85206","","ReelAudio-85206.mp3"))
        assertEquals("My Song" to "Singer",songLabels("My Song","Singer","20260823_180332.mp3"))
    }

    @Test fun importedRecordingsStayManual() {
        val rec=phone.copy(sourceType=AudioSourceType.IMPORTED_DOCUMENT,id="saf_test",
            uriString="content://documents/document/primary%3ARecordings%2Ftest.m4a")
        assertFalse(rec.isAutomaticMusic())
        val rails=shelves(listOf(rec,phone),listOf(rec),listOf(rec),false,null,12)
        assertEquals(listOf(phone),rails.library)
        assertNull(rails.previous)
    }

    @Test fun mixSpreadsArtistsAndDefersCurrent() {
        val candidates = (1..5).map { phone.copy(id="ms_$it",artist=if(it<4) "Anup" else "Other") }
        val mix = dailyQueue(candidates+candidates,20,listOf(phone),"ms_2")
        assertEquals("ms_2",mix.last().id)
        assertEquals(5,mix.size)
        assertNotEquals(mix[0].artist,mix[1].artist)
    }

    @Test fun railsRespectPlaybackConnectivityAndHistory() {
        val catalog=testSongs + phone
        val rails=shelves(catalog,testSongs,testSongs,true,testSongs.first().id,42)
        assertEquals(testSongs[1],rails.previous)
        val ids=(rails.trending+rails.personal+listOfNotNull(rails.previous)).map { it.id }
        assertEquals(ids.size,ids.distinct().size)
        assertFalse(testSongs.first().id in ids)
        assertEquals(listOf(phone),shelves(catalog,testSongs,testSongs,false,null,42).library)
        assertTrue(shelves(catalog,emptyList(),emptyList(),true,null,42).personal.isEmpty())
    }
}
