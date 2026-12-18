package com.example

import com.example.data.AudioSourceType
import com.example.data.DeviceSongPolicy
import com.example.sources.*
import com.example.sources.MusicLinks.Service
import org.junit.Assert.*
import org.junit.Test

class ListeningTest {
    private val video = "abcD1234_-5"
    private val id = "0Ab1Cd2Ef3Gh4Ij5Kl6Mn7"

    @Test fun videoLinksAreRebuiltWithoutShareTracking() {
        listOf(
            "Listen https://youtu.be/$video?si=secret",
            "https://www.youtube.com/watch?list=PLabc&v=$video&t=3",
            "https://music.youtube.com/watch?v=$video",
            "https://m.youtube.com/shorts/$video",
            "https://www.youtube.com/live/$video"
        ).forEach {
            assertEquals("https://music.youtube.com/watch?v=$video", MusicLinks.destination(it, Service.YOUTUBE))
            assertEquals("https://www.youtube.com/watch?v=$video", MusicLinks.newPipeText(it))
            assertNull(MusicLinks.destination(it, Service.SPOTIFY))
        }
    }
    @Test fun playlistRemainsAPlaylist() {
        val v = "https://music.youtube.com/playlist?list=PLabcde123456789"
        assertEquals(v, MusicLinks.destination("$v&si=abc", Service.YOUTUBE))
    }
    @Test fun spotifyTrackLinksAndUrisWork() {
        val target = "https://open.spotify.com/track/$id"
        listOf(target, "spotify:track:$id", "https://open.spotify.com/intl-in/track/$id?si=42").forEach {
            assertEquals(target, MusicLinks.destination(it, Service.SPOTIFY))
            assertNull(MusicLinks.newPipeText(it))
        }
    }
    @Test fun malformedAndLookalikeLinksNeverLaunch() {
        listOf("https://youtu.be.evil.test/$video", "https://a@youtube.com/watch?v=$video",
            "file:///secret.mp3", "http://youtube.com/watch?v=$video", "https://youtube.com/watch?v=123",
            "https://open.spotify.com/track/no", "https://open.spotify.com:9000/track/$id",
            "intent://bad", " ", "https://evil.invalid/track/$id", "spotify:foo:$id").forEach {
            assertNull(MusicLinks.destination(it, Service.YOUTUBE))
            assertNull(MusicLinks.destination(it, Service.SPOTIFY))
            assertNull(MusicLinks.newPipeText(it))
        }
    }
    @Test fun searchUsesEncodedText() {
        val s = "বাংলা গান & 90s #1"
        val route = MusicLinks.destination(s, Service.SPOTIFY)!!
        assertTrue(route.startsWith("https://open.spotify.com/search/"))
        assertTrue(route.endsWith("%20%26%2090s%20%231"))
        assertEquals(s, MusicLinks.newPipeText(s))
    }
    @Test fun smartScanExcludesPrivateRecordings() {
        listOf("Recordings/Call/", "Music/Call Recordings/", "MIUI/sound_recorder/call_rec/",
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/202637/",
            "Music/Voice Recorder/", "Notifications/").forEach {
            assertFalse(DeviceSongPolicy.include(it, "file.m4a", "file", "Artist", 120000))
        }
        for (name in listOf("PTT-20261211-WA0001.opus", "Call recording Bob.m4a", "REC_2026.mp3")) {
            assertFalse(DeviceSongPolicy.include("Downloads/", name, "file", "", 80000))
        }
    }
    @Test fun shortMusicCanBeIncluded() {
        assertTrue(DeviceSongPolicy.include("Music/", "intro.m4a", "Intro", "", 11000))
        assertTrue(DeviceSongPolicy.include("Downloads/", "song.flac", "Song", "A", 9000))
        assertFalse(DeviceSongPolicy.include("Downloads/", "unknown.wav", "Unknown", "", 5000))
        assertTrue(DeviceSongPolicy.include("Music/", "Call Me Maybe.mp3", "Call Me Maybe", "Carly", 187000))
    }
    @Test fun localAndOnlineAreSeparateAndSearchDoesNotGuess() {
        val sample = OpenCatalog.tracks.first()
        val local = sample.copy(id = "local", sourceType = AudioSourceType.DEVICE_MEDIA_STORE)
        assertEquals(listOf(local), localQueue(OpenCatalog.tracks + local))
        assertNull(voiceMatch(OpenCatalog.tracks, "Unmatched 98426"))
        assertNull(voiceMatch(OpenCatalog.tracks, ""))
        assertEquals("web_piano", voiceMatch(OpenCatalog.tracks,"phule piano")?.id)
        assertEquals("web_ggbn", voiceMatch(OpenCatalog.tracks,"ধনধান্য")?.id)
    }
    @Test fun openingAStreamRequiresACreditedCatalogEntry() {
        assertEquals(7, OpenCatalog.tracks.map { it.genre }.distinct().size)
        assertEquals(8, OpenCatalog.byId.size)
        OpenCatalog.recordings.forEach {
            assertTrue(it.audio.startsWith("https://"))
            assertTrue(it.source.startsWith("https://"))
            assertTrue(it.licenseUrl.startsWith("https://creativecommons.org/"))
            assertTrue(it.durationMs > 30000L)
            assertTrue(it.by.isNotBlank())
        }
    }
    @Test fun angularSimilarityHandlesColdStartAndRounding() {
        assertEquals(2.0, angularDistanceSquared(0.0, 0.0, 1.0), 0.0001)
        assertEquals(0.0, angularDistanceSquared(10.0, 4.0, 25.0), 0.0001)
        assertEquals(2.0, angularDistanceSquared(0.0, 2.0, 3.0), 0.0001)
        assertEquals(4.0, angularDistanceSquared(-1.00001, 1.0, 1.0), 0.0001)
    }

    @Test fun familiarArtistsRiseWhileCurrentSongGoesLast() {
        val now = OpenCatalog.tracks.first().copy(artist="Alice")
        val similar = OpenCatalog.tracks[1].copy(artist="Alice")
        val other = OpenCatalog.tracks[2]
        val got = listeningOrder(listOf(other,now,similar), listOf(now), now.id)
        assertEquals(listOf(similar,other,now), got)
    }
}
