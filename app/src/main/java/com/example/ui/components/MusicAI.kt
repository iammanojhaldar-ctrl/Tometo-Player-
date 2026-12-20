package com.example.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.data.profileSuffix

import androidx.core.content.edit
import android.content.Context
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.Locale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.data.ChatHistoryDatabase
import com.example.data.ChatHistoryStore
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

internal class GeminiFailure(val status:Int, val reason:String="") : java.io.IOException("AI HTTP $status")

internal fun chatFailure(error:Exception):String {
    val hint="সরাসরি গান খুঁজতে Search ট্যাব ব্যবহার করো।"
    val message=when(error) {
        is OpenRouterFailure -> when(error.status) {
            401,403 -> "OpenRouter key is invalid or not authorized. Check AI Providers in Settings."
            402 -> "OpenRouter credits are unavailable for this model. Select a free model or check your account."
            404 -> "OpenRouter model unavailable. Select another model in Settings."
            429 -> "OpenRouter rate limit reached. Try again later."
            else -> "OpenRouter request failed. Check the model and connection."
        }
        is GeminiFailure -> when {
            error.reason=="API_KEY_INVALID" || error.status==401 -> "Gemini Key গ্রহণ করেনি। Home → Settings → Gemini API key থেকে নতুন Key সেভ করো।"
            error.status==403 -> "Gemini অনুমতি দেয়নি (403)। AI Studio-তে এই Key-এর প্রজেক্ট ও API অনুমতি দেখো।"
            error.status==429 -> "Gemini-র অনুরোধের সীমা বা কোটা শেষ (429)। একটু পরে চেষ্টা করো বা AI Studio-তে Usage দেখো।"
            error.status==404 -> "Gemini-তে উপযুক্ত চ্যাট মডেল পাওয়া যায়নি। AI Studio-তে মডেলের অনুমতি দেখো।"
            error.status in 500..599 -> "Gemini এখন সাড়া দিচ্ছে না (${error.status})। পরে চেষ্টা করো।"
            error.status==0 -> "Gemini থেকে ব্যবহারযোগ্য উত্তর আসেনি। প্রশ্নটা ছোট করে আবার লিখো।"
            else -> "Gemini অনুরোধ গ্রহণ করেনি (HTTP ${error.status})।"
        }
        is java.io.InterruptedIOException -> "AI Provider-এর উত্তর আসতে বেশি সময় লাগছে। একটু পরে চেষ্টা করো।"
        is java.io.IOException -> "AI Provider-এ সংযোগ হয়নি। ডেটা বা Wi-Fi পরীক্ষা করো।"
        else -> "অনুরোধটি শেষ করতে পারিনি। আবার চেষ্টা করো।"
    }
    return "$message\n$hint"
}

internal fun tometoAiInstructions(state:String):String = """
            You are Tometo. Understand Bengali, Banglish, Hindi and English. Respond only about this app and music. For greetings or an incomplete song request use HELP and ask for a title. For a bare song title use SEARCH. $GUIDE
            For questions, troubleshooting or how-to, output HELP then a short explanation with numbered steps in the user's language. Use these observed facts: $state. A missing permission is only relevant to the feature that needs it. Do not execute actions for questions.
            For an explicit instruction return only ACTION and one command from: $COMMANDS.
            To play a song return PLAY and the requested title plus artist, without punctuation between them. If asked to search only return SEARCH and the search query. For a mood request choose a real song. For unrelated topics return SKIP. Never include URLs. Use prior turns only as context.
        """.trimIndent()

internal object GeminiApi {
    const val HOST = "https://generativelanguage.googleapis.com"
    val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(30,TimeUnit.SECONDS).build()

