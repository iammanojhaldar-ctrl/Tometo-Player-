package com.example.ai

import com.example.data.*
import com.example.sources.*
import java.io.IOException
import kotlinx.coroutines.CancellationException

internal const val COMMANDS = "pause, resume, next, previous, shuffle_on, shuffle_off, repeat, mute, unmute, volume_up, volume_down, volume 0..100, speed 0.5..2, seek seconds, sleep minutes, eq FLAT/TOMATO_BASS/WARM_VINYL/VOCAL_CLARITY/LATE_NIGHT, night_cyan_dark, mint_forest_light, system_auto, like, unlike, queue, queue_next, playlist NAME, add_playlist NAME, home, files, library, settings, tools, scan, import, pet_on, pet_off, roam_on, roam_off, reset_pet, private_on, private_off, key_settings, phone_settings, backup, restore, help"
internal const val GUIDE = "Tometo Music on Android. Tap tomato for chat. Voice needs microphone and Google AI Studio key. Settings > Gemini API key. My Files > Scan music needs Music and audio permission. Import uses the system picker. Search > Online > Search YouTube. Identify fingerprints eight seconds via Shazam. YouTube uses the experimental NewPipe adapter, independent of Metrolist. A failed stream may still appear in search. Try another song or YouTube Music. Never ask for keys or claim access to Android or third party apps. Only diagnose Tometo. Never invent an error or claim a change without a tool result."

internal fun directPlay(text:String):String? {
    val q=text.trim()
    val before=Regex("^(?:play|শোনাও|চালাও|bajao|bajie dao)\\s+(.+)$",RegexOption.IGNORE_CASE)
    val after=Regex("^(.+?)\\s+(?:চালাও|বাজাও|চালিয়ে দাও|শোনাও|bajao|chalao|bajie dao|play koro)$",RegexOption.IGNORE_CASE)
    return (before.matchEntire(q) ?: after.matchEntire(q))?.groupValues?.get(1)?.trim()
}
internal fun songQuery(q:String):String {
    val clean=q.trim().lowercase().replace(Regex("[?!।]+$"),"")
    return when(clean) {
        "বাংলা গান","একটা বাংলা গান","bangla gaan","a bengali song","bengali song","bangla song" -> "Bengali"
        "হিন্দি গান","একটা হিন্দি গান","hindi song","hindi gaan","a hindi song" -> "Hindi"
        else -> q.trim()
    }
}

internal fun catalogMatch(tracks:List<Track>,query:String,online:Boolean):Track? {
    val allowed=tracks.filter { it.sourceType==AudioSourceType.DEVICE_MEDIA_STORE ||
        (online && it.sourceType==AudioSourceType.ONLINE) }
    val q=songQuery(query)
    if (q.isBlank()) return null
    return voiceMatch(allowed,q) ?: allowed.firstOrNull {
        it.id in OpenCatalog.byId && q.contains(it.title,ignoreCase=true)
    }
}

internal class SourceIssue(val stage:String):IOException(stage)

internal fun resolveSong(provider:YouTubeProvider?,query:String):Track {
    val source=provider ?: throw SourceIssue("disabled")
    val hits=try {source.search(query)}
        catch(e:CancellationException){throw e}
        catch(_:Exception){throw SourceIssue("search")}
    if(hits.isEmpty()) throw SourceIssue("empty")
    val terms=query.lowercase().split(Regex("\\s+")).filter { it.length>1 }
    val ranked=hits.sortedByDescending { song ->
        terms.count { (song.title+" "+song.artist).contains(it,true) }
    }
    for(hit in ranked.take(3)) {
        if(terms.isNotEmpty() && terms.none { (hit.title+" "+hit.artist).contains(it,true) }) continue
        val id=YouTubeAudio.idForMedia(hit.uriString) ?: continue
        try {
            val resolved=source.resolve(id)
            if(resolved.track.id==hit.id && source.permitsStream(resolved.stream)) return resolved.track
        } catch(e:CancellationException){throw e}
        catch(_:Exception){source.invalidate(id)}
    }
    throw SourceIssue("resolve")
}

internal fun explanation(stage:String):String = when(stage) {
    "offline" -> "ইন্টারনেট নেই। ১. ডেটা বা Wi-Fi চালু করো। ২. আবার চেষ্টা করো। অফলাইনে My Files থেকে গান চালাতে পারো।"
    "controller" -> "প্লেয়ার এখনও প্রস্তুত হয়নি। ১. একটু অপেক্ষা করো। ২. না হলে অ্যাপ আবার খোলো।"
    "disabled" -> "এই বিল্ডে YouTube বন্ধ আছে। ১. Home থেকে Play mix চাপো। ২. অথবা My Files খোলো।"
    "search" -> "YouTube সার্চে সংযোগ ব্যর্থ। ১. অন্য নেটওয়ার্কে চেষ্টা করো। ২. Search → Online থেকে আবার খোঁজো।"
    "empty" -> "মিল পাইনি। ১. গান ও শিল্পীর নাম একসঙ্গে লেখো। ২. Search দিয়ে ফলগুলো দেখো।"
    "resolve" -> "সার্চের ফল থেকে বাজানোর উপযোগী অডিও পাইনি। ১. Search চাপো। ২. অন্য রেকর্ডিং বাছো অথবা YouTube Music খোলো।"
    "stream" -> "গান পাওয়া গেছে, কিন্তু অডিও চলেনি। ১. অন্য রেকর্ডিং চেষ্টা করো। ২. Home → Play mix পরীক্ষা করো। ৩. শুধু YouTube ব্যর্থ হলে YouTube Music খোলো।"
    "file" -> "ফাইল খোলা যায়নি। ১. My Files → Scan music। ২. অনুমতি দাও বা Import দিয়ে ফাইল বাছো।"
    "mic" -> "মাইকের অনুমতি নেই। ১. ফোনের App info → Permissions → Microphone খোলো। ২. Allow while using the app বেছে নাও।"
    "key" -> "১. Settings → Gemini API key খোলো। ২. নিজের Google AI Studio key বসিয়ে Save key চাপো।"
    "ai" -> "Tometo উত্তর পায়নি। ১. ইন্টারনেট পরীক্ষা করো। ২. Settings → Gemini API key যাচাই করো। ৩. AI Studio-তে মডেলের অনুমতি ও কোটা দেখো।"
    else -> "এখন নির্দিষ্ট ত্রুটি ধরা পড়েনি। কী করতে গিয়ে সমস্যা হচ্ছে লিখে বলো।"
}
