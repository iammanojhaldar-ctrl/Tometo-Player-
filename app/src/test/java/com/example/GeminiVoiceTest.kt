package com.example

import com.example.ai.liveSetup
import com.example.ai.liveAudio
import com.example.ui.components.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class GeminiVoiceTest {
    @Test fun textModelSelectionReplyAndErrors() {
        val models=GeminiApi.textModels(listOf("models/gemini-live-1","models/gemini-flash-image",
            "models/gemini-2.5-flash","models/gemini-2.5-flash-lite"))
        assertEquals(listOf("models/gemini-2.5-flash-lite","models/gemini-2.5-flash"),models)
        val data=JSONObject("""{"candidates":[{"content":{"parts":[{"thought":true,"text":"hidden"},{"text":"HELP "},{"text":"ok"}]}}]}""")
        assertEquals("HELP ok",GeminiApi.replyText(data))
        assertTrue(chatFailure(GeminiFailure(429)).contains("429"))
        assertTrue(chatFailure(GeminiFailure(403)).contains("403"))
        assertTrue(chatFailure(GeminiFailure(400,"API_KEY_INVALID")).contains("Key"))
        val queries=mutableListOf<String>()
        localChat("মন মানে না গান",null){queries.add(it)}
        localChat("mon mane na",ASK_TITLE){queries.add(it)}
        assertEquals(listOf("মন মানে না","mon mane na"),queries)
    }

    @Test fun liveModelAndPcmProtocol() {
        val models=listOf("models/gemini-2.5-flash","models/gemini-4-live")
        val chosen=GeminiApi.selectLive(models)
        assertEquals("models/gemini-4-live",chosen)
        assertNull(GeminiApi.selectLive(listOf("models/gemini-2.5-flash")))
        val setup=JSONObject(liveSetup(chosen!!)).getJSONObject("setup")
        assertEquals(chosen,setup.getString("model"))
        assertEquals("AUDIO",setup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0))
        assertEquals(6,setup.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations").length())
        val audio=JSONObject(liveAudio(byteArrayOf(0,1,2,3),2)).getJSONObject("realtimeInput").getJSONObject("audio")
        assertEquals("audio/pcm;rate=16000",audio.getString("mimeType"))
        assertEquals("AAE=",audio.getString("data"))
    }
}
