package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.*
import androidx.room.withTransaction
import com.example.sources.YouTubeAudio
import com.example.ui.components.MusicAI
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import java.security.*
import javax.crypto.*
import javax.crypto.spec.*

private const val ROOT = "https://jkexkyalmdoyyfrfebho.supabase.co"
private const val PUBLIC = "sb_publishable_cH5MjY0qkKe9EjNCj7WPtA__Ohk3CfE"
private const val CALLBACK = "com.tometo.music://login"
private fun randomBytes(n:Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }
private fun url64(bytes:ByteArray) = Base64.encodeToString(bytes,Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)

internal fun protectKey(uid:String, pass:String, value:String, restore:Boolean):String {
    require(pass.length >= 12)
    val raw = if (restore) {
        require(value.startsWith("v1."))
        Base64.decode(value.drop(3),Base64.NO_WRAP).also { require(it.size in 45..3072) }
    } else randomBytes(28)
    val spec = PBEKeySpec(pass.toCharArray(),raw.copyOfRange(0,16),600000,256)
    val key = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(if(restore) Cipher.DECRYPT_MODE else Cipher.ENCRYPT_MODE,
        SecretKeySpec(key,"AES"),GCMParameterSpec(128,raw.copyOfRange(16,28)))
    key.fill(0)
    cipher.updateAAD(uid.toByteArray())
    return if(restore) String(cipher.doFinal(raw.copyOfRange(28,raw.size)),Charsets.UTF_8)
        else "v1."+Base64.encodeToString(raw+cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)
}

internal suspend fun MusicDatabase.snapshot():JSONObject = withTransaction {
    val dao=musicDao()
    val songs=dao.cloudSongs().filter { it.trackId.startsWith("yt_") &&
        YouTubeAudio.idForMedia(it.uriString)==it.trackId.drop(3) }.associateBy { it.trackId }
    val likes=dao.cloudLikes().filter { it in songs }.sorted()
    val history=dao.cloudHistory().filter { it.trackId in songs }
    val refs=(likes+history.map { it.trackId }).toMutableSet()
    val lists=JSONArray()
    val entries=dao.cloudEntries().groupBy { it.playlistId }
    for(list in dao.cloudLists()) {
        val ids=entries[list.id].orEmpty().map { it.trackId }.filter { it in songs }
        if(ids.isEmpty()) continue
        refs.addAll(ids)
        lists.put(JSONArray().put(list.name).put(JSONArray(ids)))
    }
    val catalog=JSONArray()
    refs.sorted().forEach { id ->
        val t=songs.getValue(id)
        catalog.put(JSONArray().put(id).put(t.title.take(250)).put(t.artist.take(160)).put(t.durationMs))
    }
    val recent=JSONArray()
    history.forEach { recent.put(JSONArray().put(it.trackId).put(it.playedAt).put(it.playCount).put(it.lastPositionMs)) }
    JSONObject().put("songs",catalog).put("likes",JSONArray(likes)).put("lists",lists).put("history",recent)
}

internal suspend fun MusicDatabase.mergeLibrary(doc:JSONObject) = withTransaction {
    val dao=musicDao()
    val allowed=mutableSetOf<String>()
    val songs=doc.getJSONArray("songs")
    for(i in 0 until songs.length()) {
        val t=songs.getJSONArray(i)
        val id=t.getString(0)
        require(id.matches(Regex("yt_[a-zA-Z0-9_-]{11}")))
        val track=YouTubeAudio.track(id.drop(3),t.getString(1),t.getString(2),t.getLong(3))
        dao.insertImportedTrack(ImportedTrackEntity(id,track.title,track.artist,track.album,track.durationMs,track.uriString))
        allowed.add(id)
    }
    fun ids(array:JSONArray)=(0 until array.length()).map { array.getString(it) }.filter { it in allowed }
    ids(doc.getJSONArray("likes")).forEach { dao.addFavorite(FavoriteTrackEntity(it)) }
    val recent=doc.getJSONArray("history")
    for(i in 0 until minOf(200,recent.length())) {
        val row=recent.getJSONArray(i)
        val id=row.getString(0)
        if(id in allowed && (dao.getHistoryEntry(id)?.playedAt ?: 0L)<row.getLong(1))
            dao.upsertHistory(PlayHistoryEntity(id,row.getLong(1),row.getInt(2),row.getLong(3)))
    }
    val lists=doc.getJSONArray("lists")
    for(i in 0 until lists.length()) {
        val list=lists.getJSONArray(i)
        val name=list.getString(0).take(200)
        val index=dao.cloudLists().firstOrNull { it.name==name }?.id
            ?: dao.insertPlaylist(PlaylistEntity(name=name))
        ids(list.getJSONArray(1)).forEach { dao.addTrackToPlaylist(PlaylistTrackEntity(index,it)) }
    }
}

