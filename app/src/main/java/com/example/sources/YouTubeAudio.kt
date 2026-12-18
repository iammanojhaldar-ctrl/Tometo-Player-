package com.example.sources

import com.example.data.AudioSourceType
import com.example.data.Track
import java.io.IOException
import java.net.URI

/** Only stable IDs go into the queue and library. A temporary stream URL stays in memory. */
internal object YouTubeAudio {
    private val videoId = Regex("[A-Za-z0-9_-]{11}")
    private const val prefix = "tometo-yt://video/"

    fun idForLink(input: String): String? = MusicLinks.fromShare(input)
        ?.takeIf { it.service == MusicLinks.Service.YOUTUBE }
        ?.url?.substringAfter("/watch?v=", "")?.takeIf(videoId::matches)

    fun idForMedia(uri: String): String? = if (uri.startsWith(prefix))
        uri.removePrefix(prefix).takeIf(videoId::matches) else null

    fun isAudioUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme == "https" && uri.port in listOf(-1, 443) && uri.rawUserInfo == null &&
            uri.host?.endsWith(".googlevideo.com", ignoreCase = true) == true &&
            uri.path == "/videoplayback" && uri.rawFragment == null
    }.getOrDefault(false)

    fun track(id: String, title: String, artist: String, durationMs: Long): Track {
        require(videoId.matches(id))
        return Track(id = "yt_$id", title = title.take(250).ifBlank { "YouTube audio" },
            artist = artist.take(160).ifBlank { "YouTube" }, album = "YouTube", genre = "YouTube",
            durationMs = durationMs.coerceAtLeast(0L), sourceType = AudioSourceType.ONLINE,
            uriString = prefix + id)
    }
}

internal class AudioResult(val track: Track, val stream: String, val agent: String? = null)

internal const val SOURCE_DOWN = "YouTube এখন চলছে না। পরে আবার চেষ্টা করো অথবা My Files থেকে ফোনের গান শোনো।"

/** Called from an IO worker or Media3 loader, never the UI thread. */
internal interface YouTubeProvider {
    val label: String get() = "YouTube"
    val useProgressivePost: Boolean get() = true
    fun permitsStream(url:String):Boolean = YouTubeAudio.isAudioUrl(url)
    fun search(query: String): List<Track>
    @Throws(IOException::class)
    fun resolve(id: String): AudioResult
    fun invalidate(id: String)
}
