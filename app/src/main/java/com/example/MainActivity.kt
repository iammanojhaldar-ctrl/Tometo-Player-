package com.example

import android.Manifest
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.drawWithContent
import com.example.ui.components.*
import com.example.ui.screens.Discover
import com.example.ui.screens.MyFiles
import com.example.ui.screens.onlineState
import com.example.ui.screens.homePool
import com.example.sources.listeningOrder
import android.content.Intent
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.ui.components.hasConnection
import com.example.sources.MusicLinks
import com.example.sources.localQueue
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Track
import com.example.ui.components.CoverArtLightboxDialog
import com.example.ui.components.SearchModalTab
import com.example.ui.components.SettingsHubSheet
import com.example.ui.components.TometoBrandLogo
import com.example.ui.components.TometoMascotButton
import com.example.ui.components.TometoOceanBackdrop
import com.example.ui.components.TometoSearchSheet
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.screens.AddToPlaylistSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.QueueBottomSheet
import com.example.ui.screens.VoiceDjSheet
import com.example.ui.theme.LocalTometoPalette
import com.example.ui.theme.TometoMusicTheme
import com.example.ui.theme.TometoPalette
import com.example.ui.theme.TometoPalettes
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.TometoPlayerViewModel

class MainActivity : ComponentActivity() {
    private var share by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") share = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            share = intent
        }

        enableEdgeToEdge()
        setContent {
            val viewModel: TometoPlayerViewModel = viewModel()
            val selectedPaletteId by viewModel.selectedPaletteId.collectAsStateWithLifecycle()
            val isSystemDark = isSystemInDarkTheme()
            val activePalette = TometoPalettes.resolve(selectedPaletteId, isSystemDark)

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !activePalette.isDark
                    controller.isAppearanceLightNavigationBars = !activePalette.isDark
                }
            }

            TometoMusicTheme(palette = activePalette) {
                TometoPlayerApp(
                    viewModel = viewModel,
                    selectedPaletteId = selectedPaletteId,
                    activePalette = activePalette,
                    share = share,
                    onConsumed = { share = null }
                )
            }
        }
    }
}

