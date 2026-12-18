package com.example.sources

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import com.example.data.Track
import com.example.player.AudioResolver
import com.example.ui.components.YouTubePanel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioPlaybackTest {
    @get:Rule val screen = createComposeRule()
    private val video = "abcD1234_-5"
    private val track = YouTubeAudio.track(video, "বাংলা গান", "Artist", 56000)
    private val searched = AtomicReference<String>()
    private val source = object : YouTubeProvider {
        override fun search(query: String) = listOf(track).also { searched.set(query) }
        override fun resolve(id: String): AudioResult {
            if (id != video) throw IOException()
            return AudioResult(track, "https://rr1.googlevideo.com/videoplayback?itag=140")
        }
        override fun invalidate(id: String) {}
    }

    @Test fun playbackRetainsRangeAndDoesNotChangeOtherSources() {
        val resolver = AudioResolver(source)
        val seek = DataSpec.Builder().setUri(track.uriString).setPosition(500).setLength(2048).build()
        val spec = resolver.resolveDataSpec(seek)
        assertEquals("rr1.googlevideo.com", spec.uri.host)
        assertEquals(500L, spec.position)
        assertEquals(2048L, spec.length)
        assertEquals(DataSpec.HTTP_METHOD_POST, spec.httpMethod)
        assertEquals("140", spec.uri.getQueryParameter("itag"))
        assertEquals("0", spec.uri.getQueryParameter("rn"))
        assertEquals("1", resolver.resolveDataSpec(seek).uri.getQueryParameter("rn"))
        listOf("content://media/song/1", "https://example.org/audio.mp3").forEach {
            val other = DataSpec(Uri.parse(it))
            assertSame(other, resolver.resolveDataSpec(other))
        }
        assertThrows(IOException::class.java) { AudioResolver(null).resolveDataSpec(seek) }
    }

    @Test fun typingTriggersUnmodifiedYouTubeSearchWithoutPlaying() {
        val chosen=AtomicReference<Track>()
        screen.setContent {
            YouTubePanel("mon mane na",null,source,tracks=emptyList(),favorite={},queue={},playlist={},onPlay=chosen::set)
        }
        screen.mainClock.advanceTimeBy(1000)
        screen.waitUntil(5000) { searched.get()!=null }
        assertEquals("mon mane na",searched.get())
        assertNull(chosen.get())
    }

    @Test fun tappingAResultStartsOnlyTheChosenTrack() {
        val chosen = AtomicReference<Track>()
        screen.setContent { YouTubePanel("বাংলা গান", null, source, tracks=emptyList(), favorite={}, queue={}, playlist={}, onPlay=chosen::set) }
        assertNull(chosen.get())
        screen.onNodeWithTag("yt_search").performClick()
        screen.waitUntil(5000) {
            screen.onAllNodes(androidx.compose.ui.test.hasTestTag("yt_result_$video"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(chosen.get())
        assertEquals("বাংলা গান",searched.get())
        screen.onNodeWithTag("yt_result_$video").performClick()
        screen.waitUntil(5000) { chosen.get() != null }
        assertEquals(track, chosen.get())
    }

    @Test fun aFailedLookupLeavesPlaybackAlone() {
        val chosen = AtomicReference<Track>()
        screen.setContent { YouTubePanel("link", "unavailable", source, tracks=emptyList(), favorite={}, queue={}, playlist={}, onPlay=chosen::set) }
        screen.onNodeWithTag("yt_play").performClick()
        screen.waitUntil(5000) {
            screen.onAllNodes(androidx.compose.ui.test.hasText("চালানো যাচ্ছে না", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        screen.onNodeWithTag("yt_status").assertTextContains("চালানো যাচ্ছে না", substring = true)
        assertNull(chosen.get())
    }
}
