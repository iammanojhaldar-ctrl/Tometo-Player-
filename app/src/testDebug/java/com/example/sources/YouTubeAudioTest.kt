package com.example.sources

import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import java.io.IOException

class YouTubeAudioTest {
    private val id = "abcD1234_-5"
    private val cdn = "https://rr2.googlevideo.com/videoplayback"

    @Test fun acceptsOnlySingleVideos() {
        assertEquals(id, YouTubeAudio.idForLink("https://youtu.be/$id?si=private"))
        assertEquals(id, YouTubeAudio.idForLink("https://music.youtube.com/watch?v=$id&list=abc"))
        assertNull(YouTubeAudio.idForLink("https://www.youtube.com/playlist?list=PLabcde123456"))
        assertNull(YouTubeAudio.idForLink("https://open.spotify.com/track/0Ab1Cd2Ef3Gh4Ij5Kl6Mn7"))
        assertNull(YouTubeAudio.idForLink("https://www.youtube.com.attacker.test/watch?v=$id"))
    }

    @Test fun onlyStableIdsEnterTheQueue() {
        val track = YouTubeAudio.track(id, "বাংলা গান", "Singer", 63_000)
        assertEquals("yt_$id", track.id)
        assertEquals(id, YouTubeAudio.idForMedia(track.uriString))
        assertTrue(localQueue(listOf(track)).isEmpty())
        assertNull(YouTubeAudio.idForMedia(track.uriString + "?foo=bar"))
        assertNull(YouTubeAudio.idForMedia(cdn))
        assertFalse(track.uriString.contains("https"))
    }

    @Test fun rejectsUntrustedMediaUrls() {
        assertTrue(YouTubeAudio.isAudioUrl("$cdn?itag=140"))
        listOf("http://rr2.googlevideo.com/videoplayback",
            "https://rr2.googlevideo.com.attacker.test/videoplayback",
            "https://me@rr2.googlevideo.com/videoplayback",
            "https://rr2.googlevideo.com:4444/videoplayback",
            "https://attacker.test/", "file:///song", "$cdn/other").forEach {
                assertFalse(it, YouTubeAudio.isAudioUrl(it))
            }
    }

    @Test fun prefersOriginalProgressiveAudioAndSupportsWebmFallback() {
        fun audio(format: MediaFormat, kind: AudioTrackType, url: String, dash: Boolean = false) =
            AudioStream.Builder().setId("audio").setContent(url, true).setMediaFormat(format)
                .setDeliveryMethod(if (dash) DeliveryMethod.DASH else DeliveryMethod.PROGRESSIVE_HTTP)
                .setAudioTrackType(kind).setAverageBitrate(128).build()
        val m4a = audio(MediaFormat.M4A, AudioTrackType.ORIGINAL, "$cdn?itag=140")
        val opus = audio(MediaFormat.WEBMA_OPUS, AudioTrackType.ORIGINAL, "$cdn?itag=251")
        val dub = audio(MediaFormat.M4A, AudioTrackType.DUBBED, "$cdn?dubbed")
        val dash = audio(MediaFormat.M4A, AudioTrackType.ORIGINAL, "$cdn?dash", true)
        assertEquals(m4a.content, pickAudio(listOf(dub, opus, m4a)))
        assertEquals(opus.content, pickAudio(listOf(dub, opus)))
        assertNull(pickAudio(listOf(dash)))
        assertNull(pickAudio(emptyList()))
    }

    @Test fun disallowsMetadataRequestsToOtherHosts() {
        assertThrows(IOException::class.java) {
            MetadataClient().execute(Request("GET", "https://invalid.example/", null, null, null, false))
        }
    }
}
