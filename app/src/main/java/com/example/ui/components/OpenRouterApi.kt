package com.example.ui.components

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class OpenRouterFailure(val status:Int):IOException("OpenRouter HTTP $status")
internal object OpenRouterApi {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).build()
    fun validModel(model:String)=model.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}/[A-Za-z0-9][A-Za-z0-9._:-]{0,115}"))
    fun requestBody(model:String,prompt:String,state:String,context:String):JSONObject {
        require(validModel(model))
        return JSONObject().put("model",model).put("max_tokens",1024)
            .put("messages",JSONArray()
                .put(JSONObject().put("role","system").put("content",tometoAiInstructions(state)))
                .put(JSONObject().put("role","user").put("content","Prior conversation: "+context.takeLast(900)+"\nCurrent request: "+prompt.take(500))))
    }
    fun replyText(response:JSONObject):String {
        val text=response.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty().trim()
        if(text.isBlank()) throw OpenRouterFailure(0)
        return text.take(1500)
    }
    suspend fun suggest(key:String,model:String,prompt:String,state:String,context:String):String =
        suspendCancellableCoroutine { continuation ->
            require(key.matches(Regex("[A-Za-z0-9_-]{16,512}")))
            val request=Request.Builder().url("https://openrouter.ai/api/v1/chat/completions")
                .header("Authorization","Bearer "+key)
                .post(requestBody(model,prompt,state,context).toString().toRequestBody("application/json".toMediaType()))
                .build()
            val call=http.newCall(request)
            continuation.invokeOnCancellation {call.cancel()}
            call.enqueue(object:Callback {
                override fun onFailure(call:Call,e:IOException) {continuation.resumeWith(Result.failure(e))}
                override fun onResponse(call:Call,response:Response) {
                    continuation.resumeWith(runCatching { response.use {
                        if(!it.isSuccessful) throw OpenRouterFailure(it.code)
                        replyText(JSONObject(requireNotNull(it.body).string()))
                    } })
                }
            })
        }
}
