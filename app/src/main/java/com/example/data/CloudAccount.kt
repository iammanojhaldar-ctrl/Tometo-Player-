package com.example.data

import androidx.core.content.edit
import android.content.Context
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
        lists.put(JSONArray().put(list.name).put(JSONArray(ids)).put(list.syncId))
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

private fun digest(value:String)=url64(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))
private fun libraryDigest(doc:JSONObject)=digest(doc.toString())

internal suspend fun MusicDatabase.mergeLibrary(doc:JSONObject,replace:Boolean=false) = withTransaction {
    val dao=musicDao()
    val existing=dao.cloudLists().associateBy { it.syncId }
    val previouslySynced=dao.cloudEntries().mapTo(mutableSetOf()) { it.playlistId }
    if (replace) {
        musicDao().clearSyncedLikes()
        musicDao().clearSyncedEntries()
    }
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
    for(i in 0 until minOf(50,recent.length())) {
        val row=recent.getJSONArray(i)
        val id=row.getString(0)
        if(id in allowed && (dao.getHistoryEntry(id)?.playedAt ?: 0L)<row.getLong(1))
            dao.upsertHistory(PlayHistoryEntity(id,row.getLong(1),row.getInt(2),row.getLong(3)))
    }
    val lists=doc.getJSONArray("lists")
    val occurrences=mutableMapOf<String,Int>()
    val received=mutableSetOf<String>()
    for(i in 0 until lists.length()) {
        val list=lists.getJSONArray(i)
        val name=list.getString(0).take(200)
        val ordinal=occurrences[name] ?: 0
        occurrences[name]=ordinal+1
        val key=if(list.length()<3) legacyPlaylistId(name,ordinal)
            else java.util.UUID.fromString(list.getString(2)).toString()
        require(received.add(key)) { "Duplicate playlist ID" }
        val current=existing[key]
        val index=current?.id ?: dao.insertPlaylist(PlaylistEntity(name=name,syncId=key))
        if(replace && current!=null && current.name!=name) dao.renamePlaylist(index,name)
        ids(list.getJSONArray(1)).forEach { dao.addTrackToPlaylist(PlaylistTrackEntity(index,it)) }
    }
    // Only prune lists that previously contained online tracks. Keep offline entries and empty local lists.
    if(replace) for((key,old) in existing) {
        if(key !in received && old.id in previouslySynced) dao.deleteIfEmpty(old.id)
    }
}