@Composable
private fun TometoPlayerApp(
    viewModel: TometoPlayerViewModel,
    selectedPaletteId: String,
    activePalette: TometoPalette,
    share: Intent?,
    onConsumed: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalTometoPalette.current

    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val filteredTracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isScanningDevice by viewModel.isScanningDevice.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val voiceSessionState by viewModel.voiceSessionState.collectAsStateWithLifecycle()
    val voiceEventLogs by viewModel.voiceEventLogs.collectAsStateWithLifecycle()

    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var isFocusMode by rememberSaveable { mutableStateOf(false) }
    var showNowPlayingTools by rememberSaveable { mutableStateOf(false) }
    var showVoiceDj by rememberSaveable { mutableStateOf(false) }
    val hub = viewModel.musicAI
    var openHub by rememberSaveable { mutableStateOf(false) }
    var showSettingsHub by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var searchModalTab by rememberSaveable { mutableStateOf<SearchModalTab?>(null) }
    var lightboxTrack by remember { mutableStateOf<Track?>(null) }
    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }

    val online = onlineState()
    val privateMode by viewModel.privateMode.collectAsStateWithLifecycle()
    val counts by viewModel.popular.collectAsStateWithLifecycle()
    val history by viewModel.recentTracks.collectAsStateWithLifecycle()
    val recent=if(privateMode) emptyList() else history
    val profile = remember { context.getSharedPreferences("tometo_profile",android.content.Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(profile.getString("language","All") ?: "All") }
    var showPet by remember { mutableStateOf(profile.getBoolean("pet",true)) }
    var roam by remember { mutableStateOf(profile.getBoolean("roam",true)) }
    var petChat by remember { mutableStateOf(false) }
    var resetPet by rememberSaveable { mutableIntStateOf(0) }
    val homeList=rememberLazyListState()
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.roundToPx() }
    val atHero by remember(threshold) { derivedStateOf {
        homeList.firstVisibleItemIndex == 0 && homeList.firstVisibleItemScrollOffset < threshold
    } }
    val onCover = destination == AppDestination.HOME && atHero
    val petAtStart = showPet && !onCover && destination != AppDestination.PLAYER
    var beforePlayer by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    fun go(next:AppDestination) {
        if (next == AppDestination.HOME && destination == next) homeList.requestScrollToItem(0)
        if(next==AppDestination.PLAYER && destination!=next) beforePlayer=destination
        if(next!=AppDestination.PLAYER) isFocusMode=false
        destination=next
    }
    BackHandler(enabled=destination!=AppDestination.HOME) {
        if(isFocusMode) isFocusMode=false
        else go(if(destination==AppDestination.PLAYER) beforePlayer else AppDestination.HOME)
    }
    val suggestions=remember(allTracks,online,language,recent,playbackState.currentTrack?.id,privateMode) {
        val pool=homePool(allTracks,online,language)
        if(privateMode) pool.sortedBy { it.id == playbackState.currentTrack?.id }
        else listeningOrder(pool,recent,playbackState.currentTrack?.id)
    }
    fun playSuggestion() {
        suggestions.firstOrNull()?.let { viewModel.playTrack(it,suggestions) }
        petChat=false
    }
    var modalQuery by rememberSaveable { mutableStateOf("") }
    var autoQuery by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.pendingSearch.collect { song ->
            if(song!=null) {
                viewModel.pendingSearch.value=null
                viewModel.stopVoiceDj()
                showVoiceDj=false
                showSettingsHub=false
                modalQuery=song
                autoQuery=song
                searchModalTab=if(online) SearchModalTab.ONLINE else SearchModalTab.LIBRARY
            }
        }
    }
    LaunchedEffect(share) {
        val incoming = share ?: return@LaunchedEffect
        val text = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.take(4096)?.toString().orEmpty()
        val parsed = MusicLinks.fromShare(text)
        if (parsed != null) {
            modalQuery = parsed.url
            showSettingsHub = false
            searchModalTab = SearchModalTab.ONLINE
        } else {
            android.widget.Toast.makeText(context, "Share a YouTube or Spotify link", android.widget.Toast.LENGTH_SHORT).show()
        }
        onConsumed()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusBanner()
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    // First scan is opt-in. With permission, refresh on resume and after MediaStore changes.
    LifecycleResumeEffect(audioPermission) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val resolver = context.contentResolver
        val refresh = Runnable {
            if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
                viewModel.scanDeviceMusic(silent = true)
            } else {
                viewModel.clearDeviceAccess()
            }
        }
        val observer = object : android.database.ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(refresh)
                handler.postDelayed(refresh, 850L)
            }
        }
        val watching = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED &&
            runCatching {
                resolver.registerContentObserver(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
            }.isSuccess
        refresh.run()
        onPauseOrDispose {
            handler.removeCallbacks(refresh)
            if (watching) resolver.unregisterContentObserver(observer)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.scanDeviceMusic()
        } else {
            android.widget.Toast.makeText(context, "Scanning is off. Use Import to choose files.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val importDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importAudioDocuments(uris)
    }

    val exportLibrary=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let { uri -> showSettingsHub=false;viewModel.transferLibrary(uri,false) }
    }
    val restoreLibrary=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let { uri -> showSettingsHub=false;viewModel.transferLibrary(uri,true) }
    }

    val triggerScanDevice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanDeviceMusic()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    val triggerImportFiles: () -> Unit = {
        importDocumentsLauncher.launch(arrayOf("audio/*"))
    }

    LaunchedEffect(viewModel) {
        viewModel.uiRequest.collect { cmd ->
            if(cmd==null) return@collect
            viewModel.uiRequest.value=null
            when(cmd) {
                "reset_pet" -> resetPet++
                "pet_on","pet_off" -> {showPet=cmd=="pet_on";profile.edit().putBoolean("pet",showPet).apply()}
                "roam_on","roam_off" -> {roam=cmd=="roam_on";profile.edit().putBoolean("roam",roam).apply()}
                else -> {
                    viewModel.stopVoiceDj()
                    showVoiceDj=false;searchModalTab=null;showSettingsHub=false;showNowPlayingTools=false
                    when(cmd) {
                        "home" -> go(AppDestination.HOME)
                        "files" -> go(AppDestination.FILES)
                        "library" -> go(AppDestination.LIBRARY)
                        "queue" -> showQueueSheet=true
                        "tools" -> showNowPlayingTools=true
                        "settings","key_settings" -> { openHub=cmd=="key_settings";showSettingsHub=true }
                        "scan" -> {go(AppDestination.FILES);triggerScanDevice()}
                        "import" -> {go(AppDestination.FILES);triggerImportFiles()}
                        "backup","restore" -> {openHub=false;showSettingsHub=true}
                        "phone_settings" -> context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+context.packageName)))
                    }
                }
            }
        }
    }
    val backdrop = rememberGraphicsLayer()
    val search: (String) -> Unit = { q ->
        modalQuery=q
        searchModalTab=if(online) SearchModalTab.ONLINE else SearchModalTab.LIBRARY
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    val isTomatoPick = data.visuals.message.startsWith("Tomato")
                    Snackbar(
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.text15,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .border(
                                1.dp,
                                if (isTomatoPick) palette.tomato else palette.glassStroke,
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isTomatoPick) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            },
            // Draw the header with the content so a dragged mascot can return to the wordmark.
            topBar = { Spacer(Modifier.fillMaxWidth().statusBarsPadding().height(66.dp)) },
            bottomBar = {
                if(destination!=AppDestination.PLAYER) FloatingDock(destination,backdrop,playbackState,
                    ::go,{search("")},viewModel::togglePlayPause,viewModel::skipNext,viewModel::toggleFavorite)
            }
        ) { innerPadding ->
            val top=innerPadding.calculateTopPadding()
            val bottom=innerPadding.calculateBottomPadding()
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().drawWithContent {
                    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        drawContent()
                        return@drawWithContent
                    }
                    backdrop.record { this@drawWithContent.drawContent() }
                    drawLayer(backdrop)
                }) {
                    TometoOceanBackdrop()
                    when (destination) {
                AppDestination.HOME -> Discover(allTracks,recent,if(privateMode) emptyList() else counts,playbackState,
                    online,language,{ language=it;profile.edit().putString("language",it).apply() },
                    homeList,bottom,viewModel::playTrack,viewModel::togglePlayPause,
                    { go(AppDestination.FILES) },search,::playSuggestion,Modifier.padding(top=top))
                AppDestination.FILES -> MyFiles(allTracks,playbackState,isScanningDevice,bottom,
                    triggerScanDevice,triggerImportFiles,viewModel::playTrack,viewModel::toggleFavorite,
                    viewModel::addToQueueNext,{trackForPlaylistPicker=it},Modifier.padding(top=top))
                AppDestination.PLAYER -> {
                    HomeScreen(
                        allTracks = playbackState.queue.ifEmpty { localQueue(allTracks) },
                        playbackState = playbackState,
                        isFocusMode = isFocusMode,
                        bottomInsetPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding()),
                        onPlayTrack = { track, queue ->
                            viewModel.playTrack(track, queue)
                        },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onSeekTo = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onSetVolume = viewModel::setVolume,
                        onToggleMute = viewModel::toggleMute,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleFocusMode = { isFocusMode = !isFocusMode },
                        onOpenCoverZoom = { lightboxTrack = it },
                        onOpenTrackOptions = { optionsTrack = it },
                        onOpenAiSearch = { searchModalTab = SearchModalTab.AI_SEARCH },
                        onOpenQueue = { showQueueSheet = true },
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                    )
                }

                AppDestination.LIBRARY,
                AppDestination.PLAYLISTS -> {
                    LibraryScreen(
                        allTracks = allTracks,
                        tracks = filteredTracks,
                        playlists = playlists,
                        searchQuery = searchQuery,
                        selectedFilter = selectedFilter,
                        playbackState = playbackState,
                        bottomInsetPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding()),
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onSelectFilter = viewModel::selectFilter,
                        onPlayTrack = { track, queue ->
                            viewModel.playTrack(track, queue)
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToQueue = viewModel::addToQueueNext,
                        onAddToPlaylist = { trackForPlaylistPicker = it },
                        onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                        onScanDeviceMusic = triggerScanDevice,
                        onImportAudioFiles = triggerImportFiles,
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                    )
                }
                    }
                }
                AppHeader(destination,{go(AppDestination.HOME)},{go(beforePlayer)},
                    {viewModel.toggleDayNightTheme(activePalette.isDark)},
                    {openHub=false;showSettingsHub=true},{showVoiceDj=true},petAtStart)
                if(showPet && !isFocusMode && !showNowPlayingTools) {
                    PetLayer(playbackState,onCover,roam,top,bottom,resetPet,petAtStart) { searchModalTab=SearchModalTab.AI_SEARCH }
                }
            }
        }
        if(petChat) PetChat({petChat=false;searchModalTab=SearchModalTab.AI_SEARCH},suggestions.firstOrNull(),online,::playSuggestion,
            {petChat=false;showVoiceDj=true},{resetPet++;petChat=false},{petChat=false})

        if (showNowPlayingTools) {
            NowPlayingScreen(
                playbackState = playbackState,
                onDismiss = { showNowPlayingTools = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onSeekTo = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddToPlaylist = { trackForPlaylistPicker = it },
                onSetSpeed = viewModel::setPlaybackSpeed,
                onSelectEqPreset = viewModel::selectEqPreset,
                onSetSleepTimer = viewModel::setSleepTimer,
                onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                onRemoveFromQueue = viewModel::removeFromQueue,
                onOpenVoiceDj = { showVoiceDj = true }
            )
        }
    }

    if (showSettingsHub) {
        SettingsHubSheet(
            hub=hub,openHub=openHub,useSearch={showSettingsHub=false;searchModalTab=SearchModalTab.AI_SEARCH},
            selectedPaletteId = selectedPaletteId,
            activePalette = activePalette,
            isScanningDevice = isScanningDevice,
            onSelectPalette = viewModel::selectPalette,
            backup={exportLibrary.launch("Tometo-library.json")},
            restore={restoreLibrary.launch(arrayOf("application/json","text/plain"))},
            privateMode=privateMode,onPrivate=viewModel::setPrivate,
            roaming=roam,onRoaming={roam=it;profile.edit().putBoolean("roam",it).apply()},
            showPet=showPet,onPet={showPet=it;profile.edit().putBoolean("pet",it).apply()},
            onOpenVoiceDj = { showVoiceDj = true },
            onOpenSearchOnline = { showSettingsHub = false; searchModalTab = SearchModalTab.ONLINE },
            onOpenNowPlayingTools = { showNowPlayingTools = true },
            onScanDeviceMusic = triggerScanDevice,
            onImportAudioFiles = triggerImportFiles,
            onDismiss = { showSettingsHub = false }
        )
    }

    searchModalTab?.let { tab ->
        TometoSearchSheet(
            hub=hub,configureHub={searchModalTab=null;openHub=true;showSettingsHub=true},
            startSearch=autoQuery==modalQuery, handleAction=viewModel::typedAction,playRequest=viewModel::playRequest, findSong=viewModel::searchSong,
            activeTab = tab,
            query = modalQuery,
            tracks = allTracks,
            playbackState = playbackState,
            onSelectTab = { searchModalTab = it },
            onQueryChange = { autoQuery=null; modalQuery = it },
            onPlayTrack = { track, queue ->
                viewModel.playTrack(track, queue)
                go(AppDestination.PLAYER)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onAddToQueue = viewModel::addToQueueNext,
            onAddToPlaylist = { trackForPlaylistPicker = it },
            onOpenVoiceDj = { showVoiceDj = true },
            recent = recent,
            onExternalPlayback = viewModel::pauseForHandoff,
            onDismiss = { autoQuery=null; searchModalTab = null; modalQuery = "" }
        )
    }

    optionsTrack?.let { track ->
        TrackOptionsSheet(
            track = track,
            onViewCoverArt = { lightboxTrack = track },
            onViewQueue = { showQueueSheet = true },
            onAddToPlaylist = { trackForPlaylistPicker = track },
            onOpenAudioTools = { showNowPlayingTools = true },
            onDismiss = { optionsTrack = null }
        )
    }

    lightboxTrack?.let { track ->
        CoverArtLightboxDialog(
            track = track,
            onDismiss = { lightboxTrack = null }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            playbackState = playbackState,
            onJumpToIndex = viewModel::jumpToQueueIndex,
            onRemoveFromQueue = viewModel::removeFromQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showVoiceDj) {
        LifecycleResumeEffect(Unit) { onPauseOrDispose { viewModel.stopVoiceDj() } }
        VoiceDjSheet(
            keyboard = {
                viewModel.stopVoiceDj()
                showVoiceDj=false
                searchModalTab=SearchModalTab.AI_SEARCH
            },
            sessionState = voiceSessionState,
            eventLogs = voiceEventLogs,
            hasKey = hub.key.isNotBlank(),
            configureKey = { showVoiceDj=false; openHub=true; showSettingsHub=true },
            onStartVoiceSession = viewModel::startVoiceDj,
            onStopVoiceSession = viewModel::stopVoiceDj,
            onDismiss = {
                viewModel.stopVoiceDj()
                showVoiceDj = false
            }
        )
    }

    trackForPlaylistPicker?.let { track ->
        AddToPlaylistSheet(
            track = track,
            playlists = playlists,
            onSelectPlaylist = { playlistId ->
                viewModel.addTrackToPlaylist(playlistId, track)
                trackForPlaylistPicker = null
            },
            onCreateAndAdd = { name ->
                viewModel.createPlaylist(name, initialTrack = track)
                trackForPlaylistPicker = null
            },
            onDismiss = { trackForPlaylistPicker = null }
        )
    }
}
