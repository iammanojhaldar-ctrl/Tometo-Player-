package com.example.sources

import com.example.R
import com.example.data.AudioSourceType
import com.example.data.Track

/** Small opt-in catalog. License and attribution travel with each source, never a raw share URL. */
data class Recording(
    val key: String, val title: String, val by: String, val language: String, val aliases: String,
    val license: String, val source: String, val audio: String, val durationMs: Long
) {
    val id get() = "web_$key"
    val licenseUrl get() = "https://creativecommons.org/licenses/" +
        (if (license.startsWith("CC BY-SA")) "by-sa" else "by") + "/" + license.substringAfterLast(' ') + "/"

    fun asTrack() = Track(
        id = id, title = title, artist = by, album = "$language · $license", genre = language,
        sourceType = AudioSourceType.ONLINE, uriString = audio, durationMs = durationMs,
        fallbackCoverRes = R.drawable.img_cover_bloom
    )
}

object OpenCatalog {
    val recordings = listOf(
        Recording(
            "ggbn", "ধনধান্য পুষ্পভরা", "GeetGanga", "Bengali",
            "Bangla বাংলা Dhano Dhanyo Pushpe Bhora Dhono Dhanno", "CC BY-SA 2.5",
            "https://geetganga.org/geets/dhano-dhany-pushpe-bhara",
            "https://geetganga.org/files/audio/Dhano%20Dhanyo%20Pushpe%20Bhora.mp3",
            245310L
        ),
        Recording(
            "piano", "ফুলে ফুলে ঢলে ঢলে", "Paramanu Sarkar", "Bengali",
            "Bangla বাংলা Phule Phule Dhole Dhole Tagore Rabindra Sangeet Piano", "CC BY 4.0",
            "https://commons.wikimedia.org/wiki/File:Phule_phule_dhole_dhole_(Rabindra_Sangeet)_on_Piano_by_Paramanu_Sarkar.ogg",
            "https://upload.wikimedia.org/wikipedia/commons/2/2c/Phule_phule_dhole_dhole_%28Rabindra_Sangeet%29_on_Piano_by_Paramanu_Sarkar.ogg",
            88100L
        ),
        Recording(
            "hind", "Kirtana in Hindi", "Subhashish Panigrahi", "Hindi",
            "हिन्दी हिंदी হিন্দি Kirtan", "CC BY-SA 3.0",
            "https://commons.wikimedia.org/wiki/File:Kirtana_in_Hindi.ogg",
            "https://upload.wikimedia.org/wikipedia/commons/7/72/Kirtana_in_Hindi.ogg",
            88890L
        ),
        Recording(
            "bhoj", "Prabhu Yeshu Ji Khulala Darbaar Baay", "Balone21 · Ambika Prasad", "Bhojpuri",
            "भोजपुरी ভোজপুরি Awadhi Bhajan", "CC BY-SA 4.0",
            "https://commons.wikimedia.org/wiki/File:%E0%A4%AA%E0%A5%8D%E0%A4%B0%E0%A4%AD%E0%A5%81_%E0%A4%AF%E0%A4%BF%E0%A4%B6%E0%A5%81_%E0%A4%9C%E0%A5%80_%E0%A4%96%E0%A5%81%E0%A4%B2%E0%A4%B2_%E0%A4%A6%E0%A4%B0%E0%A4%AC%E0%A4%BE%E0%A4%B0_%E0%A4%AC%E0%A4%BE%E0%A4%AF%E0%A4%82_-_Puranchali-Bhojpuri-Awadhi_Folk_Bhajan.ogg",
            "https://upload.wikimedia.org/wikipedia/commons/8/85/%E0%A4%AA%E0%A5%8D%E0%A4%B0%E0%A4%AD%E0%A5%81_%E0%A4%AF%E0%A4%BF%E0%A4%B6%E0%A5%81_%E0%A4%9C%E0%A5%80_%E0%A4%96%E0%A5%81%E0%A4%B2%E0%A4%B2_%E0%A4%A6%E0%A4%B0%E0%A4%AC%E0%A4%BE%E0%A4%B0_%E0%A4%AC%E0%A4%BE%E0%A4%AF%E0%A4%82_-_Puranchali-Bhojpuri-Awadhi_Folk_Bhajan.ogg",
            463780L
        ),
        Recording(
            "kann", "Desha Desha Nannadu", "Geet Ganga", "Kannada",
            "ಕನ್ನಡ দেশ কন্নড় ದೇಶ ದೇಶ ನನ್ನದು", "CC BY-SA 2.5",
            "https://commons.wikimedia.org/wiki/File:%E0%B2%A6%E0%B3%87%E0%B2%B6_%E0%B2%A6%E0%B3%87%E0%B2%B6_%E0%B2%A8%E0%B2%A8%E0%B3%8D%E0%B2%A8%E0%B2%A6%E0%B3%81.ogg",
            "https://upload.wikimedia.org/wikipedia/commons/8/81/%E0%B2%A6%E0%B3%87%E0%B2%B6_%E0%B2%A6%E0%B3%87%E0%B2%B6_%E0%B2%A8%E0%B2%A8%E0%B3%8D%E0%B2%A8%E0%B2%A6%E0%B3%81.ogg",
            347930L
        ),
        Recording(
            "ggma", "Poojya Janani", "GeetGanga", "Malayalam",
            "മലയാളം মালয়ালম പൂജ്യ ജനനി", "CC BY-SA 2.5",
            "https://geetganga.org/geets/poojya-janani",
            "https://geetganga.org/files/audio/Poojya_Janani.mp3",
            298660L
        ),
        Recording(
            "ggte", "Bharati Ma Kannatalli", "GeetGanga", "Telugu",
            "తెలుగు তেলুগু భారతి మా కన్నతల్లి", "CC BY-SA 2.5",
            "https://geetganga.org/geets/bharati-ma-kannatalli",
            "https://geetganga.org/files/audio/bhArati-mA-kannatalli.mp3",
            323660L
        ),
        Recording(
            "ggod", "Ae Maati Mor Sarag", "GeetGanga", "Odia",
            "ଓଡ଼ିଆ Oriya ওড়িয়া ଏ ମାଟି ମୋର ସରଗ", "CC BY-SA 2.5",
            "https://geetganga.org/geets/ae-maati-mor-sarag",
            "https://geetganga.org/files/audio/Ae%20Maati%20Mor%20Sarag.mp3",
            268120L
        ),
    )
    val byId = recordings.associateBy { it.id }
    val tracks = recordings.map { it.asTrack() }
}