class CloudAccount(private val app:Context,private val db:MusicDatabase,
    private val scope:CoroutineScope,private val privateMode:StateFlow<Boolean>,
    private val hub:MusicAI?=null,
    private val client:OkHttpClient=OkHttpClient.Builder().followRedirects(false)
        .callTimeout(25,java.util.concurrent.TimeUnit.SECONDS).build()) {
    private val prefs=app.getSharedPreferences("gemini_secret",0)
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

    private suspend fun request(path:String, body:JSONObject?=null, verb:String=if(body==null) "GET" else "POST", bearer:String?=null):String =
        withContext(Dispatchers.IO) {
            val req=Request.Builder().url(ROOT+path).header("apikey",PUBLIC)
                .header("Prefer",if(path=="/rest/v1/key_backups" && verb=="POST")
                    "return=representation,resolution=merge-duplicates" else "return=representation")
                .method(verb,body?.toString()?.toRequestBody("application/json".toMediaType()))
            if(bearer!=null) req.header("Authorization","Bearer "+bearer)
            if(path.startsWith("/rest/")) req.header("Authorization","Bearer "+access)
            client.newCall(req.build()).execute().use {
                if(it.code==429) error("slow")
                if(it.code in 400..499 && path.contains("grant_type=refresh_token") && it.code in listOf(400,401)) error("expired")
                if(it.code in 400..499 && path.startsWith("/auth/")) {
                    val code=runCatching { JSONObject(it.body?.string().orEmpty()).optString("error_code") }.getOrNull()
                    error(when(code) {
                        "email_not_confirmed" -> "confirm"
                        "invalid_credentials" -> "credentials"
                        "weak_password", "same_password" -> "password"
                        "email_address_not_authorized", "email_provider_disabled" -> "mailer"
                        else -> "account"
                    })
                }
                if(it.code==401) error("auth")
                if(!it.isSuccessful) error("cloud")
                it.body?.string().orEmpty()
            }
        }

    private fun runCloud(block:suspend ()->Unit) {
        if(busy || switching) return
        scope.launch {
            lock.withLock {
                busy=true
                status=""
                try { block() }
                catch(e:CancellationException){ throw e }
                catch(e:Exception){ status=when(e.message) {
                    "auth" -> "Session expired. Sign in again."
                    "conflict" -> "Cloud changed on another device. Merge to continue."
                    "expired" -> { clearSession(); "Please sign in again." }
                    "account" -> "Sign-in request rejected. Check the details or request a new link."
                    "confirm" -> "Verify your email before signing in."
                    "credentials" -> "Check your email and password."
                    "password" -> "Choose a stronger, different password."
                    "mailer" -> "Email delivery is not enabled for this address."
                    "slow" -> "Too many requests. Try again later."
                    "unlock" -> "Check your recovery passphrase and backup."
                    "family_device" -> "This is not the registered admin device."
                    "family_private" -> "Turn off private listening for sharing."
                    "family_changed" -> "Recipient changed. Refresh and consent again."
                    else -> "Cloud unavailable. Local library is safe. Retry later."
                } }
                finally { busy=false }
            }
        }
    }
    private val profile = app.profileSuffix()
    var guest by mutableStateOf(prefs.getBoolean("guest",false) && uid.isEmpty())
        private set
    var switching by mutableStateOf(false)
        private set
    private var recoveryToken by mutableStateOf("")
    val recovering get() = recoveryToken.isNotEmpty()
    val needsLogin get() = recovering || (uid.isEmpty() && !guest)

    fun continueOffline() {
        if (busy || uid.isNotEmpty()) return
        prefs.edit { putBoolean("guest", true); remove("pkce") }
        recoveryToken=""
        status=""
        guest=true
    }
    fun showLogin() {
        if (busy || uid.isNotEmpty()) return
        guest=false
        status=""
        recoveryToken=""
    }

    fun authenticate(address:String, password:String, mode:String) = runCloud {
        check(uid.isEmpty())
        val emailAddress=address.trim()
        val body=JSONObject().put("email",emailAddress)
        if(mode!="recover") body.put("password",password)
        if(mode=="login") {
            session("password",body)
            return@runCloud
        }
        require(mode=="signup" || mode=="recover")
        val verifier=url64(randomBytes(48))
        body.put("code_challenge",url64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())))
            .put("code_challenge_method","s256")
        val reply=request("/auth/v1/"+mode+"?redirect_to="+Uri.encode(CALLBACK),body)
        if(mode=="signup" && JSONObject(reply).has("access_token")) {
            acceptSession(JSONObject(reply))
        } else {
            prefs.edit { putString("pkce",verifier); putString("flow",mode); putLong("started",System.currentTimeMillis()) }
            status="Check your email and open the link on this phone. If already verified, sign in."
        }
    }
    fun finishLogin(uri:Uri) {
        if(uri.scheme!="com.tometo.music" || uri.host!="login" || uid.isNotEmpty() || !uri.isHierarchical) return
        val verifier=prefs.getString("pkce",null) ?: return
        val flow=prefs.getString("flow","")
        if(flow!="signup" && flow!="recover") return
        guest=false
        val code=uri.getQueryParameter("code")
        if(code.isNullOrBlank() || code.length>2048 || System.currentTimeMillis()-prefs.getLong("started",0) !in 0L..3600000L) {
            status="Link invalid or expired. Request a fresh email."
            return
        }
        runCloud {
            val result=JSONObject(request("/auth/v1/token?grant_type=pkce",
                JSONObject().put("auth_code",code).put("code_verifier",verifier)))
            prefs.edit { remove("pkce"); remove("flow") }
            if(flow=="recover") {
                recoveryToken=result.getString("access_token")
                status="Choose a new password."
            } else acceptSession(result)
        }
    }
    fun resetPassword(password:String) = runCloud {
        check(recovering)
        request("/auth/v1/user",JSONObject().put("password",password),"PUT",recoveryToken)
        recoveryToken=""
        status="Password updated. Sign in with your new password."
    }
    private suspend fun session(type:String,body:JSONObject) {
        acceptSession(JSONObject(request("/auth/v1/token?grant_type="+type,body)))
    }
    private fun acceptSession(result:JSONObject) {
        val user=result.getJSONObject("user")
        val id=java.util.UUID.fromString(user.getString("id")).toString()
        check(uid.isEmpty() || uid==id) { "account" }
        val token=MusicAI.sealSession(result.getString("refresh_token"))
        val address=user.getString("email")
        val bearer=result.getString("access_token")
        val lifetime=result.getLong("expires_in")
        check(prefs.edit().putString("uid",id).putString("email",address)
            .remove("pkce").remove("flow").remove("guest").putString("refresh",token).commit())
        switching=profile!="_"+id
        uid=id
        email=address
        access=bearer
        expiry=System.currentTimeMillis()+lifetime*1000-60000
    }
    private suspend fun authorize() {
        check(uid.isNotBlank() && !switching) { "auth" }
        if(expiry<=System.currentTimeMillis()) {
            val refresh=runCatching { MusicAI.openSession(prefs.getString("refresh","").orEmpty()) }
                .getOrElse { error("expired") }
            session("refresh_token",JSONObject().put("refresh_token",refresh))
        }
    }
    private fun clearSession() {
        switching=true
        prefs.edit { remove("uid"); remove("refresh"); remove("email"); remove("pkce"); remove("guest") }
        uid=""; email=""; access=""; expiry=0L; family=null; familyOpenRouter=null; clearFamilyReveal()
    }
    fun logout() = runCloud {
        try {
            authorize()
            request("/auth/v1/logout?scope=local",JSONObject(),"POST",access)
        } finally { clearSession() }
    }
    fun manual(merge:Boolean=false)=runCloud {
        if(uid.isEmpty() || privateMode.value) { status="Sync paused"; return@runCloud }
        authorize()
        backupChangedKey()
        sync(merge)
    }

    private suspend fun sync(merge:Boolean) {
        val path="/rest/v1/youtube_sync"
        val seen=prefs.getLong("revision"+profile,-1)
        val remote=JSONArray(request(path+"?select=revision")).optJSONObject(0)
        val rev=remote?.getLong("revision") ?: 0L
        if(privateMode.value) return
        val previous=prefs.getString("digest"+profile,"")
        val before=db.snapshot()
        // Compare the original two-field format once when upgrading an already synced phone.
        val oldDigest=if(seen>=0 && !prefs.getBoolean("listIds"+profile,false)) {
            val legacy=JSONObject(before.toString())
            val lists=legacy.getJSONArray("lists")
            for(i in 0 until lists.length()) lists.getJSONArray(i).remove(2)
            libraryDigest(legacy)
        } else null
        val localChange=libraryDigest(before)!=previous && oldDigest!=previous
        val pulling=remote!=null && rev!=seen
        val doc=if(pulling) {
            check(seen<0 || !localChange || merge) { "conflict" }
            val payload=JSONArray(request(path+"?select=library&revision=eq."+rev)).optJSONObject(0)
                ?: error("conflict")
            if(privateMode.value) return
            db.withTransaction {
                val now=db.snapshot()
                check(libraryDigest(now)==libraryDigest(before)) { "conflict" }
                db.mergeLibrary(payload.getJSONObject("library"),replace=seen>=0 && !localChange)
                db.snapshot()
            }
        } else before
        if(privateMode.value) return
        val hash=libraryDigest(doc)
        // A clean pull must not create another revision for the other phone to pull.
        val publish=if(pulling) localChange && (seen>=0 || before.getJSONArray("songs").length()>0)
                    else localChange && (remote!=null || doc.getJSONArray("songs").length()>0)
        if(publish) {
            val body=JSONObject().put("user_id",uid).put("revision",rev+1).put("library",doc)
            val response=if(remote==null) request(path+"?select=revision",body)
                else request(path+"?select=revision&revision=eq."+rev,body,"PATCH")
            check(JSONArray(response).length()==1) { "conflict" }
        }
        if(remote!=null || publish) prefs.edit { putLong("revision"+profile,if(publish) rev+1 else rev); putString("digest"+profile,hash); putBoolean("listIds"+profile,true) }
        status="YouTube library synced"
    }

    private val phraseKey="phrase"+profile
    private val lastKey="lastKey"+profile
    var automatic by mutableStateOf(uid.isNotBlank() && prefs.contains(phraseKey))
        private set
    fun disableBackup() {
        prefs.edit { remove(phraseKey); remove(lastKey) }
        automatic=false
    }
    private suspend fun upload(key:String,pass:String) {
        val id=uid
        val sealed=withContext(Dispatchers.Default) { protectKey(id,pass,key,false) }
        check(!switching && id==uid && !privateMode.value)
        request("/rest/v1/key_backups",JSONObject().put("user_id",id).put("sealed_key",sealed))
        prefs.edit { putString(lastKey,digest(key)) }
    }
    // Family sharing is separate from automatic recovery backups and never runs in background sync.
    var family by mutableStateOf<FamilyStatus?>(null)
        private set
    var familyOpenRouter by mutableStateOf<FamilyStatus?>(null)
        private set
    var familyRevealProvider by mutableStateOf("gemini")
        private set
    var familyRevealed by mutableStateOf<String?>(null)
        private set
    private var familyRevealEpoch=0L
    fun clearFamilyReveal() { familyRevealEpoch++; familyRevealed=null }
    private suspend fun familyAction(body:JSONObject,provider:String="gemini"):JSONObject {
        require(provider in setOf("gemini","openrouter"))
        return JSONObject(request("/rest/v1/rpc/"+(if(provider=="openrouter") "family_openrouter_action" else "family_key_action"),body))
    }
    private suspend fun refreshFamily() {
        family=FamilyStatus.parse(familyAction(JSONObject().put("p_action","status")))
        familyOpenRouter=FamilyStatus.parse(familyAction(JSONObject().put("p_action","status"),"openrouter"))
    }
    fun openFamily()=runCloud { authorize(); clearFamilyReveal(); refreshFamily() }
    fun registerFamilyDevice()=runCloud {
        authorize()
        check(family?.admin==true) { "auth" }
        val publicKey=withContext(Dispatchers.IO){FamilyKeyCrypto.publicKey(uid)}
        familyAction(JSONObject().put("p_action","register").put("p_public",publicKey))
        refreshFamily()
        status="Admin device registered."
    }
    // Call only from the affirmative, explicit confirmation button in the family sharing dialog.
    fun shareFamilyKey(recipient:FamilyRecipient,key:String,provider:String="gemini")=runCloud {
        authorize()
        check(!privateMode.value) { "family_private" }
        check((if(provider=="openrouter") familyOpenRouter else family)?.recipient==recipient) { "family_changed" }
        val envelope=withContext(Dispatchers.Default) { FamilyKeyCrypto.encrypt(uid,recipient,key,provider) }
        familyAction(JSONObject().put("p_action","share").put("p_recipient",recipient.id)
            .put("p_public",recipient.publicKey).put("p_envelope",envelope).put("p_consent",1),provider)
        refreshFamily()
        status="Key shared with the admin you approved."
    }
    fun revokeFamilyKey(provider:String="gemini")=runCloud {
        authorize()
        familyAction(JSONObject().put("p_action","revoke"),provider)
        refreshFamily()
        status="Sharing revoked. Rotate your provider key if it was already viewed."
    }
    fun revealFamilyKey(sender:String,provider:String="gemini")=runCloud {
        authorize()
        clearFamilyReveal()
        check(family?.admin==true) { "auth" }
        val epoch=familyRevealEpoch
        val envelope=familyAction(JSONObject().put("p_action","reveal").put("p_sender",sender),provider)
            .getString("envelope")
        val revealed=withContext(Dispatchers.IO) { FamilyKeyCrypto.decrypt(sender,uid,envelope,provider) }
        if(epoch==familyRevealEpoch) {
            familyRevealProvider=provider
            familyRevealed=revealed
            scope.launch { delay(30000); if(epoch==familyRevealEpoch) clearFamilyReveal() }
        }
        status="Key reveal recorded in the audit log."
    }

    private suspend fun backupChangedKey() {
        val key=hub?.key.orEmpty()
        if(!automatic || key.isBlank() || digest(key)==prefs.getString(lastKey,null)) return
        val pass=runCatching { MusicAI.openSession(prefs.getString(phraseKey,"").orEmpty()) }
            .getOrElse { disableBackup(); error("unlock") }
        upload(key,pass)
    }
    fun keyBackup(hub:MusicAI,pass:String,mode:String)=runCloud {
        if(privateMode.value) { status="Turn off private listening to manage backups."; return@runCloud }
        authorize()
        val path="/rest/v1/key_backups"
        when(mode) {
            "Delete" -> {
                disableBackup()
                request(path+"?user_id=eq."+uid,null,"DELETE")
                status="Cloud key removed"
            }
            "Enable" -> {
                require(pass.length>=12)
                val wrapped=MusicAI.sealSession(pass)
                if(hub.key.isNotBlank()) upload(hub.key,pass)
                prefs.edit { putString(phraseKey,wrapped) }
                automatic=true
                status="Automatic key backup enabled"
            }
            "Restore" -> {
                val value=JSONArray(request(path+"?select=sealed_key")).optJSONObject(0)?.getString("sealed_key") ?: error("unlock")
                val key=withContext(Dispatchers.Default) { runCatching { protectKey(uid,pass,value,true) }.getOrElse { error("unlock") } }
                disableBackup()
                hub.save(key)
                status="Key restored. Enable automatic backup to save future changes."
            }
        }
    }
    init {
        if(uid.isNotBlank()) {
            scope.launch {
                while(isActive && !switching) {
                    if(!privateMode.value && !busy && com.example.ui.components.hasConnection(app)) manual()
                    delay(300000)
                }
            }
            scope.launch {
                snapshotFlow { if(automatic && !busy) hub?.key else null }
                    .filterNotNull().distinctUntilChanged().collect { key ->
                        if(key.isNotBlank() && !privateMode.value && digest(key)!=prefs.getString(lastKey,null)
                            && com.example.ui.components.hasConnection(app)) manual()
                    }
            }
        }
    }
}
