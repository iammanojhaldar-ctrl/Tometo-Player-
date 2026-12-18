package com.example.ui.components

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTometoPalette
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.TimeUnit

internal object GeminiApi {
    const val HOST = "https://generativelanguage.googleapis.com"
    val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(30,TimeUnit.SECONDS).build()

    fun models(key: String, method: String): List<String> {
        val names = mutableListOf<String>()
        var page = ""
        repeat(8) {
            val url = "$HOST/v1beta/models".let { HttpUrl.Builder().scheme("https")
                .host("generativelanguage.googleapis.com").addPathSegments("v1beta/models")
                .addQueryParameter("pageSize","100").apply { if(page.isNotBlank()) addQueryParameter("pageToken",page) }.build() }
            val root = json(Request.Builder().url(url).header("x-goog-api-key",key).build())
            val models = root.optJSONArray("models") ?: JSONArray()
            for(i in 0 until models.length()) {
                val model=models.getJSONObject(i)
                val methods=model.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                if((0 until methods.length()).any { methods.optString(it).equals(method,true) }) names.add(model.getString("name"))
            }
            page=root.optString("nextPageToken")
            if(page.isBlank()) return names
        }
        return names
    }

    fun json(request: Request): JSONObject = http.newCall(request).execute().use {
        check(it.isSuccessful) {"Gemini request failed (HTTP ${it.code})"}
        JSONObject(requireNotNull(it.body).string())
    }

    fun selectLive(names: List<String>): String? {
        return listOf("models/gemini-4-live", "models/gemini-live-1", "models/gemini-3.1-flash-live-preview",
            "models/gemini-2.5-flash-native-audio-preview-12-2025").firstOrNull { it in names }
            ?: names.firstOrNull { ("live" in it || "native-audio" in it) && "duplex" !in it && "transcribe" !in it }
    }

    fun suggest(key:String,prompt:String):String {
        val names=models(key,"generateContent")
        val model=listOf("models/gemini-2.5-flash-lite","models/gemini-2.5-flash","models/gemini-3-flash-preview")
            .firstOrNull { it in names } ?: names.firstOrNull {
                "flash" in it && listOf("image","tts","audio","live","robot","embedding").none { excluded -> excluded in it }
            } ?: error("No compatible text model")
        require(model.matches(Regex("models/[a-zA-Z0-9._-]+")))
        val request=JSONObject().put("contents",JSONArray().put(JSONObject().put("parts",JSONArray().put(
            JSONObject().put("text","You are Tometo. Only control this music player or search music. Reply with ONE line. For controls output exactly ACTION followed by a space and one of pause, resume, next, previous, shuffle_on, shuffle_off, volume_up, volume_down, night_cyan_dark, mint_forest_light, system_auto. For a music request output SEARCH followed by a space and a song title and artist. No links. For unrelated requests output SKIP. User request: "+prompt.take(500))))))
            .put("generationConfig",JSONObject().put("maxOutputTokens",256))
        val response=json(Request.Builder().url("$HOST/v1beta/$model:generateContent").header("x-goog-api-key",key)
            .post(request.toString().toRequestBody("application/json".toMediaType())).build())
        val parts=response.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        return (0 until parts.length()).map { parts.getJSONObject(it) }.first { !it.optBoolean("thought") && it.has("text") }
            .getString("text").trim().take(200).also { require(it.isNotBlank()) }
    }
}

/** Secret is encrypted using a device-bound Android Keystore key; no plaintext fallback. */
class MusicAI(context:Context) {
    private val prefs=context.getSharedPreferences("gemini_secret",Context.MODE_PRIVATE)
    private val alias="tometo.gemini.aes"
    private fun keystore()=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun secret():SecretKey {
        val ks=keystore()
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun restore():String = runCatching {
        val bytes=Base64.decode(prefs.getString("cipher",""),Base64.NO_WRAP)
        require(bytes.size>12)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)
    }.getOrDefault("")
    var key by mutableStateOf(restore())
        private set
    var persistent by mutableStateOf(key.isNotBlank())
        private set

    fun save(value:String) {
        key=value.trim()
        persistent=runCatching {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,secret())
            check(cipher.iv.size==12)
            val bytes=cipher.iv+cipher.doFinal(key.toByteArray())
            prefs.edit().putString("cipher",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit()
        }.getOrDefault(false)
        if(!persistent) prefs.edit().remove("cipher").apply()
    }

