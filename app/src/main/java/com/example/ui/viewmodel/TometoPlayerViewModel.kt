package com.example.ui.viewmodel

import androidx.core.content.edit
import android.app.Application
import com.example.ai.*
import com.example.ui.components.hasConnection
import com.example.sources.youtubeProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceDjActionBridge
import com.example.ai.VoiceDjManager
import com.example.ai.VoiceEventLog
import com.example.ai.VoiceSessionState
import com.example.data.AudioSourceType
import com.example.data.EqPreset
import com.example.data.LibraryFilter
import com.example.data.MusicDatabase
import com.example.data.MusicRepository
import com.example.data.PlaybackUiState
import com.example.data.PlaylistWithTracks
import com.example.data.PreferencesRepository
import com.example.data.Track
import com.example.data.formatDuration
import com.example.data.isAutomaticMusic
import com.example.sources.listeningOrder
import com.example.sources.localQueue
import com.example.sources.voiceMatch
import kotlinx.coroutines.Job
import com.example.player.MusicPlayerController
import com.example.ui.theme.TometoPalettes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class AppDestination {
    HOME, SEARCH, TOMETO,
    PLAYER,
    LIBRARY
}

class TometoPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MusicDatabase.getInstance(application)
    private val repository = MusicRepository(application, database.musicDao())
    private val preferences = PreferencesRepository(application)

    private val profile = application.getSharedPreferences("tometo_profile", android.content.Context.MODE_PRIVATE)
    private val _privateMode = MutableStateFlow(profile.getBoolean("private", false))
    val privateMode = _privateMode.asStateFlow()
    fun setPrivate(value: Boolean) {
        youtubeSearchCache.clear()
        musicAI.setPrivate(value)
        _privateMode.value = value
        profile.edit { putBoolean("private", value) }
    }
    val popular = repository.popularTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val uiRequest = MutableStateFlow<String?>(null)
    val issue = MutableStateFlow("")
    private var activeLookup: Job? = null

    private val youtubeSearchCache = mutableMapOf<String, Pair<List<Track>, String>>()
    fun getCachedYouTubeSearch(query: String): Pair<List<Track>, String>? =
        if (privateMode.value) null else youtubeSearchCache[query.trim().lowercase()]

    fun cacheYouTubeSearch(query: String, results: List<Track>, message: String) {
        val key = query.trim().lowercase()
        if (!privateMode.value && key.isNotEmpty()) {
            youtubeSearchCache[key] = results to message
            if (youtubeSearchCache.size > 24) youtubeSearchCache.remove(youtubeSearchCache.keys.first())
        }
    }

    private val playerController = MusicPlayerController(
        context = application,
        onPlaybackFailure = { message ->
            issue.value = if (message.contains("file", true)) "file" else "stream"
            _statusBanner.value = explanation(issue.value)
        }
    )

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithTracks>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val historyIds = database.musicDao().observeHistoryIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTracks: StateFlow<List<Track>> = repository.recentTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playbackState: StateFlow<PlaybackUiState> = playerController.state

    val selectedPaletteId: StateFlow<String> = preferences.selectedPaletteId
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TometoPalettes.SYSTEM_AUTO_PALETTE_ID
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(LibraryFilter.DEVICE)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    private val _selectedGenre = MutableStateFlow<String?>(null)
    val selectedGenre: StateFlow<String?> = _selectedGenre.asStateFlow()

    private val _isScanningDevice = MutableStateFlow(false)
    val isScanningDevice: StateFlow<Boolean> = _isScanningDevice.asStateFlow()

    val filteredTracks: StateFlow<List<Track>> = combine(
        allTracks,
        _searchQuery,
        _selectedFilter,
        _selectedGenre
    ) { tracks, query, filter, genre ->
        tracks.filter { track ->
            val matchesFilter = when (filter) {
                LibraryFilter.DEVICE -> track.sourceType == AudioSourceType.DEVICE_MEDIA_STORE
                LibraryFilter.IMPORTED -> track.sourceType == AudioSourceType.IMPORTED_DOCUMENT
                LibraryFilter.ONLINE -> track.sourceType == AudioSourceType.ONLINE
                LibraryFilter.FAVORITES -> track.isFavorite
            }
            val matchesGenre = genre == null || track.genre.equals(genre, ignoreCase = true)
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                track.title.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                track.album.contains(q, ignoreCase = true) ||
                track.genre.contains(q, ignoreCase = true)
            matchesFilter && matchesGenre && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingSearch = MutableStateFlow<String?>(null)
    fun searchSong(q: String) {
        if (q.isNotBlank() && !com.example.sources.MusicLinks.looksLikeLink(q))
            pendingSearch.value = q.trim().take(180)
    }

    fun diagnostic(): String {
        val app = getApplication<Application>()
        val p = playbackState.value
        fun allowed(permission: String) = app.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val mic = allowed(android.Manifest.permission.RECORD_AUDIO)
        val media = allowed(if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE)
        val connected = hasConnection(app)
        val reason = when {
            !connected -> "offline"
            issue.value.isNotBlank() -> issue.value
            !p.isControllerReady -> "controller"
            musicAI.key.isBlank() -> "key"
            !mic -> "mic"
            else -> ""
        }
        val info = "online=$connected, mic=$mic, musicPermission=$media, keyPresent=${musicAI.key.isNotBlank()}, playerReady=${p.isControllerReady}, playing=${p.isPlaying}, buffering=${p.isBuffering}, volume=${(p.volume * 100).toInt()}, mute=${p.isMuted}, equalizer=${p.eqPreset}, speed=${p.playbackSpeed}, theme=${selectedPaletteId.value}, private=${privateMode.value}, pet=${profile.getBoolean("pet", true)}, roam=${profile.getBoolean("roam", true)}, scanned=${allTracks.value.count { it.sourceType == AudioSourceType.DEVICE_MEDIA_STORE }}, lastIssue=${issue.value}"
        return explanation(reason) + "\n" + info
    }

    fun diagnosticsForSettings(): String {
        val app = getApplication<Application>()
        val p = playbackState.value
        val connected = hasConnection(app)
        val mic = app.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val media = app.checkSelfPermission(if (android.os.Build.VERSION.SDK_INT >= 33)
            android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return listOf(
            if (connected) "Internet: connected. Online service playback still needs a live test."
            else "Internet: offline. Turn on Wi-Fi or mobile data for online music and Gemini.",
            if (p.isControllerReady) "Player: ready" + if (p.isPlaying) " · Playing" else " · Idle or paused"
            else "Player: connecting. If it stays disconnected, reopen the app.",
            if (musicAI.key.isBlank()) "Gemini: add your AI Studio key in Settings."
            else "Gemini: key configured. Send a chat request or start Voice to test the service.",
            if (mic) "Microphone: granted. Try Voice and Identify Music near a playing song."
            else "Microphone: permission needed for Voice and Identify Music.",
            if (media) "Phone music: permission granted. Use Scan music to refresh."
            else "Phone music: open Library → Phone → Scan music to grant permission.",
            if (musicAI.historyError) "Chat storage: read or write failed." else "Chat storage: on this device.",
            if (issue.value.isNotBlank()) "Last player issue: " + explanation(issue.value) else "No recent player error recorded."
        ).joinToString("\n\n")
    }

    suspend fun playRequest(query: String): String {
        val q = query.trim().take(180)
        if (q.isBlank() || com.example.sources.MusicLinks.looksLikeLink(q)) return explanation("empty")
        val current = currentCoroutineContext().job
        if (activeLookup !== current) activeLookup?.cancel()
        activeLookup = current
        fun failed(code: String): String { issue.value = code; return explanation(code) }
        try {
            val online = hasConnection(getApplication<Application>())
            val library = allTracks.value
            val known = catalogMatch(library, q, online)
            if (known == null && !online) return failed("offline")
            val track = known ?: withContext(Dispatchers.IO) { resolveSong(youtubeProvider, q) }
            if (withTimeoutOrNull(3500) { playbackState.first { it.isControllerReady } } == null) return failed("controller")
            currentCoroutineContext().ensureActive()
            wasPlayingBeforeVoice = false
            issue.value = ""
            val related = library.filter { it.sourceType == track.sourceType && it.id != track.id }
            val queue = (listOf(track) + related).distinctBy { it.id }
            playerController.playTrack(track, queue)
            val started = withTimeoutOrNull(12000) {
                kotlinx.coroutines.flow.combine(playbackState, issue) { state, error ->
                    when {
                        error.isNotBlank() -> false
                        state.currentTrack?.id == track.id && state.isPlaying -> true
                        else -> null
                    }
                }.first { it != null }
            }
            return when (started) {
                true -> "▶ ${track.title} · ${track.artist}"
                false -> explanation(issue.value)
                null -> "অডিও শুরু হয়েছে কি না নিশ্চিত করতে পারিনি। নেটওয়ার্ক ও প্লেয়ার পরীক্ষা করো।"
            }
        } catch (e: SourceIssue) { return failed(e.stage) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { return failed("stream") }
        finally { if (activeLookup === current) activeLookup = null }
    }

    fun typedAction(action: String): String {
        val cmd = action.trim().substringBefore(' ').lowercase()
        val value = action.substringAfter(' ', "").trim().take(80)
        val state = playbackState.value
        val song = state.currentTrack
        val missing = "আগে একটি গান বেছে নাও।"
        val invalid = "মানটি ঠিক নেই। আরেকবার বলো।"
        when (cmd) {
            "help", "diagnose" -> return diagnostic()
            "queue" -> if (state.queue.isEmpty()) return missing else uiRequest.value = cmd
            "home", "files", "library", "tools", "settings", "key_settings", "scan", "import", "backup", "restore", "phone_settings", "reset_pet", "pet_on", "pet_off", "roam_on", "roam_off" -> uiRequest.value = cmd
            "pause", "resume", "next", "previous", "shuffle_on", "shuffle_off" -> {
                if (cmd == "pause") activeLookup?.cancel()
                controlError(cmd, state)?.let { return it }
                voiceBridge.controlPlayback(cmd)
            }
            "night_cyan_dark", "mint_forest_light", "system_auto" -> selectPalette(cmd)
            "private_on", "private_off" -> return "Change Private listening yourself in Settings."
            "mute", "unmute" -> if (state.isMuted != (cmd == "mute")) toggleMute()
            "repeat" -> cycleRepeatMode()
            "volume_up", "volume_down" -> setVolume((state.volume + if (cmd == "volume_up") .1f else -.1f).coerceIn(0f, 1f))
            "volume" -> setVolume((value.toIntOrNull()?.takeIf { it in 0..100 } ?: return invalid) / 100f)
            "seek" -> {
                if (song == null) return missing
                val ms = (value.toLongOrNull()?.takeIf { it in 0..86400 } ?: return invalid) * 1000
                if (state.durationMs > 0 && ms > state.durationMs) return invalid
                seekTo(ms)
            }
            "sleep" -> setSleepTimer((value.toIntOrNull()?.takeIf { it in 0..1440 } ?: return invalid).takeIf { it > 0 })
            "speed" -> setPlaybackSpeed(value.toFloatOrNull()?.takeIf { it in .5f..2f } ?: return invalid)
            "eq" -> if (!state.eqSupported) return "এই ডিভাইসে Equalizer পাওয়া যাচ্ছে না।" else selectEqPreset(EqPreset.entries.firstOrNull { it.name.equals(value, true) } ?: return invalid)
            "like", "unlike" -> { if (song == null) return missing; if (song.isFavorite != (cmd == "like")) toggleFavorite(song) }
            "queue_next" -> addToQueueNext(voiceMatch(allTracks.value, value) ?: return explanation("empty"))
            "playlist" -> if (value.isNotEmpty()) createPlaylist(value) else return invalid
            "add_playlist" -> addTrackToPlaylist(playlists.value.firstOrNull { it.name.equals(value, true) }?.id ?: return invalid, song ?: return missing)
            else -> return "এই নির্দেশটি বুঝিনি। কী করতে চাও বলো।"
        }
        return "✓ " + action.replace('_', ' ')
    }

    private val voiceBridge = object : VoiceDjActionBridge {
        override fun getLibrarySummary(): JsonObject {
            val state = playbackState.value
            val current = state.currentTrack
            val isPrivate = privateMode.value
            val playbackStatus = when {
                current == null -> "idle"
                state.isPlaying -> "playing"
                wasPlayingBeforeVoice -> "paused_for_voice"
                else -> "paused"
            }
            return buildJsonObject {
                put("isPlaying", state.isPlaying)
                put("wasPlayingBeforeVoice", wasPlayingBeforeVoice)
                put("playbackStatus", playbackStatus)
                put("privateMode", isPrivate)
                put("diagnostics", diagnostic())
                if (isPrivate) {
                    put("currentTrack", "Private mode is on")
                } else if (current == null) {
                    put("currentTrack", "None (idle)")
                } else if (!current.isAutomaticMusic()) {
                    put("currentTrack", "Manually imported audio")
                } else {
                    put("currentTrack", "${current.title} by ${current.artist}")
                    put("currentTitle", current.title)
                    put("currentArtist", current.artist)
                    put("currentAlbum", current.album)
                    put("currentSource", current.sourceType.name)
                    put("position", formatDuration(state.positionMs))
                    put("duration", formatDuration(state.durationMs))
                }
                put("queueSize", state.queue.size)
                put("availableTracks", buildJsonArray {
                    if (!isPrivate) {
                        allTracks.value.filter { it.isAutomaticMusic() }.take(25).forEach { t ->
                            add(buildJsonObject {
                                put("title", t.title)
                                put("artist", t.artist)
                                put("source", t.sourceType.name)
                            })
                        }
                    }
                })
            }
        }

        override suspend fun playTrackByQuery(query: String): JsonObject {
            val message = playRequest(query)
            return buildJsonObject {
                put("status", if (message.startsWith("▶")) "playing" else "not_confirmed")
                put("detail", if (message.startsWith("▶")) "Playback started" else message)
            }
        }

        override fun assist(command: String): JsonObject = buildJsonObject { put("result", typedAction(command)) }

        override fun controlPlayback(action: String): JsonObject {
            controlError(action, playbackState.value)?.let { error ->
                return buildJsonObject { put("status", "not_executed"); put("detail", error) }
            }
            if (!action.startsWith("shuffle_")) wasPlayingBeforeVoice = false
            viewModelScope.launch {
                when (action) {
                    "pause" -> playerController.pause()
                    "resume" -> playerController.resume()
                    "next" -> playerController.skipNext()
                    "previous" -> playerController.skipPrevious()
                    "shuffle_on" -> if (!playbackState.value.shuffleEnabled) playerController.toggleShuffle()
                    "shuffle_off" -> if (playbackState.value.shuffleEnabled) playerController.toggleShuffle()
                }
            }
            return buildJsonObject {
                put("status", "requested")
                put("action", action)
            }
        }

        override fun setSleepTimer(minutes: Int): JsonObject {
            viewModelScope.launch {
                playerController.setSleepTimerMinutes(if (minutes <= 0) null else minutes)
            }
            return buildJsonObject {
                put("status", "updated")
                put("minutes", minutes)
            }
        }

        override fun setThemePalette(paletteId: String): JsonObject {
            selectPalette(paletteId)
            return buildJsonObject {
                put("status", "theme_updated")
                put("paletteId", paletteId)
            }
        }
    }

    val musicAI = com.example.ui.components.MusicAI(application, viewModelScope, privateMode.value)
    val cloud = com.example.data.CloudAccount(application,database,viewModelScope,privateMode,musicAI)
    private val voiceDjManager = VoiceDjManager(viewModelScope, voiceBridge)
    val voiceSessionState: StateFlow<VoiceSessionState> = voiceDjManager.sessionState
    val voiceEventLogs: StateFlow<List<VoiceEventLog>> = voiceDjManager.eventLogs

    private var wasPlayingBeforeVoice = false

    init {
        playerController.connect()
        viewModelScope.launch {
            voiceSessionState.collect { state ->
                if (state is VoiceSessionState.Error) {
                    closeLiveService()
                    _statusBanner.value = state.message
                }
                if (state is VoiceSessionState.Error && wasPlayingBeforeVoice) {
                    wasPlayingBeforeVoice = false
                    playerController.resume()
                }
            }
        }
        viewModelScope.launch {
            if (!profile.getBoolean("legacy_removed_v2", false)) {
                repository.removeLegacyCatalog(database)
                profile.edit { remove("language"); putBoolean("legacy_removed_v2", true) }
            }
        }
        viewModelScope.launch {
            allTracks.collect { tracks ->
                playerController.updateCatalog(tracks)
            }
        }
        viewModelScope.launch {
            preferences.selectedEqPreset.collect { preset ->
                playerController.applyEqualizerPreset(preset)
            }
        }
        viewModelScope.launch {
            preferences.playbackSpeed.collect { speed ->
                playerController.setPlaybackSpeed(speed)
            }
        }
        viewModelScope.launch {
            preferences.playerVolume.collect { vol ->
                playerController.setVolume(vol)
            }
        }
    }

    fun playTrack(track: Track, customQueue: List<Track> = filteredTracks.value.ifEmpty { allTracks.value }) {
        activeLookup?.cancel()
        issue.value = ""
        if (!playbackState.value.isControllerReady) {
            _statusBanner.value = "Player is starting. Please try again."
            return
        }
        wasPlayingBeforeVoice = false
        playerController.playTrack(track, customQueue)
    }

    fun resumeTrack(track: Track, customQueue: List<Track> = filteredTracks.value.ifEmpty { allTracks.value }) {
        activeLookup?.cancel()
        issue.value = ""
        if (!playbackState.value.isControllerReady) {
            _statusBanner.value = "Player is starting. Please try again."
            return
        }
        wasPlayingBeforeVoice = false
        playerController.playTrack(track, customQueue, startPositionMs = track.lastPositionMs)
    }

    fun pauseForHandoff() {
        wasPlayingBeforeVoice = false
        playerController.pause()
    }

    fun pickTomatoSurprise() {
        val current = playbackState.value.currentTrack
        val pool = if (current?.sourceType == AudioSourceType.ONLINE) {
            allTracks.value.filter { it.sourceType == AudioSourceType.ONLINE }
        } else {
            localQueue(allTracks.value).filter { it.isAutomaticMusic() }
        }
        val ranked = listeningOrder(pool, if (privateMode.value) emptyList() else recentTracks.value, current?.id)
        val chosen = ranked.firstOrNull() ?: return
        wasPlayingBeforeVoice = false
        playerController.playTrack(chosen, ranked)
        _statusBanner.value = "Tomato's pick: ${chosen.title} — ${chosen.artist}"
    }

    fun togglePlayPause() {
        wasPlayingBeforeVoice = false
        playerController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun skipNext() {
        wasPlayingBeforeVoice = false
        playerController.skipNext()
    }

    fun skipPrevious() {
        wasPlayingBeforeVoice = false
        playerController.skipPrevious()
    }

    fun toggleShuffle() = playerController.toggleShuffle()

    fun cycleRepeatMode() = playerController.cycleRepeatMode()

    fun setVolume(volume: Float) {
        playerController.setVolume(volume)
        viewModelScope.launch { preferences.setPlayerVolume(volume) }
    }

    fun toggleMute() = playerController.toggleMute()

    fun addToQueueNext(track: Track) {
        if (!playbackState.value.isControllerReady) {
            _statusBanner.value = explanation("controller")
            return
        }
        playerController.addToQueueNext(track)
        _statusBanner.value = "Queued \"${track.title}\" next"
    }

    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)

    fun jumpToQueueIndex(index: Int) {
        wasPlayingBeforeVoice = false
        playerController.jumpToQueueIndex(index)
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferences.setPlaybackSpeed(speed) }
    }

    fun selectEqPreset(preset: EqPreset) {
        playerController.applyEqualizerPreset(preset)
        viewModelScope.launch { preferences.setEqPreset(preset) }
    }

    fun setSleepTimer(minutes: Int?) {
        playerController.setSleepTimerMinutes(minutes)
        _statusBanner.value = if (minutes != null && minutes > 0) {
            "Sleep timer set for $minutes min"
        } else {
            "Sleep timer cleared"
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            repository.rememberYouTube(track)
            repository.toggleFavorite(track.id, track.isFavorite)
        }
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialTrack != null) {
                repository.rememberYouTube(initialTrack)
                repository.addTrackToPlaylist(id, initialTrack.id)
            }
            _statusBanner.value = "Playlist \"${name.trim().ifBlank { "Untitled Mix" }}\" created"
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { repository.renamePlaylist(playlistId, newName) }
    }

    val removedLists = androidx.compose.runtime.mutableStateListOf<com.example.data.RemovedList>()

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            try {
                repository.deletePlaylist(playlistId)?.let { removedLists.add(it) }
            } catch (e: android.database.SQLException) {
                _statusBanner.value = "Could not delete playlist."
            }
        }
    }

    fun undoDelete(snapshot: com.example.data.RemovedList) {
        if (!removedLists.remove(snapshot)) return
        viewModelScope.launch {
            val restored = try { repository.undoDelete(snapshot) }
                catch (e: android.database.SQLException) { false }
            if (!restored) _statusBanner.value = "Could not restore playlist. Check your library."
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            repository.rememberYouTube(track)
            repository.addTrackToPlaylist(playlistId, track.id)
            _statusBanner.value = "Added \"${track.title}\" to playlist"
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun removeImportedTrack(track: Track) {
        if (track.sourceType != AudioSourceType.IMPORTED_DOCUMENT) return
        viewModelScope.launch {
            playerController.removeTrackByIdFromQueue(track.id)
            repository.removeImportedTrack(track)
            _statusBanner.value = "Removed \"${track.title}\" from library"
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun selectGenre(genre: String?) {
        _selectedGenre.value = if (_selectedGenre.value == genre) null else genre
    }

    fun selectPalette(paletteId: String) {
        viewModelScope.launch {
            preferences.setPaletteId(paletteId)
        }
    }

    fun toggleDayNightTheme(currentlyDark: Boolean) {
        val nextId = if (currentlyDark) {
            TometoPalettes.MintForestLight.id
        } else {
            TometoPalettes.NightCyanDark.id
        }
        selectPalette(nextId)
    }

    private var scan: Job? = null
    fun clearDeviceAccess() {
        scan?.cancel()
        _isScanningDevice.value = false
        repository.clearDeviceTracks()
    }

    fun scanDeviceMusic(silent: Boolean = false) {
        scan?.cancel()
        scan = viewModelScope.launch {
            _isScanningDevice.value = true
            try {
                val count = repository.scanDeviceAudio()
                if (!silent) _statusBanner.value = when {
                    count < 0 -> "Could not read device music. Check audio permission."
                    count > 0 -> "Found $count songs on this device"
                    else -> "No songs found. You can still import files manually."
                }
            } finally {
                if (scan == coroutineContext[kotlinx.coroutines.Job]) _isScanningDevice.value = false
            }
        }
    }

    fun importAudioDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = repository.importAudioDocuments(uris)
            if (count > 0) {
                updateSearchQuery("")
                selectFilter(LibraryFilter.IMPORTED)
            }
            _statusBanner.value = if (count == 0) "No readable audio files imported. Check file access."
                else "Imported $count of ${uris.size} audio file(s)"
        }
    }

    private var liveSession: LiveService.Session? = null

    fun startVoiceDj() {
        if (LiveService.current != null || cloud.switching || cloud.needsLogin) return
        if (musicAI.key.isBlank()) return
        wasPlayingBeforeVoice = wasPlayingBeforeVoice || playbackState.value.isPlaying
        if (wasPlayingBeforeVoice) {
            playerController.pause()
        }
        val app = getApplication<Application>()
        val session = LiveService.Session(
            begin = { voiceDjManager.startSession(musicAI.key) },
            end = { interrupted ->
                stopVoiceDj()
                if (interrupted) _statusBanner.value = "Live stopped. Check microphone and background permissions."
            }
        )
        liveSession = session
        LiveService.register(session)
        try {
            androidx.core.content.ContextCompat.startForegroundService(app,session.command(app,"start"))
        } catch (_: Exception) {
            stopVoiceDj()
            _statusBanner.value = "Open Tometo and allow microphone access to start Live."
        }
    }

    private fun closeLiveService() {
        val session = liveSession ?: return
        liveSession = null
        if (!LiveService.detach(session)) return
        val app = getApplication<Application>()
        app.stopService(android.content.Intent(app,LiveService::class.java))
    }

    fun stopVoiceDj() {
        closeLiveService()
        voiceDjManager.stopSession()
        if (wasPlayingBeforeVoice) {
            playerController.resume()
            wasPlayingBeforeVoice = false
        }
    }

    fun transferLibrary(uri: Uri, restoring: Boolean) {
        val tracks = allTracks.value
        val lists = playlists.value
        val hidden = privateMode.value
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (restoring) com.example.data.ListeningBackup.load(database, resolver, uri, tracks, hidden)
                    else com.example.data.ListeningBackup.save(database, resolver, uri, tracks, lists, hidden)
                }
                _statusBanner.value = if (restoring) "Available library items restored" else "Library exported"
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { _statusBanner.value = "Could not transfer the library. Check the file and access." }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        closeLiveService()
        voiceDjManager.stopSession()
        playerController.release()
        super.onCleared()
    }
}
