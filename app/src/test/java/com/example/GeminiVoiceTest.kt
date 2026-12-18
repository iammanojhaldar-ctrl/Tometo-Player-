package com.example

import com.example.ai.liveSetup
import com.example.ai.liveAudio
import com.example.ui.components.GeminiApi
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class GeminiVoiceTest {
    @Test fun liveModelAndPcmProtocol() {
        val models=listOf("models/gemini-2.5-flash","models/gemini-4-live")
        val chosen=GeminiApi.selectLive(models)
        assertEquals("models/gemini-4-live",chosen)
        assertNull(GeminiApi.selectLive(listOf("models/gemini-2.5-flash")))
        val setup=JSONObject(liveSetup(chosen!!)).getJSONObject("setup")
        assertEquals(chosen,setup.getString("model"))
        assertEquals("AUDIO",setup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0))
        assertEquals(5,setup.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations").length())
        val audio=JSONObject(liveAudio(byteArrayOf(0,1,2,3),2)).getJSONObject("realtimeInput").getJSONObject("audio")
        assertEquals("audio/pcm;rate=16000",audio.getString("mimeType"))
        assertEquals("AAE=",audio.getString("data"))
    }
}
