package com.example
import com.example.ui.components.OpenRouterApi
import com.example.ui.components.OpenRouterFailure
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OpenRouterApiTest {
    @Test fun requestIncludesExplicitModelAndPlayerInstructions() {
        val request=OpenRouterApi.requestBody("openrouter/free","Search for a song","player ready","")
        assertEquals("openrouter/free",request.getString("model"))
        assertEquals("system",request.getJSONArray("messages").getJSONObject(0).getString("role"))
        assertTrue(request.getJSONArray("messages").getJSONObject(0).getString("content").contains("Tometo"))
        assertFalse(OpenRouterApi.validModel("https://evil.invalid"))
    }
    @Test fun readsOpenAICompatibleContent() {
        val response=JSONObject("""{"choices":[{"message":{"content":"HELP hello"}}]}""")
        assertEquals("HELP hello",OpenRouterApi.replyText(response))
    }
    @Test(expected=OpenRouterFailure::class)
    fun missingResponseFails() { OpenRouterApi.replyText(JSONObject("{}")) }
}
