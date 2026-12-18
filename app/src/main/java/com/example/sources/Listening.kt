package com.example.sources

import com.example.data.AudioSourceType
import com.example.data.Track
import java.text.Normalizer
import java.util.Locale

private fun String.normalized() = Normalizer.normalize(trim(), Normalizer.Form.NFC).lowercase(Locale.ROOT)

fun Track.matchesMusic(query: String): Boolean {
    if (query.isBlank()) return true
    val haystack = listOf(title, artist, album, genre, OpenCatalog.byId[id]?.aliases.orEmpty())
        .joinToString(" ").normalized()
    return query.normalized().split(Regex("\\s+")).all { haystack.contains(it) }
}

private fun Track.signals() = buildMap {
    if (artist.isNotBlank() && artist != "Unknown Artist") put("artist/" + artist.normalized(), 1.5)
    if (genre !in listOf("Local", "Imported", "Audio", "")) put("style/" + genre.normalized(), 1.0)
    if (album.isNotBlank() && album !in listOf("Device Library", "<unknown>") &&
        sourceType == AudioSourceType.DEVICE_MEDIA_STORE) put("album/" + album.normalized(), 0.75)
}

/** Match each track to a profile of recent listening and likes. No account or uploaded history. */
fun listeningOrder(tracks: List<Track>, recent: List<Track>, current: String?): List<Track> {
    val profile = mutableMapOf<String, Double>()
    val history = recent.take(12).map { it.id }.toSet()
    fun count(t: Track, points: Double) {
        t.signals().forEach { (key, weight) ->
            profile[key] = (profile[key] ?: 0.0) + points * weight
        }
    }
    recent.take(12).forEachIndexed { i, t -> count(t, if (i < 4) 3.0 else 1.0) }
    tracks.filter { it.isFavorite }.forEach { count(it, 4.0) }
    val norm = profile.values.sumOf { it * it }
    val score = tracks.associate { t ->
        val features = t.signals()
        val dot = features.entries.sumOf { (k, x) -> (profile[k] ?: 0.0) * x }
        val d = angularDistanceSquared(dot, norm, features.values.sumOf { it * it })
        val preference = (if (t.isFavorite) 0.35 else 0.0) - (if (t.id in history) 0.7 else 0.0)
        t.id to (if (t.id == current) Double.NEGATIVE_INFINITY else 1.0 - d / 2 + preference)
    }
    return tracks.sortedByDescending { score.getValue(it.id) }
}

fun voiceMatch(tracks: List<Track>, query: String): Track? {
    if (query.isBlank() || MusicLinks.looksLikeLink(query)) return null
    return tracks.firstOrNull { it.title.normalized() == query.normalized() }
        ?: tracks.firstOrNull { it.matchesMusic(query) }
}

fun localQueue(tracks: List<Track>) = tracks.filter { it.sourceType != AudioSourceType.ONLINE }
