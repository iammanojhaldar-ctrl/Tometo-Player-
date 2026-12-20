package com.example.ai

import android.annotation.SuppressLint
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.util.Base64
import com.example.ui.components.GeminiApi
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.*
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface VoiceSessionState {
    data object Idle : VoiceSessionState
    data object Connecting : VoiceSessionState
    data class Active(val isMuted: Boolean = false, val lastAction: String = "Listening...") : VoiceSessionState
    data class Error(val message: String) : VoiceSessionState
}

data class VoiceEventLog(val id: Long = System.currentTimeMillis(), val title: String, val detail: String)

interface VoiceDjActionBridge {
    fun getLibrarySummary(): JsonObject
    suspend fun playTrackByQuery(query: String): JsonObject
    fun assist(command: String): JsonObject
    fun controlPlayback(action: String): JsonObject
    fun setSleepTimer(minutes: Int): JsonObject
    fun setThemePalette(paletteId: String): JsonObject
}

internal fun liveSetup(model: String, nowPlayingContext: String = ""): String {
    require(model.matches(Regex("models/[a-zA-Z0-9._-]+")))
    fun tool(name: String, description: String, arg: String? = null, type: String = "STRING"): JSONObject {
        val schema = JSONObject().put("type", "OBJECT").put("properties", JSONObject())
        if (arg != null) {
            schema.getJSONObject("properties").put(arg, JSONObject().put("type", type))
            schema.put("required", JSONArray().put(arg))
        }
        return JSONObject().put("name", name).put("description", description).put("parameters", schema)
    }
    val functions = JSONArray()
        .put(tool("getNowPlayingAndLibrary", "Read the currently playing or paused track, playback status, and available music in the library"))
        .put(tool("playTrack", "Play by exact song and artist, including online music.", "query"))
        .put(tool("assistant", "For controls and help. Use help to inspect live diagnostics. Commands: " + COMMANDS, "command"))
        .put(tool("controlPlayback", "pause, resume, next, previous, shuffle_on or shuffle_off", "action"))
        .put(tool("setSleepTimer", "Set minutes until music stops; 0 cancels", "minutes", "INTEGER"))
        .put(tool("switchColorTheme", "Choose night_cyan_dark, mint_forest_light or system_auto", "paletteId"))
    val liveContextNote = if (nowPlayingContext.isNotBlank()) " Current player snapshot: $nowPlayingContext" else ""
    return JSONObject().put("setup", JSONObject()
        .put("model", model)
        .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO")))
        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text",
            "You are Tometo. Only help with music, control and troubleshooting of this app. Speak in the user's language. Always call getNowPlayingAndLibrary when asked what song is currently playing or about the library (note that playbackStatus paused_for_voice means that song was playing and is temporarily paused while Voice listens). Use playTrack for song requests, never just describe the song. Only say playing after status playing. For questions call assistant help first then explain the likely cause and numbered steps in simple language. Never expose keys. " + GUIDE + liveContextNote))))
        .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", functions))))
        .toString()
}

internal fun liveAudio(bytes: ByteArray, n: Int): String = JSONObject().put("realtimeInput", JSONObject().put("audio",
    JSONObject().put("mimeType", "audio/pcm;rate=16000").put("data", Base64.encodeToString(bytes, 0, n, Base64.NO_WRAP)))).toString()

class VoiceDjManager(private val scope: CoroutineScope, private val bridge: VoiceDjActionBridge) {
    private val _sessionState = MutableStateFlow<VoiceSessionState>(VoiceSessionState.Idle)
    val sessionState = _sessionState.asStateFlow()
    private val _eventLogs = MutableStateFlow<List<VoiceEventLog>>(emptyList())
    val eventLogs = _eventLogs.asStateFlow()
    private var job: Job? = null
    private val client = GeminiApi.http.newBuilder().callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build()

    private fun fail(message: String) {
        _sessionState.value = VoiceSessionState.Error(message)
        _eventLogs.value = listOf(VoiceEventLog(title = "Gemini", detail = message))
    }

