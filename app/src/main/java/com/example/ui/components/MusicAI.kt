package com.example.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppDestination

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.*
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal val services = linkedMapOf(
    "Gemini" to "https://generativelanguage.googleapis.com/v1beta/openai",
    "ChatGPT" to "https://api.openai.com/v1",
    "DeepSeek" to "https://api.deepseek.com",
    "Grok" to "https://api.x.ai/v1"
)

// Deliberately ephemeral. No keys in Bundle, DataStore, history, analytics or backup.
class MusicAI {
    internal class Provider(val name:String,val base:String,val model:String,val key:String)
    internal val profiles = mutableStateMapOf<String,Provider>()
    internal var active by mutableStateOf("")
    internal fun forget(slot:String) {
        profiles.remove(slot)
        if(active==slot) active=profiles.keys.firstOrNull().orEmpty()
    }
    internal fun endpoint(base:String):URI {
        val parsed=URI(base.trim().trimEnd('/'))
        require(parsed.scheme=="https" && !parsed.host.isNullOrBlank() && parsed.rawUserInfo==null &&
            parsed.rawQuery==null && parsed.fragment==null && parsed.normalize()==parsed)
        return URI(parsed.toString().removeSuffix("/chat/completions") + "/chat/completions")
    }
    internal fun suggest(provider:Provider,prompt:String):String {
        val conn = endpoint(provider.base).toURL().openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout=10000
            conn.readTimeout=20000
            conn.instanceFollowRedirects=false
            conn.useCaches=false
            conn.requestMethod="POST"
            conn.doOutput=true
            conn.setRequestProperty("Authorization","Bearer "+provider.key)
            conn.setRequestProperty("Content-Type","application/json")
            val task="Choose one existing song for this request. Reply with just title and artist, one line, no links. Request: "
            val body=JSONObject().put("model",provider.model).put("messages", JSONArray()
                .put(JSONObject().put("role","user").put("content",task+prompt.take(500))))
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            check(conn.responseCode in 200..299)
            val data=conn.inputStream.bufferedReader().use { reader ->
                val buf=CharArray(4096)
                val result=StringBuilder()
                while(true) {
                    val n=reader.read(buf)
                    if(n<0) break
                    require(result.length+n<=131072)
                    result.append(buf,0,n)
                }
                result.toString()
            }
            return JSONObject(data).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                .getString("content").trim().lineSequence().first().take(160)
                .also { require(it.isNotBlank() && !com.example.sources.MusicLinks.looksLikeLink(it)) }
        } finally {conn.disconnect()}
    }
}

@Composable
fun ProviderEditor(hub:MusicAI,slot:String,onDone:()->Unit) {
    val p=LocalTometoPalette.current
    val profile=hub.profiles[slot]
    val custom=slot=="Custom"
    var name by remember(slot) {mutableStateOf(profile?.name ?: if(custom) "" else slot)}
    var base by remember(slot) {mutableStateOf(services[slot] ?: profile?.base.orEmpty())}
    var key by remember(slot) {mutableStateOf(profile?.key.orEmpty())}
    var model by remember(slot) {mutableStateOf(profile?.model.orEmpty())}
    val valid=runCatching { hub.endpoint(base) }.isSuccess
    Text("Use your own API access. Keys stay in memory for this session. The provider may charge for requests.",
        style=MaterialTheme.typography.bodyMedium,color=p.textSecondary)
    @Composable fun field(label:String,value:String,secret:Boolean=false,locked:Boolean=false,change:(String)->Unit) {
        OutlinedTextField(value,change,label={Text(label)},singleLine=true,readOnly=locked,
            shape=RoundedCornerShape(17.dp),modifier=Modifier.fillMaxWidth().testTag("hub_"+label),
            keyboardOptions=KeyboardOptions(keyboardType=if(secret) KeyboardType.Password else KeyboardType.Text),
            visualTransformation=if(secret) PasswordVisualTransformation() else VisualTransformation.None)
    }
    field("Provider Name",name,locked=!custom) {name=it.take(48)}
    field("Base URL",base,locked=!custom){
        if (custom && it != base) key = ""
        base=it.take(350)
    }
    if(!valid && base.isNotBlank()) Text("Enter a valid HTTPS API base URL.",color=p.text15)
    field("API Key",key,secret=true){key=it.trim().take(4096)}
    field("Model Name",model){model=it.trim().take(128)}
    Button(onClick={
        hub.profiles[slot]=MusicAI.Provider(name.trim(),base.trim(),model,key)
        hub.active=slot
        onDone()
    },enabled=valid && name.isNotBlank() && key.isNotBlank() && model.isNotBlank(),
        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("save_provider")) {Text("Use for this session")}
    if(profile!=null) TextButton(onClick={hub.forget(slot);onDone()}){Text("Forget credentials")}
}

@Composable
fun MusicPrompt(hub:MusicAI,configure:()->Unit,result:(String)->Unit) {
    val p=LocalTometoPalette.current
    val scope=rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val provider=hub.profiles[hub.active]
    if(provider==null) {
        Text("Find a song by mood or a line you remember.",style=MaterialTheme.typography.titleMedium,color=p.text15)
        TextButton(onClick=configure) { Text("Set up Multi-AI Hub") }
        return
    }
    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items(hub.profiles.keys.toList()) { key ->
            FilterChip(hub.active==key,{if(!busy)hub.active=key},label={Text(hub.profiles[key]?.name.orEmpty())})
        }
    }
    OutlinedTextField(prompt,{prompt=it.take(500)},placeholder={Text("A slow Bengali song for a rainy evening")},
        maxLines=3,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth())
    Text("Send this request to "+hub.endpoint(provider.base).host+". Your music library stays on this phone.",
        color=p.textSecondary,style=MaterialTheme.typography.bodySmall)
    if(error) Text("Couldn’t find a song. Check your connection, model and key.",color=p.text15)
    Button(onClick={
        busy=true
        error=false
        scope.launch {
            try {
                val suggestion=withContext(Dispatchers.IO) {hub.suggest(provider,prompt)}
                result(suggestion)
            } catch(cancelled:CancellationException) { throw cancelled }
            catch(_:Exception) {error=true}
            finally {busy=false}
        }
    },enabled=!busy && prompt.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
        Text(if(busy)"Searching…" else "Ask "+provider.name)
    }
}
