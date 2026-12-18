package com.example.sources

import com.example.data.Track
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException
import java.util.concurrent.TimeUnit

internal val youtubeProvider: YouTubeProvider? = NewPipeAudio

/** HTTPS metadata only. No accounts, persistent cookies, third-party gateways or downloads. */
internal class MetadataClient : Downloader() {
    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private fun allowed(url: HttpUrl) = url.isHttps && url.port == 443 &&
        url.username.isEmpty() && url.password.isEmpty() &&
        (url.host == "youtube.com" || url.host.endsWith(".youtube.com") ||
            url.host == "youtubei.googleapis.com" || url.host == "www.googleapis.com")

    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        if (method !in setOf("GET", "POST", "HEAD")) throw IOException("Unsupported operation")
        val body = if (method == "POST") (request.dataToSend() ?: byteArrayOf()).toRequestBody() else null
        val builder = okhttp3.Request.Builder().url(request.url()).method(method, body)
        request.headers().forEach { (name, values) ->
            if (!name.equals("Authorization", true) && !name.equals("Cookie", true)) {
                values.forEach { builder.addHeader(name, it) }
            }
        }
        val outgoing = builder.build()
        if (!allowed(outgoing.url)) throw IOException("Unexpected metadata host")
        return http.newCall(outgoing).execute().use { reply ->
            if (!reply.isSuccessful) throw IOException("Metadata request failed (${reply.code})")
            val source = reply.body?.source()
            if (source?.request(12L * 1024 * 1024 + 1) == true) throw IOException("Metadata too large")
            Response(reply.code, reply.message, reply.headers.toMultimap(), reply.body?.string(),
                reply.request.url.toString())
        }
    }
}

internal fun pickAudio(streams: List<AudioStream>): String? = streams.asSequence()
    .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
        it.format in setOf(MediaFormat.M4A, MediaFormat.WEBMA_OPUS, MediaFormat.WEBMA) &&
        YouTubeAudio.isAudioUrl(it.content) }
    .maxWithOrNull(compareBy<AudioStream>(
        { when (it.audioTrackType) { AudioTrackType.ORIGINAL -> 2; null -> 1; else -> 0 } },
        { it.format == MediaFormat.M4A }, { it.averageBitrate }
    ))?.content

/** NewPipeExtractor is a debug-only dependency. Keep its process-wide state serialized. */
internal object NewPipeAudio : YouTubeProvider {
    private val service by lazy {
        NewPipe.init(MetadataClient(), Localization("en", "IN"), ContentCountry("IN"))
        ServiceList.YouTube
    }

    private class Entry(val audio: AudioResult, val time: Long)
    private val recent = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    override fun invalidate(id: String) { recent.remove(id) }

    @Synchronized
    override fun search(query: String): List<Track> {
        val term = query.trim().take(180)
        if (term.isBlank() || MusicLinks.looksLikeLink(query)) return emptyList()
        val search = service.getSearchExtractor(term, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "")
        search.fetchPage()
        return search.initialPage.items.filterIsInstance<StreamInfoItem>().mapNotNull { item ->
            if (item.streamType != StreamType.VIDEO_STREAM || item.duration <= 0L) return@mapNotNull null
            val id = YouTubeAudio.idForLink(item.url) ?: return@mapNotNull null
            YouTubeAudio.track(id, item.name, item.uploaderName.orEmpty(), item.duration * 1000)
        }.distinctBy { it.id }.take(10)
    }

    @Synchronized
    override fun resolve(id: String): AudioResult {
        if (!Regex("[A-Za-z0-9_-]{11}").matches(id)) throw IOException("Invalid video ID")
        recent[id]?.let {
            if (System.nanoTime() - it.time < TimeUnit.MINUTES.toNanos(10)) return it.audio
        }
        try {
            val video = service.getStreamExtractor("https://www.youtube.com/watch?v=$id")
            video.fetchPage()
            if (video.streamType != StreamType.VIDEO_STREAM) throw IOException("Unsupported live audio")
            val url = pickAudio(video.audioStreams) ?: throw IOException("No usable audio stream")
            val track = YouTubeAudio.track(id, video.name, video.uploaderName.orEmpty(), video.length * 1000)
            val agent = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url))
                YoutubeParsingHelper.getVisionOsUserAgent(null) else null
            val result = AudioResult(track, url, agent)
            if (recent.size >= 8) recent.clear()
            recent[id] = Entry(result, System.nanoTime())
            return result
        } catch (e: Exception) {
            // Avoid leaking time-limited URLs or unexpected page data in Media3 logs.
            throw IOException("YouTube audio unavailable (${e.javaClass.simpleName})")
        }
    }
}
