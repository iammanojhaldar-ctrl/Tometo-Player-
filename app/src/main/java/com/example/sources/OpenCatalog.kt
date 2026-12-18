package com.example.sources

import com.example.data.AudioSourceType
import com.example.data.Track

/** Only user-saved YouTube items belong in the online library. */
internal fun Track.isSavedYouTube() = sourceType == AudioSourceType.ONLINE &&
    YouTubeAudio.idForMedia(uriString)?.let { id == "yt_$it" } == true
