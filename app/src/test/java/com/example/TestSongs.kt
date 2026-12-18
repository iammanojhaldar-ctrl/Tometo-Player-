package com.example

import com.example.sources.YouTubeAudio


internal val testSongs = listOf("Bengali","Hindi","Telugu","Kannada","Odia","Malayalam","Bhojpuri").mapIndexed { i, name ->
    YouTubeAudio.track("testvideo0$i", "Test $i", "Artist $i", 123000L).copy(genre=name)
}
