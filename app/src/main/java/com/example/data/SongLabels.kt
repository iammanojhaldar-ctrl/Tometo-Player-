package com.example.data

private val extension = Regex("""(?i)\.(mp3|flac|wav|ogg|m4a|aac|opus|amr|mka|wma|aiff)$""")
private val spaces = Regex("""[\s_]+""")
private val trackNumber = Regex("""^\d{1,2}\s*[-.]\s+""")
private val separator = Regex("""\s+[-–—]\s+""")
private val opaque = Regex("""(?i)^(?:reelaudio|audio|track|untitled|music|download)?[ _.-]*\d{5,}(?:[ _.:-]*\d+)*$""")
private val missing = setOf("", "<unknown>", "unknown", "unknown artist", "local file", "untitled track")

internal fun knownTag(value:String) = value.trim().lowercase() !in missing

// Do not split an actual title tag just because the song contains a dash.
internal fun songLabels(title:String, artist:String, file:String, imported:Boolean=false): Pair<String,String> {
    val stem = file.substringAfterLast('/').replace(extension,"").trim()
    val raw = title.trim().replace(extension,"")
    val tagged = knownTag(raw) && !raw.equals(stem,true) && !opaque.matches(raw)
    var name = if (tagged) raw else stem.ifBlank { raw }
    var by = artist.trim().takeIf(::knownTag)
    if (!tagged) {
        name = name.replace(spaces," ").replace(trackNumber,"").trim()
        val parts = name.split(separator,limit=2)
        if (parts.size==2 && parts.all(::knownTag) && !parts.first().all(Char::isDigit) &&
            (by==null || by.equals(parts.first(),true))) {
            by = by ?: parts.first()
            name = parts.last()
        }
    }
    if (name.isBlank() || opaque.matches(name)) name = if(imported) "Imported audio" else "Untitled track"
    return name to (by ?: if(imported) "Local file" else "Unknown Artist")
}