class CloudAccount(private val app:Context,private val db:MusicDatabase,
    private val scope:CoroutineScope,private val privateMode:StateFlow<Boolean>) {
    private val prefs=app.getSharedPreferences("gemini_secret",0)
    private val client=OkHttpClient.Builder().followRedirects(false).callTimeout(25,java.util.concurrent.TimeUnit.SECONDS).build()
    private val lock=Mutex()
    private var access=""
    private var uid=prefs.getString("uid","").orEmpty()
    private var expiry=0L
    var email by mutableStateOf(prefs.getString("email","").orEmpty())
        private set
    var status by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    private suspend fun request(path:String, body:JSONObject?=null, verb:String=if(body==null) "GET" else "POST"):String =
        withContext(Dispatchers.IO) {
            val req=Request.Builder().url(ROOT+path).header("apikey",PUBLIC)
                .header("Prefer",if(path=="/rest/v1/key_backups" && verb=="POST")
                    "return=representation,resolution=merge-duplicates" else "return=representation")
                .method(verb,body?.toString()?.toRequestBody("application/json".toMediaType()))
            if(path.startsWith("/rest/")) req.header("Authorization","Bearer "+access)
            client.newCall(req.build()).execute().use {
                if(it.code==401) error("auth")
                if(!it.isSuccessful) error("cloud")
                it.body?.string().orEmpty()
            }
        }

    private fun runCloud(block:suspend ()->Unit) {
        if(busy) return
        scope.launch {
            lock.withLock {
                busy=true
                try { block() }
                catch(e:CancellationException){ throw e }
                catch(e:Exception){ status=when(e.message) {
                    "auth" -> "Session expired. Sign in again."
                    "conflict" -> "Cloud changed on another device. Merge to continue."
                    "account" -> "This local library is linked to another Google account."
                    "unlock" -> "Check your recovery passphrase and backup."
                    else -> "Cloud unavailable. Local library is safe. Retry later."
                } }
                finally { busy=false }
            }
        }
    }
    fun login() {
        runCloud {
            val settings=JSONObject(request("/auth/v1/settings"))
            if(settings.optJSONObject("external")?.optBoolean("google")!=true) {
                status="Google sign-in is not enabled on this project yet."
                return@runCloud
            }
            val verifier=url64(randomBytes(48))
            val challenge=url64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
            prefs.edit().putString("pkce",verifier).putLong("started",System.currentTimeMillis()).apply()
            val uri=Uri.parse(ROOT+"/auth/v1/authorize").buildUpon().appendQueryParameter("provider","google")
                .appendQueryParameter("redirect_to",CALLBACK).appendQueryParameter("code_challenge",challenge)
                .appendQueryParameter("code_challenge_method","s256").build()
            app.startActivity(Intent(Intent.ACTION_VIEW,uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            status="Finish signing in with Google."
        }
    }
    fun finishLogin(uri:Uri) {
        if(uri.scheme!="com.tometo.music" || uri.host!="login" || uid.isNotEmpty()) return
        val verifier=prefs.getString("pkce",null) ?: return
        if(System.currentTimeMillis()-prefs.getLong("started",0) !in 0L..600000L) return
        if (!uri.isHierarchical) return
        val code=uri.getQueryParameter("code")?.takeIf { it.length in 1..2048 } ?: return
        runCloud {
            prefs.edit().remove("pkce").apply()
            session("pkce",JSONObject().put("auth_code",code).put("code_verifier",verifier))
            sync()
        }
    }
    private suspend fun session(type:String,body:JSONObject) {
        val result=JSONObject(request("/auth/v1/token?grant_type="+type,body))
        val user=result.getJSONObject("user")
        val id=java.util.UUID.fromString(user.getString("id")).toString()
        check(prefs.getString("owner",id)==id) { "account" }
        val token=MusicAI.sealSession(result.getString("refresh_token"))
        val address=user.getString("email")
        check(prefs.edit().putString("owner",id).putString("uid",id).putString("email",address)
            .putString("refresh",token).commit())
        uid=id
        email=address
        access=result.getString("access_token")
        expiry=System.currentTimeMillis()+result.getLong("expires_in")*1000-60000
    }
    private suspend fun authorize() {
        check(uid.isNotBlank()) { "auth" }
        if(expiry<=System.currentTimeMillis()) session("refresh_token",JSONObject()
            .put("refresh_token",MusicAI.openSession(prefs.getString("refresh","").orEmpty())))
    }
    fun logout(hub:MusicAI) {
        if(busy) return
        prefs.edit().remove("uid").remove("refresh").remove("email").remove("pkce").apply()
        uid=""; email=""; access=""; expiry=0L
        hub.forget()
        status="Signed out. Local music stays on this phone."
    }
    fun manual(merge:Boolean=false)=runCloud { sync(merge) }
    private suspend fun sync(merge:Boolean=false) {
        if(uid.isEmpty() || privateMode.value) { status="Sync paused"; return }
        authorize()
        val path="/rest/v1/youtube_sync"
        val seen=prefs.getLong("revision",-1)
        val remote=JSONArray(request(path+"?select=revision")).optJSONObject(0)
        val rev=remote?.getLong("revision") ?: 0L
        if(privateMode.value) return
        if(remote!=null && rev!=seen) {
            check(seen<0 || merge) { "conflict" }
            val payload=JSONArray(request(path+"?select=library&revision=eq."+rev)).optJSONObject(0)
                ?: error("conflict")
            db.mergeLibrary(payload.getJSONObject("library"))
        }
        val doc=db.snapshot()
        val hash=url64(MessageDigest.getInstance("SHA-256").digest(doc.toString().toByteArray()))
        if(privateMode.value) return
        if(seen!=rev || prefs.getString("digest","")!=hash) {
            val body=JSONObject().put("user_id",uid).put("revision",rev+1).put("library",doc)
            val response=if(remote==null) request(path+"?select=revision",body)
                else request(path+"?select=revision&revision=eq."+rev,body,"PATCH")
            check(JSONArray(response).length()==1) { "conflict" }
            prefs.edit().putLong("revision",rev+1).putString("digest",hash).apply()
        }
        status="YouTube library synced"
    }
    fun keyBackup(hub:MusicAI,pass:String,mode:String)=runCloud {
        authorize()
        val path="/rest/v1/key_backups"
        when(mode) {
            "Delete" -> request(path+"?user_id=eq."+uid,null,"DELETE")
            "Back up" -> {
                val key=hub.key
                require(key.isNotBlank())
                val sealed=withContext(Dispatchers.Default) { protectKey(uid,pass,key,false) }
                request(path,JSONObject().put("user_id",uid).put("sealed_key",sealed))
            }
            "Restore" -> {
                val value=JSONArray(request(path+"?select=sealed_key")).optJSONObject(0)?.getString("sealed_key") ?: error("unlock")
                val key=withContext(Dispatchers.Default) { runCatching { protectKey(uid,pass,value,true) }.getOrElse { error("unlock") } }
                hub.save(key)
            }
        }
        status=when(mode) { "Delete" -> "Cloud key removed"; "Back up" -> "Encrypted key backed up"; else -> "Key restored" }
    }
    init {
        scope.launch {
            while(isActive) {
                if(uid.isNotEmpty() && !privateMode.value && !busy && com.example.ui.components.hasConnection(app)) manual()
                delay(300000)
            }
        }
    }
}
