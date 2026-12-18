package com.example.ui.viewmodel

import android.app.Application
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
    HOME, FILES,
    PLAYER,
    LIBRARY,
    PLAYLISTS
}

class TometoPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MusicDatabase.getInstance(application)
    private val repository = MusicRepository(application, database.musicDao())
    private val preferences = PreferencesRepository(application)

    private val profile = application.getSharedPreferences("tometo_profile", android.content.Context.MODE_PRIVATE)
    private val _privateMode = MutableStateFlow(profile.getBoolean("private",false))
    val privateMode = _privateMode.asStateFlow()
    fun setPrivate(value:Boolean) {
        _privateMode.value = value
        profile.edit().putBoolean("private",value).apply()
    }
    val popular = repository.popularTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000),emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val playerController = MusicPlayerController(
        context = application,
        onPlaybackFailure = { message -> _statusBanner.value = message },
        onTrackChanged = { track ->
            if (!privateMode.value && track.sourceType != AudioSourceType.IMPORTED_DOCUMENT) viewModelScope.launch {
                repository.rememberYouTube(track)
                repository.recordPlay(track.id)
            }
        }
    )

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithTracks>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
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
                LibraryFilter.ALL -> track.sourceType != AudioSourceType.ONLINE
                LibraryFilter.DEVICE -> track.sourceType == AudioSourceType.IMPORTED_DOCUMENT ||
                    track.sourceType == AudioSourceType.DEVICE_MEDIA_STORE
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
    fun searchSong(q:String) {
        if(q.isNotBlank() && !com.example.sources.MusicLinks.looksLikeLink(q))
            pendingSearch.value=q.trim().take(180)
    }
    fun typedAction(action:String):String {
        when(action) {
            "pause","resume","next","previous","shuffle_on","shuffle_off" -> voiceBridge.controlPlayback(action)
            "night_cyan_dark","mint_forest_light","system_auto" -> voiceBridge.setThemePalette(action)
            "volume_up","volume_down" -> setVolume((playbackState.value.volume + if(action=="volume_up") .1f else -.1f).coerceIn(0f,1f))
            else -> return "শুধু গান খুঁজতে বা প্লেয়ার চালাতে বলো।"
        }
        return "✓ " + action.replace('_',' ')
    }

    private val voiceBridge = object : VoiceDjActionBridge {
        override fun getLibrarySummary(): JsonObject {
            val state = playbackState.value
            val tracks = if(privateMode.value) emptyList() else allTracks.value.filter {
                it.id in com.example.sources.OpenCatalog.byId
            }
            val visible = tracks.firstOrNull { it.id == state.currentTrack?.id }
            return buildJsonObject {
                put("isPlaying", state.isPlaying)
                put("currentTrack", visible?.title ?: "Private or idle")
                put("currentArtist", visible?.artist ?: "None")
                put("availableTracks", buildJsonArray {
                    tracks.take(15).forEach { track ->
                        add(buildJsonObject {
                            put("title", track.title)
                            put("artist", track.artist)
                            put("genre", track.genre)
                        })
                    }
                })
            }
        }

        override fun playTrackByQuery(query: String): JsonObject {
            val tracks = allTracks.value
            val match = voiceMatch(tracks.filter { it.sourceType != AudioSourceType.IMPORTED_DOCUMENT }, query)
            return if (match != null) {
                wasPlayingBeforeVoice = false
                viewModelScope.launch {
                    val queue = tracks.filter { it.sourceType == match.sourceType }
                    playerController.playTrack(match, queue)
                }
                buildJsonObject {
                    put("status", "playing")
                    put("title", match.title)
                    put("artist", match.artist)
                }
            } else {
                searchSong(query)
                buildJsonObject { put("status","searching") }
            }
        }

        override fun controlPlayback(action: String): JsonObject {
            wasPlayingBeforeVoice = false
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
                put("status", "executed")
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

    val musicAI = com.example.ui.components.MusicAI(application)
    private val voiceDjManager = VoiceDjManager(viewModelScope, voiceBridge)
    val voiceSessionState: StateFlow<VoiceSessionState> = voiceDjManager.sessionState
    val voiceEventLogs: StateFlow<List<VoiceEventLog>> = voiceDjManager.eventLogs

    private var wasPlayingBeforeVoice = false

    init {
        playerController.connect()
        viewModelScope.launch {
            if (!preferences.hasSeededInitialFavorite()) {
                repository.ensureDefaultFavoriteSeeded()
                preferences.markInitialFavoriteSeeded()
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
        if (track.id.startsWith("yt_") && !playbackState.value.isControllerReady) {
            _statusBanner.value = "Player is starting. Please try again."
            return
        }
        playerController.playTrack(track, customQueue)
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
            localQueue(allTracks.value).filterNot { it.sourceType == AudioSourceType.IMPORTED_DOCUMENT }
        }
        val ranked = listeningOrder(pool, if (privateMode.value) emptyList() else recentTracks.value, current?.id)
        val chosen = ranked.firstOrNull() ?: return
        playerController.playTrack(chosen, ranked)
        _statusBanner.value = "Tomato's pick: ${chosen.title} — ${chosen.artist}"
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun skipNext() = playerController.skipNext()

    fun skipPrevious() = playerController.skipPrevious()

    fun toggleShuffle() = playerController.toggleShuffle()

    fun cycleRepeatMode() = playerController.cycleRepeatMode()

    fun setVolume(volume: Float) {
        playerController.setVolume(volume)
        viewModelScope.launch { preferences.setPlayerVolume(volume) }
    }

    fun toggleMute() = playerController.toggleMute()

    fun addToQueueNext(track: Track) {
        playerController.addToQueueNext(track)
        _statusBanner.value = "Queued \"${track.title}\" next"
    }

    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)

    fun jumpToQueueIndex(index: Int) = playerController.jumpToQueueIndex(index)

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
                repository.addTrackToPlaylist(id, initialTrack.id)
            }
            _statusBanner.value = "Playlist \"${name.trim().ifBlank { "Untitled Mix" }}\" created"
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { repository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track.id)
            _statusBanner.value = "Added \"${track.title}\" to playlist"
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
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
                _isScanningDevice.value = false
            }
        }
    }

    fun importAudioDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = repository.importAudioDocuments(uris)
            _statusBanner.value = "Imported $count audio file(s)"
        }
    }

    fun startVoiceDj() {
        if (musicAI.key.isBlank()) return
        wasPlayingBeforeVoice = wasPlayingBeforeVoice || playbackState.value.isPlaying
        if (wasPlayingBeforeVoice) {
            playerController.pause()
        }
        voiceDjManager.startSession(musicAI.key)
    }

    fun stopVoiceDj() {
        voiceDjManager.stopSession()
        if (wasPlayingBeforeVoice) {
            playerController.resume()
            wasPlayingBeforeVoice = false
        }
    }

    fun transferLibrary(uri:Uri, restoring:Boolean) {
        val tracks=allTracks.value
        val lists=playlists.value
        val hidden=privateMode.value
        val resolver=getApplication<Application>().contentResolver
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (restoring) com.example.data.ListeningBackup.load(database,resolver,uri,tracks,hidden)
                    else com.example.data.ListeningBackup.save(database,resolver,uri,tracks,lists,hidden)
                }
                _statusBanner.value=if(restoring) "Available library items restored" else "Library exported"
            } catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
            catch(_:Exception) {_statusBanner.value="Could not transfer the library. Check the file and access."}
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        voiceDjManager.stopSession()
        playerController.release()
        super.onCleared()
    }
}