    suspend fun models(key: String, method: String): List<String> {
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

    suspend fun json(request: Request): JSONObject = suspendCancellableCoroutine { continuation ->
        val call=http.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call,e: java.io.IOException) {
                continuation.resumeWith(Result.failure(e))
            }
            override fun onResponse(call: Call,response: Response) {
                continuation.resumeWith(runCatching { response.use { parse(it) } })
            }
        })
    }

    private fun parse(it:Response):JSONObject {

        if (!it.isSuccessful) {
            val reason=runCatching {
                JSONObject(it.peekBody(8192).string()).getJSONObject("error")
                    .getJSONArray("details").getJSONObject(0).optString("reason")
            }.getOrDefault("")
            throw GeminiFailure(it.code,reason)
        }
        return JSONObject(requireNotNull(it.body).string())
    }

    fun selectLive(names: List<String>): String? {
        return listOf("models/gemini-4-live", "models/gemini-live-1", "models/gemini-3.1-flash-live-preview",
            "models/gemini-2.5-flash-native-audio-preview-12-2025").firstOrNull { it in names }
            ?: names.firstOrNull { ("live" in it || "native-audio" in it) && "duplex" !in it && "transcribe" !in it }
    }

    @Volatile private var lastModel:String?=null

    fun textModels(names:List<String>) = names.distinct().filter { model ->
        model.matches(Regex("models/gemini-[a-zA-Z0-9._-]+")) &&
            ("flash" in model || "pro" in model) &&
            listOf("image","tts","audio","live","robot","embedding","research","computer-use","vision","video","deep-think")
                .none { it in model }
    }.sortedBy { model ->
        (if("flash" in model) 0 else 10) + (if("preview" in model || "exp" in model) 4 else 0) +
            (if("lite" in model) 0 else 1)
    }

    suspend fun suggest(key:String,prompt:String,state:String,context:String):String {
        val instructions = tometoAiInstructions(state)
        fun part(value:String)=JSONObject().put("parts",JSONArray().put(JSONObject().put("text",value)))
        val request=JSONObject().put("systemInstruction",part(instructions))
            .put("contents",JSONArray().put(part("Prior conversation: "+context.takeLast(900)+"\nCurrent request: "+prompt.take(500))))
            .put("generationConfig",JSONObject().put("maxOutputTokens",1024))
        val body=request.toString().toRequestBody("application/json".toMediaType())
        val cached=lastModel
        val tried=mutableSetOf<String>()
        var failure=GeminiFailure(404)
        for (pass in 0..1) {
            val candidates=if(pass==0) listOfNotNull(cached) else textModels(models(key,"generateContent"))
            for (model in candidates) {
                if(!tried.add(model)) continue
                if(tried.size>3) throw failure
                try {
                    val response=json(Request.Builder().url("$HOST/v1beta/$model:generateContent")
                        .header("x-goog-api-key",key).post(body).build())
                    val text=replyText(response)
                    lastModel=model
                    return text
                } catch(e:GeminiFailure) {
                    if(e.status !in listOf(404,503)) throw e
                    if(lastModel==model) lastModel=null
                    failure=e
                }
            }
        }
        throw failure
    }

    fun replyText(response:JSONObject):String {
        val parts=response.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")
            ?.optJSONArray("parts") ?: throw GeminiFailure(0)
        val text=(0 until parts.length()).mapNotNull { parts.optJSONObject(it) }
            .filterNot {it.optBoolean("thought")}.joinToString("") { it.optString("text","") }.trim()
        if(text.isEmpty()) throw GeminiFailure(0)
        return text.take(1500)
    }
}

