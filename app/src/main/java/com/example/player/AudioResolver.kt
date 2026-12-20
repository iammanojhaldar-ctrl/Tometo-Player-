package com.example.player

import androidx.core.net.toUri

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.example.sources.YouTubeAudio
import com.example.sources.YouTubeProvider
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/** Resolves only our own video IDs. External URLs, document URIs and bundled assets pass through. */
@OptIn(UnstableApi::class)
internal class AudioResolver(private val provider: YouTubeProvider?) : ResolvingDataSource.Resolver {
    private val requests = AtomicLong()

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != "tometo-yt") return dataSpec
        val id = YouTubeAudio.idForMedia(dataSpec.uri.toString()) ?: throw IOException("Invalid media ID")
        val audio = provider?.resolve(id) ?: throw IOException("Provider unavailable")
        if (!provider.permitsStream(audio.stream) || audio.track.id != "yt_$id") {
            throw IOException("Unexpected audio source")
        }
        if (!provider.useProgressivePost) {
            val target = java.net.URI(audio.stream)
            if (target.scheme != "https" || target.host == null || target.rawUserInfo != null ||
                target.port !in listOf(-1,443)) throw IOException("Unsafe source URL")
            return dataSpec.buildUpon().setUri((audio.stream).toUri())
                .setHttpMethod(DataSpec.HTTP_METHOD_GET).setHttpBody(null).build()
        }
        // Progressive delivery uses a short POST body and normal byte ranges for seeking.
        // Protocol reference: TeamNewPipe/NewPipe, player/datasource/YoutubeHttpDataSource.java
        val stream = (audio.stream).toUri()
        val uri = if (stream.getQueryParameter("rn") == null)
            stream.buildUpon().appendQueryParameter("rn", requests.getAndIncrement().toString()).build()
        else stream
        return dataSpec.buildUpon()
            .setUri(uri)
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(byteArrayOf(0x78, 0))
            .setHttpRequestHeaders(audio.agent?.let { mapOf("User-Agent" to it) } ?: emptyMap())
            .build()
    }
}
