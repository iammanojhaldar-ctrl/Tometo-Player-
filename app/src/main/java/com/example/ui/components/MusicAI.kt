package com.example.ui.components

import android.content.Context
import com.example.ai.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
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

    @Volatile private var lastModel:String?=null
    fun suggest(key:String,prompt:String,state:String,context:String):String {
        val names=lastModel?.let { listOf(it) } ?: models(key,"generateContent")
        val model=listOf("models/gemini-2.5-flash-lite","models/gemini-2.5-flash","models/gemini-3-flash-preview")
            .firstOrNull { it in names } ?: names.firstOrNull {
                "flash" in it && listOf("image","tts","audio","live","robot","embedding").none { excluded -> excluded in it }
            } ?: error("No compatible text model")
        require(model.matches(Regex("models/[a-zA-Z0-9._-]+")))
        lastModel=model
        val instructions = """
            You are Tometo. Respond only about this app and music. $GUIDE
            For questions, troubleshooting or how-to, output HELP then a short explanation with numbered steps in the user's language. Use these observed facts: $state. A missing permission is only relevant to the feature that needs it. Do not execute actions for questions.
            For an explicit instruction return only ACTION and one command from: $COMMANDS.
            To play a song return PLAY and the requested title plus artist, without punctuation between them. If asked to search only return SEARCH and the search query. For a mood request choose a real song. For unrelated topics return SKIP. Never include URLs. Use prior turns only as context.
        """.trimIndent()
        fun part(value:String)=JSONObject().put("parts",JSONArray().put(JSONObject().put("text",value)))
        val request=JSONObject().put("systemInstruction",part(instructions))
            .put("contents",JSONArray().put(part("Prior conversation: "+context.takeLast(900)+"\nCurrent request: "+prompt.take(500))))
            .put("generationConfig",JSONObject().put("maxOutputTokens",1024))
        val response=json(Request.Builder().url("$HOST/v1beta/$model:generateContent").header("x-goog-api-key",key)
            .post(request.toString().toRequestBody("application/json".toMediaType())).build())
        val parts=response.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        return (0 until parts.length()).map { parts.getJSONObject(it) }.first { !it.optBoolean("thought") && it.has("text") }
            .getString("text").trim().take(1500).also { require(it.isNotBlank()) }
    }
}

/** Secret is encrypted using a device-bound Android Keystore key; no plaintext fallback. */
class MusicAI(context:Context) {
    val messages = mutableStateListOf<Pair<String,String>>()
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
    "help","diagnose","সমস্যা","সাহায্য","কি সমস্যা","সমস্যা কোথায়" -> "help"
    "settings","সেটিংস","open settings" -> "settings"
    "my files","ফোনের গান" -> "files"
    "scan","scan music" -> "scan"
    "mute","মিউট" -> "mute"
    "unmute" -> "unmute"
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
fun TometoChat(hub:MusicAI,configure:()->Unit,action:(String)->String,play:suspend(String)->String,find:(String)->Unit,voice:()->Unit) {
    val scope=rememberCoroutineScope()
    val messages=hub.messages
    var input by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val scroll=rememberScrollState()
    val palette=LocalTometoPalette.current
    val history=rememberScrollState()
    LaunchedEffect(messages.size,history.maxValue){history.scrollTo(history.maxValue)}
    fun send(request:String,forcePlay:Boolean=false) {
        val q=request.trim()
        if(job!=null || q.isBlank()) return
        keyboard?.hide()
        input=""
        val key=hub.key
        val prior=messages.takeLast(3).joinToString("\n"){ it.first+" → "+it.second }
        val lookup=scope.launch(start=CoroutineStart.LAZY) {
            val answer=try {
                val command=simpleCommand(q)
                val title=directPlay(q)
                when {
                    forcePlay -> play(q)
                    command!=null -> action(command)
                    title!=null -> play(title)
                    key.isBlank() -> "চ্যাটের জন্য Google AI Studio key যোগ করো। গান চালাতে Play চাপো।"
                    else -> {
                        val status=action("help")
                        val response=withContext(Dispatchers.IO){GeminiApi.suggest(key,q,status,prior)}
                            .trim().removePrefix("**").removeSuffix("**")
                        val detail=response.substringAfter(' ',"").trim()
                        when(response.substringBefore(' ').uppercase()) {
                            "ACTION" -> action(detail.lineSequence().first())
                            "PLAY" -> play(detail)
                            "SEARCH" -> {find(detail);"খুঁজছি…"}
                            "HELP" -> detail
                            "SKIP" -> "আমি গান খুঁজতে, প্লেয়ার চালাতে ও অ্যাপের সমস্যা বুঝতে সাহায্য করি।"
                            else -> response
                        }
                    }
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){explanation("ai")+"\n"+action("help").substringBefore('\n')}
            if(messages.size>=18) messages.removeAt(0)
            messages.add(q to answer.substringBefore("\nonline="))
        }
        job=lookup
        lookup.invokeOnCompletion {job=null}
        lookup.start()
    }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(scroll).testTag("pet_chat"),
        verticalArrangement=Arrangement.spacedBy(9.dp)) {
        if(messages.isNotEmpty()) Column(Modifier.fillMaxWidth().heightIn(max=165.dp).verticalScroll(history),
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            messages.forEachIndexed { i,(question,reply) ->
                Text(question,Modifier.align(Alignment.End).background(palette.accent5.copy(.14f),RoundedCornerShape(16.dp)).padding(10.dp))
                Text(reply,Modifier.then(if(i==messages.lastIndex) Modifier.testTag("chat_reply") else Modifier)
                    .liquid(palette,16.dp).padding(11.dp),color=palette.text15)
            }
        }
        OutlinedTextField(input,{input=it.take(500)},placeholder={Text("গান চালাও বা প্রশ্ন করো…")},
            maxLines=3,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().testTag("tometo_chat"),
            keyboardOptions=KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Send),
            keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSend={send(input)}))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            if(job==null) Button(onClick={send(input)},enabled=input.isNotBlank(),modifier=Modifier.testTag("chat_send")){Text("Send")}
            else TextButton(onClick={job?.cancel()}) {Text("Cancel")}
            TextButton(onClick={send(input,true)},enabled=input.isNotBlank() && job==null,modifier=Modifier.testTag("chat_play")){Text("Play")}
            TextButton(onClick={find(input.trim())},enabled=input.isNotBlank() && job==null){Text("Search")}
            TextButton(onClick=voice,modifier=Modifier.testTag("search_modal_ai_action_button")){Text("Voice")}
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={send("কি সমস্যা")},enabled=job==null,modifier=Modifier.testTag("diagnose")){Text("সমস্যা দেখো")}
            OutlinedButton(onClick={action("settings")}){Text("Settings")}
            OutlinedButton(onClick={action("reset_pet")}){Text("Reset Tometo")}
            TextButton(onClick={messages.clear()}){Text("Clear chat")}
        }
        if(hub.key.isBlank()) TextButton(onClick=configure){Text("Connect Google AI Studio")}
        else Text("Send shares your request, recent chat and app status with Gemini. Play tries the title directly.",
            style=MaterialTheme.typography.bodySmall)
        com.example.recognition.Identify(find)
    }
}
