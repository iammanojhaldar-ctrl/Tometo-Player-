package com.example.sources

import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/** Routes a song name or a supported share link. Never launch the raw input. */
object MusicLinks {
    enum class Service { YOUTUBE, SPOTIFY }

    data class Destination(val service: Service, val url: String)

    private val link = Regex("""(?i)(?:https?://|spotify:)[^\s<>"]+""")
    private val spotifyId = Regex("[0-9A-Za-z]{22}")
    private val videoId = Regex("[a-zA-Z0-9_-]{11}")
    private val listId = Regex("[a-zA-Z0-9_-]{10,100}")
    private val spotifyTypes = setOf("track", "album", "playlist", "artist", "episode", "show")
    private fun encode(q: String) = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
    private val ytHosts = setOf("youtube.com", "m.youtube.com", "music.youtube.com", "www.youtube.com")

    fun looksLikeLink(text: String): Boolean =
        text.contains("://") || link.containsMatchIn(text) || text.trim().startsWith("spotify:", true)

    fun fromShare(text: String): Destination? {
        if (text.length > 4096) return null
        val raw = link.find(text)?.value?.trimEnd('.', ',', '!', ')', ']', '।') ?: return null
        val url = runCatching { URI(raw) }.getOrNull() ?: return null
        if (url.scheme.equals("spotify", true)) {
            return spotify(url.rawSchemeSpecificPart.split(':'))
        }
        if (url.userInfo != null || url.port != -1 || !url.scheme.equals("https", true)) return null
        val host = url.host?.lowercase(Locale.ROOT) ?: return null
        val parts = url.rawPath.trim('/').split('/')
        if (host == "open.spotify.com") {
            return spotify(if (parts.first().matches(Regex("intl-[a-zA-Z-]{2,8}"))) parts.drop(1) else parts)
        }
        if (host !in ytHosts && host != "youtu.be") return null
        val query = url.rawQuery.orEmpty().split('&').associate {
            it.substringBefore('=') to it.substringAfter('=', "")
        }
        val id = when {
            host == "youtu.be" -> parts.singleOrNull()
            parts == listOf("watch") -> query["v"]
            parts.size == 2 && parts.first() in setOf("shorts", "live", "embed") -> parts.last()
            else -> null
        }
        return when {
            id != null && videoId.matches(id) -> Destination(Service.YOUTUBE, "https://music.youtube.com/watch?v=$id")
            host in ytHosts && parts == listOf("playlist") && listId.matches(query["list"].orEmpty()) ->
                Destination(Service.YOUTUBE, "https://music.youtube.com/playlist?list=" + query["list"])
            else -> null
        }
    }

    private fun spotify(parts: List<String>): Destination? {
        if (parts.size != 2 || parts.first() !in spotifyTypes || !spotifyId.matches(parts.last())) return null
        return Destination(Service.SPOTIFY, "https://open.spotify.com/" + parts.joinToString("/"))
    }

    fun destination(input: String, service: Service): String? {
        val text = input.trim()
        if (text.isEmpty() || text.length > 4096) return null
        if (looksLikeLink(text)) return fromShare(text)?.takeIf { it.service == service }?.url
        val q = encode(text.take(240))
        return when (service) {
            Service.SPOTIFY -> "https://open.spotify.com/search/$q"
            Service.YOUTUBE -> "https://music.youtube.com/search?q=$q"
        }
    }

    fun newPipeText(input: String): String? {
        val q = input.trim()
        if (q.isBlank() || q.length > 4096) return null
        if (!looksLikeLink(q)) return q.take(240)
        return destination(q, Service.YOUTUBE)?.replace("music.youtube.com/", "www.youtube.com/")
    }
}
