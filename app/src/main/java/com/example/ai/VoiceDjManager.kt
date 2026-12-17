package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val TAG = "VoiceDjManager"
private const val LIVE_MODEL_NAME = "gemini-4-live"

sealed interface VoiceSessionState {
    data object Idle : VoiceSessionState
    data object Connecting : VoiceSessionState
    data class Active(
        val isMuted: Boolean = false,
        val lastAction: String = "Listening..."
    ) : VoiceSessionState
    data class Error(val message: String) : VoiceSessionState
}

data class VoiceEventLog(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val detail: String
)

interface VoiceDjActionBridge {
    fun getLibrarySummary(): JsonObject
    fun playTrackByQuery(query: String): JsonObject
    fun controlPlayback(action: String): JsonObject
    fun setSleepTimer(minutes: Int): JsonObject
    fun setThemePalette(paletteId: String): JsonObject
}

@OptIn(PublicPreviewAPI::class)
class VoiceDjManager(
    private val scope: CoroutineScope,
    private val bridge: VoiceDjActionBridge
) {
    private val _sessionState = MutableStateFlow<VoiceSessionState>(VoiceSessionState.Idle)
    val sessionState: StateFlow<VoiceSessionState> = _sessionState.asStateFlow()

    private val _eventLogs = MutableStateFlow<List<VoiceEventLog>>(emptyList())
    val eventLogs: StateFlow<List<VoiceEventLog>> = _eventLogs.asStateFlow()

    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null

    private val djTools: Tool by lazy {
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    name = "getNowPlayingAndLibrary",
                    description = "Returns the currently playing song, playback status, and list of available tracks in Tometo Music.",
                    parameters = emptyMap()
                ),
                FunctionDeclaration(
                    name = "playTrack",
                    description = "Plays a song from the user's Tometo Music library matching a title, artist, or genre query.",
                    parameters = mapOf(
                        "query" to Schema.string("Song title, artist, or genre to play")
                    )
                ),
                FunctionDeclaration(
                    name = "controlPlayback",
                    description = "Controls music playback: pause, resume, next, previous, shuffle_on, or shuffle_off.",
                    parameters = mapOf(
                        "action" to Schema.enumeration(
                            values = listOf("pause", "resume", "next", "previous", "shuffle_on", "shuffle_off"),
                            description = "Playback control command"
                        )
                    )
                ),
                FunctionDeclaration(
                    name = "setSleepTimer",
                    description = "Sets a music sleep timer in minutes, or 0 to cancel it.",
                    parameters = mapOf(
                        "minutes" to Schema.integer("Minutes until playback stops (0 to cancel)")
                    )
                ),
                FunctionDeclaration(
                    name = "switchColorTheme",
                    description = "Switches the 5-colour UI theme in Tometo Music.",
                    parameters = mapOf(
                        "paletteId" to Schema.enumeration(
                            values = listOf(
                                "system_auto",
                                "night_cyan_dark",
                                "mint_forest_light",
                                "tomato_lavender",
                                "velvet_burgundy"
                            ),
                            description = "Target 5-colour palette identifier"
                        )
                    )
                )
            )
        )
    }

    private val liveModel: LiveGenerativeModel by lazy {
        Firebase.ai.liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice("CHARON"))
            },
            systemInstruction = content {
                text(
                    """
                    You are Tometo Voice DJ, a friendly, upbeat, real-time music companion inside the Tometo Music Android app.
                    You can speak naturally in English or Bengali (match the user's language).
                    Keep spoken replies concise, warm, and conversational (1-3 sentences).
                    When the user asks to play a song, skip, pause, resume, check what is playing, set a sleep timer, or change the app's 5-colour theme, call the matching tool first and confirm the result naturally.
                    """.trimIndent()
                )
            },
            tools = listOf(djTools)
        )
    }

    fun startSession() {
        if (_sessionState.value is VoiceSessionState.Connecting || _sessionState.value is VoiceSessionState.Active) {
            return
        }
        sessionJob?.cancel()
        _sessionState.value = VoiceSessionState.Connecting
        _eventLogs.value = emptyList()

        sessionJob = scope.launch(Dispatchers.IO) {
            try {
                val session = liveModel.connect()
                activeSession = session
                _sessionState.value = VoiceSessionState.Active(lastAction = "Live with Gemini Voice DJ")
                appendLog("Connected", "Gemini Live audio session active")
                session.startAudioConversation(
                    functionCallHandler = ::handleFunctionCall
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live session failed", e)
                val msg = e.localizedMessage ?: "Unable to start Gemini Live voice session."
                _sessionState.value = VoiceSessionState.Error(msg)
                appendLog("Connection Error", msg)
            }
        }
    }

    fun stopSession() {
        sessionJob?.cancel()
        sessionJob = null
        val sessionToClose = activeSession
        activeSession = null
        scope.launch(Dispatchers.IO) {
            runCatching { sessionToClose?.stopAudioConversation() }
            runCatching { sessionToClose?.close() }
        }
        _sessionState.value = VoiceSessionState.Idle
    }

    private fun handleFunctionCall(callPart: FunctionCallPart): FunctionResponsePart {
        Log.d(TAG, "Live tool call: ${callPart.name} args=${callPart.args}")
        val responseJson: JsonObject = when (callPart.name) {
            "getNowPlayingAndLibrary" -> {
                updateActiveLabel("Checking library...")
                appendLog("Checked Library", "Read current track and queue")
                bridge.getLibrarySummary()
            }
            "playTrack" -> {
                val query = callPart.args["query"]?.jsonPrimitive?.content.orEmpty()
                updateActiveLabel("Playing \"$query\"")
                appendLog("Play Request", query)
                bridge.playTrackByQuery(query)
            }
            "controlPlayback" -> {
                val action = callPart.args["action"]?.jsonPrimitive?.content.orEmpty()
                updateActiveLabel("Command: $action")
                appendLog("Playback Control", action)
                bridge.controlPlayback(action)
            }
            "setSleepTimer" -> {
                val minutes = callPart.args["minutes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                updateActiveLabel(if (minutes > 0) "Sleep timer: ${minutes}m" else "Sleep timer cleared")
                appendLog("Sleep Timer", if (minutes > 0) "$minutes minutes" else "Cleared")
                bridge.setSleepTimer(minutes)
            }
            "switchColorTheme" -> {
                val paletteId = callPart.args["paletteId"]?.jsonPrimitive?.content.orEmpty()
                updateActiveLabel("Switching theme")
                appendLog("Colour Studio", paletteId)
                bridge.setThemePalette(paletteId)
            }
            else -> buildJsonObject {
                put("error", JsonPrimitive("Unknown tool: ${callPart.name}"))
            }
        }

        return FunctionResponsePart(
            name = callPart.name,
            response = responseJson,
            id = callPart.id
        )
    }

    private fun updateActiveLabel(label: String) {
        _sessionState.update { state ->
            if (state is VoiceSessionState.Active) state.copy(lastAction = label) else state
        }
    }

    private fun appendLog(title: String, detail: String) {
        _eventLogs.update { current ->
            (listOf(VoiceEventLog(title = title, detail = detail)) + current).take(8)
        }
    }
}