    fun startSession(key: String) {
        if (job?.isActive == true) return
        if (key.isBlank()) { fail("Add a Google AI Studio key in Settings."); return }
        _sessionState.value = VoiceSessionState.Connecting
        _eventLogs.value = emptyList()
        job = scope.launch {
            try { connect(key) }
            catch (e: TimeoutCancellationException) { fail("Gemini did not finish connecting. Try again.") }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val message = e.message.orEmpty()
                fail(when {
                    message == "Live session ended" -> "Live session ended. Tap retry to reconnect."
                    message == "HTTP 0" || e is java.io.IOException -> "Network interrupted. Check your connection and retry."
                    e is SecurityException -> "Microphone access denied. Allow it in App settings."
                    message.contains("HTTP 401") || message.contains("HTTP 403") -> "Google rejected this API key or Live access."
                    message.contains("HTTP 429") -> "Gemini quota reached. Try again later."
                    message == "No Live model" -> "No Gemini Live model is available for this key."
                    else -> "Gemini Live could not connect. Check your key, microphone, quota and internet."
                })
            }
        }
    }

    fun stopSession() {
        job?.cancel()
        job = null
        _sessionState.value = VoiceSessionState.Idle
    }

    private fun buildNowPlayingSnapshot(): String {
        val summary = runCatching { bridge.getLibrarySummary() }.getOrNull() ?: return ""
        val currentTrack = summary["currentTrack"]?.jsonPrimitive?.content ?: return ""
        val status = summary["playbackStatus"]?.jsonPrimitive?.content.orEmpty()
        val pos = summary["position"]?.jsonPrimitive?.content
        val dur = summary["duration"]?.jsonPrimitive?.content
        val timeInfo = if (!pos.isNullOrBlank() && !dur.isNullOrBlank()) " ($pos / $dur)" else ""
        return "track=$currentTrack, status=$status$timeInfo."
    }

    @SuppressLint("MissingPermission")
    private suspend fun connect(key: String) = coroutineScope {
        val model = withContext(Dispatchers.IO) {
            GeminiApi.selectLive(GeminiApi.models(key, "bidiGenerateContent")) ?: error("No Live model")
        }
        val initialSnapshot = buildNowPlayingSnapshot()
        val incoming = Channel<JSONObject>(64)
        val audio = Channel<ByteArray>(64)
        val request = Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .header("x-goog-api-key", key).build()
        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                ws.send(liveSetup(model, initialSnapshot))
            }
            override fun onMessage(ws: WebSocket, text: String) {
                runCatching { JSONObject(text) }.onSuccess { if (!incoming.trySend(it).isSuccess) ws.cancel() }
            }
            override fun onMessage(ws: WebSocket, bytes: ByteString) { onMessage(ws, bytes.utf8()) }
            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                incoming.close(IllegalStateException("HTTP ${response?.code ?: 0}"))
            }
            override fun onClosing(ws: WebSocket, code: Int, reason: String) { ws.close(1000, null); incoming.close(IllegalStateException("Live session ended")) }
            override fun onClosed(ws: WebSocket, code: Int, reason: String) { incoming.close(IllegalStateException("Live session ended")) }
        })
        var mic: AudioRecord? = null
        var speaker: AudioTrack? = null
        var echo: AcousticEchoCanceler? = null
        var readJob: Job? = null
        var writeJob: Job? = null
        try {
            withTimeout(20000) {
                while (true) {
                    val message = incoming.receive()
                    if (message.has("setupComplete")) break
                    if (message.has("error")) error("HTTP " + message.optJSONObject("error")?.optInt("code"))
                }
            }
            val inputMin = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val outputMin = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            check(inputMin > 0 && outputMin > 0)
            val record = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(inputMin * 2, 6400)).also { mic = it }
            val play = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(outputMin * 2, 9600)).setTransferMode(AudioTrack.MODE_STREAM).build().also { speaker = it }
            check(record.state == AudioRecord.STATE_INITIALIZED && play.state == AudioTrack.STATE_INITIALIZED)
            if (AcousticEchoCanceler.isAvailable()) echo = runCatching { AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true } }.getOrNull()
            play.play()
            record.startRecording()
            _sessionState.value = VoiceSessionState.Active(lastAction = "Listening with Tometo")
            readJob = launch(Dispatchers.IO) {
                val bytes = ByteArray(1280)
                while (isActive) {
                    val n = record.read(bytes, 0, bytes.size)
                    if (LiveService.muted && n > 0) {
                        LiveService.inputLevel.value = 0f
                        continue
                    }
                    if (n > 0 && LiveService.inputLevel.subscriptionCount.value > 0) {
                        LiveService.inputLevel.value = com.example.player.pcmLevel(java.nio.ByteBuffer.wrap(bytes, 0, n))
                    }
                    check(n > 0 && socket.queueSize() < 256_000 && socket.send(liveAudio(bytes, n)))
                }
            }
            writeJob = launch(Dispatchers.IO) {
                for (bytes in audio) {
                    var offset = 0
                    while (offset < bytes.size && isActive) {
                        val count = play.write(bytes, offset, bytes.size - offset)
                        check(count > 0)
                        offset += count
                    }
                }
            }
            for (msg in incoming) {
                if (msg.has("goAway")) error("Live session ended")
                val server = msg.optJSONObject("serverContent")
                if (server != null) {
                    if (server.optBoolean("interrupted")) {
                        while (audio.tryReceive().isSuccess) {}
                        play.pause(); play.flush(); play.play()
                    }
                    val parts = server.optJSONObject("modelTurn")?.optJSONArray("parts") ?: JSONArray()
                    for (i in 0 until parts.length()) {
                        val data = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                        if (data.optString("mimeType").startsWith("audio/pcm")) {
                            check(audio.trySend(Base64.decode(data.getString("data"), Base64.DEFAULT)).isSuccess)
                            _sessionState.value = VoiceSessionState.Active(lastAction = "Tometo is speaking")
                        }
                    }
                    if (server.optBoolean("turnComplete")) _sessionState.value = VoiceSessionState.Active(lastAction = "Listening…")
                }
                val calls = msg.optJSONObject("toolCall")?.optJSONArray("functionCalls") ?: continue
                val responses = JSONArray()
                for (i in 0 until calls.length()) {
                    val call = calls.getJSONObject(i)
                    val name = call.optString("name")
                    val args = call.optJSONObject("args") ?: JSONObject()
                    val result = when (name) {
                        "getNowPlayingAndLibrary" -> bridge.getLibrarySummary()
                        "assistant" -> bridge.assist(args.optString("command").take(150))
                        "playTrack" -> bridge.playTrackByQuery(args.optString("query").take(200))
                        "controlPlayback" -> bridge.controlPlayback(args.optString("action"))
                        "setSleepTimer" -> bridge.setSleepTimer(args.optInt("minutes").coerceIn(0, 1440))
                        "switchColorTheme" -> when (val palette = args.optString("paletteId")) {
                            "night_cyan_dark", "mint_forest_light", "system_auto" -> bridge.setThemePalette(palette)
                            else -> JsonObject(emptyMap())
                        }
                        else -> JsonObject(emptyMap())
                    }
                    responses.put(JSONObject().put("id", call.optString("id")).put("name", name).put("response", JSONObject(result.toString())))
                }
                check(socket.send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", responses)).toString()))
            }
        } finally {
            socket.cancel()
            incoming.cancel(); audio.cancel()
            readJob?.cancel(); writeJob?.cancel()
            runCatching { mic?.stop() }
            runCatching { speaker?.pause(); speaker?.flush(); speaker?.stop() }
            withContext(NonCancellable) {
                readJob?.join(); writeJob?.join()
                LiveService.inputLevel.value = 0f
                echo?.release()
                mic?.release(); speaker?.release()
            }
        }
    }
}