/** Secret is encrypted using a device-bound Android Keystore key; no plaintext fallback. */
class MusicAI(context:Context, private val scope:CoroutineScope, initiallyPrivate:Boolean) {
    companion object {
        private const val SESSION_ALIAS="tometo.cloud.session"
        private fun sessionKey():SecretKey {
            val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(SESSION_ALIAS,null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(SESSION_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            }.generateKey()
        }
        fun sealSession(value:String):String {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,sessionKey())
            return Base64.encodeToString(cipher.iv+cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)
        }
        fun openSession(value:String):String {
            val raw=Base64.decode(value,Base64.NO_WRAP)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,sessionKey(),GCMParameterSpec(128,raw.copyOfRange(0,12)))
            return String(cipher.doFinal(raw.copyOfRange(12,raw.size)),Charsets.UTF_8)
        }
    }
    val messages = mutableStateListOf<Pair<String,String>>()
    private val store=ChatHistoryStore(ChatHistoryDatabase.get(context).chat())
    private val storageLock=Mutex()
    private var saved=emptyList<Pair<String,String>>()
    private var privateChat=initiallyPrivate
    private var revision=0
    var ready by mutableStateOf(false)
        private set
    var historyError by mutableStateOf(false)
        private set
    var savedCount by mutableIntStateOf(0)
        private set
    var job by mutableStateOf<Job?>(null)
        private set

    init {
        scope.launch {
            try {
                saved=store.load()
                savedCount=saved.size
                if(!privateChat) messages.addAll(saved)
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { historyError=true }
            finally { ready=true }
        }
    }

    // Keep replies alive when navigating between tabs. Never persist private turns.
    fun setPrivate(value:Boolean) {
        if(privateChat==value) return
        revision++
        job?.cancel()
        job=null
        privateChat=value
        messages.clear()
        if(!value) messages.addAll(saved)
    }

    fun clearSavedChat() {
        if(!ready) return
        revision++
        job?.cancel()
        job=null
        ready=false
        scope.launch {
            try {
                storageLock.withLock { store.clear() }
                saved=emptyList()
                savedCount=0
                messages.clear()
                historyError=false
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { historyError=true }
            finally { ready=true }
        }
    }

    private suspend fun persist(turns:List<Pair<String,String>>, token:Int) {
        if(privateChat || token!=revision) return
        saved=turns.takeLast(ChatHistoryStore.LIMIT)
        savedCount=saved.size
        val snapshot=saved
        try {
            storageLock.withLock { if(token==revision && !privateChat) store.save(snapshot) }
            historyError=false
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { historyError=true }
    }

    fun submit(q:String, respond:suspend (String,String?)->String) {
        if(!ready || job!=null || q.isBlank()) return
        val token=revision
        val prior=messages.takeLast(3).joinToString("\n"){ it.first+" → "+it.second }
        val previous=messages.lastOrNull()?.second
        if(messages.size>=ChatHistoryStore.LIMIT) messages.removeAt(0)
        val pending=q to "…"
        messages.add(pending)
        val task=scope.launch(start=CoroutineStart.LAZY) {
            val interrupted=q to "অনুরোধটি অসম্পূর্ণ রয়েছে। আবার চেষ্টা করতে পারো।"
            try {
                persist(messages.dropLast(1)+interrupted,token)
                val answer=try { respond(prior,previous) }
                catch(e:CancellationException) { throw e }
                catch(e:Exception) { chatFailure(e) }
                if(token==revision && messages.lastOrNull() === pending) {
                    val completed=q to answer.substringBefore("\nonline=").ifBlank {ASK_TITLE}
                    persist(messages.dropLast(1)+completed,token)
                    if(token==revision && messages.lastOrNull() === pending) messages[messages.lastIndex]=completed
                }
            } finally {
                if(token==revision && messages.lastOrNull() === pending) messages[messages.lastIndex]=interrupted
                if(token==revision) job=null
            }
        }
        job=task
        task.start()
    }
    private val prefs=context.getSharedPreferences("gemini_secret"+context.profileSuffix(),Context.MODE_PRIVATE)
    private val alias="tometo.gemini.aes"+context.profileSuffix()
    private fun keystore()=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun secret(keyAlias:String=alias):SecretKey {
        val ks=keystore()
        (ks.getKey(keyAlias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(keyAlias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun restore(slot:String="cipher",keyAlias:String=alias):String = runCatching {
        val bytes=Base64.decode(prefs.getString(slot,""),Base64.NO_WRAP)
        require(bytes.size>12)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,secret(keyAlias),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)
    }.getOrDefault("")
    var key by mutableStateOf(restore())
        private set
    var persistent by mutableStateOf(key.isNotBlank())
        private set

    private val routerAlias=alias+".openrouter"
    var openRouterKey by mutableStateOf(restore("router_cipher",routerAlias))
        private set
    var openRouterPersistent by mutableStateOf(openRouterKey.isNotBlank())
        private set
    var activeProvider by mutableStateOf(prefs.getString("ai_provider","gemini").orEmpty().let { if(it=="openrouter") it else "gemini" })
        private set
    var openRouterModel by mutableStateOf(prefs.getString("router_model","openrouter/free").orEmpty().ifBlank{"openrouter/free"})
        private set
    var openRouterVoiceLocale by mutableStateOf(prefs.getString("router_voice_locale","").orEmpty().let { if(it in setOf("bn-IN","hi-IN","en-IN")) it else "" })
        private set
    fun selectVoiceLocale(locale:String) {
        require(locale in setOf("","bn-IN","hi-IN","en-IN"))
        openRouterVoiceLocale=locale
        prefs.edit { putString("router_voice_locale",locale) }
    }
    val chatKey get()=if(activeProvider=="openrouter") openRouterKey else key
    fun selectProvider(provider:String) {
        require(provider in setOf("gemini","openrouter"))
        activeProvider=provider
        prefs.edit { putString("ai_provider",provider) }
    }
    fun saveOpenRouter(value:String) {
        require(value.matches(Regex("[A-Za-z0-9_-]{16,512}")))
        openRouterKey=value
        openRouterPersistent=runCatching {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,secret(routerAlias))
            check(cipher.iv.size==12)
            prefs.edit().putString("router_cipher",Base64.encodeToString(cipher.iv+cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)).commit()
        }.getOrDefault(false)
        if(!openRouterPersistent) prefs.edit { remove("router_cipher") }
    }
    fun forgetOpenRouter() {
        openRouterKey=""
        openRouterPersistent=false
        prefs.edit { remove("router_cipher") }
        runCatching { keystore().deleteEntry(routerAlias) }
    }
    fun saveOpenRouterModel(model:String) {
        require(OpenRouterApi.validModel(model))
        openRouterModel=model
        prefs.edit { putString("router_model",model) }
    }

    fun save(value:String) {
        key=value.trim()
        persistent=runCatching {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,secret())
            check(cipher.iv.size==12)
            val bytes=cipher.iv+cipher.doFinal(key.toByteArray())
            prefs.edit().putString("cipher",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit()
        }.getOrDefault(false)
        if(!persistent) prefs.edit { remove("cipher") }
    }

    fun forget() {
        key=""
        persistent=false
        prefs.edit { remove("cipher") }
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
    if(hub.key.isNotBlank()) TextButton(onClick={hub.forget();input=""}) {Text("Remove key from phone")}
}

internal fun simpleCommand(text:String):String? = when(text.trim().lowercase()) {
    "help","diagnose","সমস্যা","সাহায্য","কি সমস্যা","সমস্যা কোথায়" -> "help"
    "settings","সেটিংস","open settings" -> "settings"
    "my files","ফোনের গান","library","open library","লাইব্রেরি" -> "files"
    "home","হোম" -> "home"
    "gan chalao","gaan chalao","play a song","play music","একটা গান চালাও" -> "ask_title"
    "like","লাইক করো" -> "like"
    "unlike","লাইক সরাও" -> "unlike"
    "queue","up next" -> "queue"
    "porer gaan","next song" -> "next"
    "ager gaan","previous song" -> "previous"
    "gaan thamao","gaan bondho koro" -> "pause"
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

internal const val ASK_TITLE="কোন গানটি খুঁজব? গানের নাম বা শিল্পীর নাম লেখো।"
internal const val HELLO="হাই! আমি টমেটো 🍅 কোন গান শুনতে চাও?"
internal fun localChat(q:String,previous:String?,find:(String)->Unit):String? {
    val clean=q.trim().trimEnd('!','?','।','.',',')
    val normalized=clean.lowercase()
    if(normalized in setOf("hi","hii","hello","hey","হাই","হ্যালো","নমস্কার","hello tometo","hi tometo","tometo")) return HELLO
    if(normalized in setOf("কেমন আছো","কেমন আছ","kemon acho","how are you")) return "ভালো আছি! আজ কী শুনবে?"
    if(normalized in setOf("cancel","থাক","বাদ দাও","থাকুক")) return "ঠিক আছে।"
    if(normalized in setOf("thanks","thank you","ধন্যবাদ")) return "স্বাগতম! 💙"
    if(normalized in setOf("search","find a song","search song","find music","search music","গান খোঁজো","গান খুঁজে দাও","গান খোজো","গান খুঁজো","gaan khojo","gan khojo","gaan khuje dao","gan khuje dao","gaan khujhe dao","গান","song","gaan","gan")) return ASK_TITLE
    if(normalized in setOf("ki korte paro","what can you do","তুমি কী করতে পারো","কি করতে পারো")) return "গান খুঁজতে, চালাতে, প্লেয়ার নিয়ন্ত্রণ করতে আর অ্যাপের সমস্যা বুঝতে সাহায্য করি। কী করতে চাও?"
    val prefix=Regex("^(?:search(?: for)?|find|খুঁজে দাও|খোঁজো|খোজো|khojo|সার্চ করো) +(.+)$",RegexOption.IGNORE_CASE)
    val suffix=Regex("^(.+?) +(?:gaan|gan|song|গান|গানটি|গানটা|khojo|খুঁজে দাও|খোঁজো|search koro)(?: +(?:khojo|খুঁজে দাও|খোঁজো|search koro))?$",RegexOption.IGNORE_CASE)
    val title=(prefix.matchEntire(clean) ?: suffix.matchEntire(clean))?.groupValues?.get(1)
        ?: if(previous==ASK_TITLE && !q.endsWith("?") && clean.length<=180) clean else return null
    if(title.isBlank()) return ASK_TITLE
    if(com.example.sources.MusicLinks.looksLikeLink(title)) return "ভিডিও লিংকটি Search ট্যাবে পেস্ট করো।"
    find(title)
    return "YouTube-এ ‘$title’ খুঁজছি।"
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun TometoChat(hub:MusicAI,action:(String)->String,play:suspend(String)->String,find:(String)->Unit,live:Boolean,openVoice:()->Unit) {
    val messages=hub.messages
    var input by remember { mutableStateOf("") }
    val job=hub.job
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    val palette=LocalTometoPalette.current
    val history=rememberLazyListState()
    LaunchedEffect(messages.size,messages.lastOrNull()) { if(messages.isNotEmpty()) history.scrollToItem(messages.lastIndex) }
    val voiceContext=androidx.compose.ui.platform.LocalContext.current.applicationContext
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var speechReady by remember { mutableStateOf(false) }
    var speechError by remember { mutableStateOf("") }
    DisposableEffect(voiceContext,hub.activeProvider) {
        val engine=if(hub.activeProvider=="openrouter") TextToSpeech(voiceContext) { result -> speechReady=result==TextToSpeech.SUCCESS } else null
        tts=engine
        onDispose { speechReady=false; engine?.stop();engine?.shutdown();tts=null }
    }
    fun send(request:String,speak:Boolean=false) {
        val q=request.trim()
        if(!hub.ready || job!=null || q.isBlank()) return
        keyboard?.hide()
        input=""
        val provider=hub.activeProvider
        val key=hub.chatKey
        val model=hub.openRouterModel
        hub.submit(q) { prior,previous ->
                val answer=when {
                    key.isBlank() -> if (provider == "openrouter") "Add your OpenRouter API key in Settings → AI Providers."
                        else "Add your Gemini API key in Settings → AI Providers."
                    else -> {
                        val status=action("help")
                        val response=withTimeoutOrNull(26000) {
                            withContext(Dispatchers.IO){if(provider=="openrouter") OpenRouterApi.suggest(key,model,q,status,prior) else GeminiApi.suggest(key,q,status,prior)}
                        }?.trim() ?: throw java.net.SocketTimeoutException()
                        val cleaned=response.trim().replace("**","").replaceFirst(Regex("[: ]*\\s+")," ")
                        val detail=cleaned.substringAfter(' ',"").trim()
                        when(cleaned.substringBefore(' ').uppercase()) {
                            "ACTION" -> action(detail.lineSequence().first())
                            "PLAY" -> play(detail)
                            "SEARCH" -> {find(detail);"খুঁজছি…"}
                            "HELP" -> detail
                            "SKIP" -> "আমি গান খুঁজতে, প্লেয়ার চালাতে ও অ্যাপের সমস্যা বুঝতে সাহায্য করি।"
                            else -> cleaned
                        }
                    }
                }
                if(speak && provider=="openrouter" && speechReady) {
                    val engine=tts
                    val language=when {
                        answer.any { it in '\u0980'..'\u09FF' } -> Locale.forLanguageTag("bn-IN")
                        answer.any { it in '\u0900'..'\u097F' } -> Locale.forLanguageTag("hi-IN")
                        else -> if(hub.openRouterVoiceLocale.isBlank()) Locale.getDefault() else Locale.forLanguageTag(hub.openRouterVoiceLocale)
                    }
                    if(engine!=null && engine.setLanguage(language)>=TextToSpeech.LANG_AVAILABLE)
                        engine.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"tometo-"+System.nanoTime())
                    else speechError="Speech voice unavailable on this phone. Read the reply."
                }
                answer
        }
    }
    val voiceLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if(result.resultCode==Activity.RESULT_OK && hub.activeProvider=="openrouter") {
            val spoken=result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if(!spoken.isNullOrBlank()) send(spoken.take(500),true)
            else speechError="No speech was recognized. Try again."
        }
    }
    val blue=palette.text15
    val red=palette.accent5
    val ink=palette.text15
    val field=palette.onAccent
    Column(Modifier.fillMaxSize().testTag("pet_chat").padding(vertical=6.dp),
        verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().liquid(palette,28.dp,true).padding(4.dp)) {
            listOf("gemini" to "Gemini","openrouter" to "OpenRouter").forEach { (id,label) ->
                val selected=hub.activeProvider==id
                Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                    .background(if(selected) palette.accent5 else Color.Transparent)
                    .selectable(selected,enabled=job==null && !live,role=Role.Tab) { hub.selectProvider(id) }
                    .heightIn(min=48.dp),contentAlignment=Alignment.Center) {
                    Text(label,color=if(selected) palette.onAccent else ink,fontWeight=FontWeight.SemiBold)
                }
            }
        }
        if(live) Text(if(com.example.ai.LiveService.muted) "Live muted · Tap the mic for controls"
            else "Live active · Tap the mic for controls",color=ink,style=MaterialTheme.typography.bodySmall)
        if(job!=null) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(),color=ink)
        if(speechError.isNotBlank()) Text(speechError,color=ink,style=MaterialTheme.typography.bodySmall)
        if(hub.historyError) Text("Could not save or read chat history on this phone.",color=ink)
        if(messages.isEmpty()) Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.size(112.dp).liquid(palette,56.dp,true),contentAlignment=Alignment.Center) {
                TometoBrandLogo(tint=palette.accent5,modifier=Modifier.size(74.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("What’s on your mind?",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=ink)
            Spacer(Modifier.height(8.dp))
            Text(if(hub.chatKey.isBlank()) "Connect your AI provider in Settings to chat." else "Ask for a song or control playback.",color=ink,style=MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
        } else LazyColumn(Modifier.fillMaxWidth().weight(1f),state=history,
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            itemsIndexed(messages) { i,(question,reply) ->
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(question,Modifier.align(Alignment.End).widthIn(max=290.dp)
                    .background(palette.accent5,RoundedCornerShape(20.dp,20.dp,4.dp,20.dp)).padding(13.dp),color=field)
                Text(reply,Modifier.then(if(i==messages.lastIndex) Modifier.testTag("chat_reply") else Modifier)
                    .liquid(palette,20.dp).padding(13.dp),color=ink)
            }
        }
        }
        Row(Modifier.fillMaxWidth().liquid(palette,28.dp,true).padding(horizontal=4.dp),
            verticalAlignment=Alignment.CenterVertically) {
            TextField(input,{input=it.take(500)},placeholder={Text("Ask Tometo…",color=palette.textSecondary)},minLines=1,maxLines=4,
                colors=TextFieldDefaults.colors(focusedTextColor=blue,unfocusedTextColor=blue,cursorColor=blue,
                    focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
                    focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent),
                modifier=Modifier.weight(1f).testTag("tometo_chat"),
                keyboardOptions=KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Send),
                keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSend={send(input)}))
            if(live || hub.activeProvider=="gemini") IconButton({
                keyboard?.hide()
                openVoice()
            },Modifier.testTag("top_bar_tometo"),enabled=live || job==null) {
                Icon(Icons.Rounded.Mic,if(live) "Live controls" else "Gemini Live",tint=palette.accent5)
            } else if(job==null) IconButton({
                speechError=""
                try { voiceLauncher.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT,"Speak to Tometo")
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).apply {
                       if(hub.openRouterVoiceLocale.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE,hub.openRouterVoiceLocale)
                    }) }
                catch(_:Exception) {speechError="No speech recognizer available. Use the keyboard."}
            },enabled=hub.ready && hub.chatKey.isNotBlank()) { Icon(Icons.Rounded.Mic,"Speak to OpenRouter",tint=blue) }
            if(job==null) IconButton({send(input)},Modifier.testTag("chat_send")
                .background(if(input.isBlank()) blue.copy(.08f) else red, RoundedCornerShape(24.dp)),
                enabled=hub.ready && input.isNotBlank()) {
                Icon(Icons.Rounded.Send,"Send",tint=if(input.isBlank()) palette.textMuted else palette.onAccent)
            } else IconButton({job.cancel()}) {Icon(Icons.Rounded.Close,"Cancel",tint=red)}
        }
    }
}
