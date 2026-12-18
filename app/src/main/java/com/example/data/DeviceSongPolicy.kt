package com.example.data

import java.util.Locale

/** Conservative metadata filter, used only by MediaStore scans. User-picked files bypass it. */
object DeviceSongPolicy {
    private val privateFolders = Regex(
        """(?:^|/)(?:call(?:s|record(?:ings?|s|er)?)?|record(?:ings?|s|er)|recordedaudio|recordedcalls?|""" +
            """voicenotes?|voicememos?|voicerecord(?:ings?|er|s)?|soundrecorder|audiorecorder|""" +
            """whatsapp(?:business)?voicenotes?|telegramvoice|com\.android\.soundrecorder|""" +
            """dialer|phonerecord(?:ings?|er)|miui/soundrecorder|ringtones?|alarms?|notifications?|""" +
            """podcasts?|audiobooks?|কলরেকর্ডিং|রেকর্ডিং)(?:/|$)"""
    )
    private val privateNames = Regex(
        """^(?:ptt[-_ ]?\d|aud[-_ ]?\d{8}[-_ ]?wa|(?:call|phone|audio|voice|sound)[ _-]*rec(?:ord(?:ings?|er)?)?|""" +
            """(?:record(?:ing|ed)?|rec|voice[ _-]*(?:note|memo)|inbound|outbound|incoming|outgoing|""" +
            """কল[ _-]*রেকর্ড|রেকর্ডিং|कॉल[ _-]*रिकॉर्डिंग)(?:[ _.\d-]|$)|\+?\d{9,}[_ -]\d{6,})"""
    )

    fun include(path: String, file: String, title: String, artist: String, duration: Long): Boolean {
        val folder = "/" + path.lowercase(Locale.ROOT).replace('\\', '/')
            .replace(" ", "").replace("-", "").replace("_", "").trim('/') + "/"
        if (duration < 2_000 || privateFolders.containsMatchIn(folder)) return false
        if (listOf(file, title).any { privateNames.containsMatchIn(it.trim().lowercase(Locale.ROOT)) }) return false
        val musicFolder = folder.contains("/music/") || folder.contains("/songs/")
        val tagged = artist.isNotBlank() && artist != "<unknown>"
        if (file.endsWith(".amr", true) || (file.endsWith(".opus", true) && !tagged && !musicFolder)) return false
        return duration >= 30_000 || tagged || musicFolder
    }
}


/** Imported recordings remain accessible from Library but never enter automatic mixes. */
fun Track.isAutomaticMusic(): Boolean = when (sourceType) {
    AudioSourceType.BUNDLED -> false
    AudioSourceType.IMPORTED_DOCUMENT -> {
        val path = runCatching { java.net.URI(uriString).path.orEmpty().replace(':', '/') }.getOrDefault("")
        artist.lowercase(Locale.ROOT) !in setOf("", "local file", "unknown artist", "<unknown>") &&
            DeviceSongPolicy.include(path.substringBeforeLast('/', ""), path.substringAfterLast('/'), title, artist, durationMs)
    }
    else -> true
}