    fun forget() {
        key=""
        persistent=false
        prefs.edit().clear().apply()
        runCatching { keystore().deleteEntry(alias) }
    }
}

@Composable
fun GeminiKeyEditor(hub:MusicAI) {
    val p=LocalTometoPalette.current
    var input by remember { mutableStateOf("") }
    Text(if(hub.key.isBlank()) "Connect Google AI Studio" else if(hub.persistent) "API key saved securely on this phone" else "API key active for this session",
        color=p.text15,style=MaterialTheme.typography.titleMedium)
    Text("One Gemini key for voice and AI music search. Requests go directly to Google. Charges or limits may apply.",color=p.textSecondary)
    OutlinedTextField(input,{input=it.trim().take(512)},label={Text(if(hub.key.isBlank()) "Gemini API key" else "Replace Gemini API key")},
        modifier=Modifier.fillMaxWidth().testTag("gemini_key"),singleLine=true,visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
    Button(onClick={hub.save(input);input=""},enabled=input.isNotBlank(),
        modifier=Modifier.fillMaxWidth().testTag("save_provider")) {Text("Save key")}
    if(hub.key.isNotBlank()) TextButton(onClick={hub.forget();input=""}) {Text("Remove key")}
}

internal fun simpleCommand(text:String):String? = when(text.trim().lowercase()) {
    "pause","stop","থামো","থামাও","গান থামাও","বন্ধ করো" -> "pause"
    "play","resume","চালাও","গান চালাও" -> "resume"
    "next","পরের গান","পরের গান চালাও" -> "next"
    "previous","আগের গান" -> "previous"
    "volume up","ভলিউম বাড়াও" -> "volume_up"
    "volume down","ভলিউম কমাও" -> "volume_down"
    "dark mode","ডার্ক মোড" -> "night_cyan_dark"
    "light mode","লাইট মোড" -> "mint_forest_light"
    else -> null
}

@Composable
fun TometoChat(hub:MusicAI,configure:()->Unit,action:(String)->String,find:(String)->Unit,voice:()->Unit) {
    val scope=rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun send() {
        val q=input.trim()
        if(busy || q.isBlank()) return
        keyboard?.hide()
        val local=simpleCommand(q)
        if(local!=null) { answer=action(local);input="";return }
        if(hub.key.isBlank()) {find(q);return}
        busy=true
        val key=hub.key
        scope.launch {
            try {
                val reply=withContext(Dispatchers.IO){GeminiApi.suggest(key,q)}.lineSequence().first().trim()
                when {
                    reply.startsWith("ACTION ") -> answer=action(reply.removePrefix("ACTION "))
                    reply.startsWith("SEARCH ") -> find(reply.removePrefix("SEARCH "))
                    else -> answer="গান খুঁজতে বা প্লেয়ার চালাতে বলো।"
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception) {answer="Tometo couldn’t connect. Tap Search to look up the title directly."}
            finally {busy=false}
        }
    }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("গানের নাম লেখো বা প্লেয়ারকে নির্দেশ দাও।")
        if(answer.isNotBlank()) Text(answer,modifier=Modifier.testTag("chat_reply"))
        OutlinedTextField(input,{ input=it.take(500) },placeholder={Text("Arijit Singh, পরের গান…")},
            singleLine=true,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth().testTag("tometo_chat"),
            keyboardOptions=KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Send),
            keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSend={send()}))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            Button(onClick={send()},enabled=!busy && input.isNotBlank(),modifier=Modifier.testTag("chat_send")) {
                Text(if(busy)"…" else "Send")
            }
            TextButton(onClick={find(input.trim())},enabled=input.isNotBlank() && !busy){Text("Search")}
            TextButton(onClick=voice,modifier=Modifier.testTag("search_modal_ai_action_button")){Text("Voice")}
        }
        if(hub.key.isBlank()) TextButton(onClick=configure){Text("Connect Google AI Studio")}
        else Text("Send uses Gemini for music requests. Search goes directly to the music source.",style=MaterialTheme.typography.bodySmall)
        com.example.recognition.Identify(find)
    }
}
