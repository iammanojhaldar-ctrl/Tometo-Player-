package com.example

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import com.example.ui.components.FamilySharingPanel
import kotlinx.coroutines.launch
import com.example.ui.components.liquid
import androidx.compose.material3.TextButton
import androidx.core.net.toUri

import androidx.core.content.edit
import android.Manifest
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.drawWithContent
import com.example.ui.components.*
import com.example.ui.screens.Discover
import com.example.ui.screens.onlineState
import android.content.Intent
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.ui.components.hasConnection
import com.example.sources.MusicLinks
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ime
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
import com.example.data.LibraryFilter
import com.example.ui.components.CoverArtLightboxDialog
import com.example.ui.components.SettingsHubSheet
import com.example.ui.components.TometoBrandLogo
import com.example.ui.components.TometoMascotButton
import com.example.ui.components.TometoOceanBackdrop
import com.example.ui.components.SearchScreen
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.screens.AddToPlaylistSheet
import com.example.ui.screens.AudioToolsSheet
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
    private var openLive by mutableStateOf(false)
    private var callback by mutableStateOf<android.net.Uri?>(null)
    private var share by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLive = intent.action == com.example.ai.LiveService.OPEN
        if(intent.action == Intent.ACTION_VIEW) callback = intent.data
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") share = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openLive = savedInstanceState == null && intent.action == com.example.ai.LiveService.OPEN

        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            share = intent
        }

        if(savedInstanceState == null && intent.action == Intent.ACTION_VIEW) callback = intent.data
        enableEdgeToEdge()
        setContent {
            val viewModel: TometoPlayerViewModel = viewModel()
            LaunchedEffect(callback) { callback?.let { viewModel.cloud.finishLogin(it) }; callback=null }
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
                val cloud = viewModel.cloud
                LaunchedEffect(cloud.needsLogin, cloud.switching) {
                    if (cloud.needsLogin || cloud.switching) {
                        openLive = false
                        viewModel.stopVoiceDj()
                    }
                }
                if (cloud.switching) {
                    LaunchedEffect(Unit) {
                        startActivity(Intent(this@MainActivity, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    }
                } else if (cloud.needsLogin) Welcome(cloud)
                else TometoPlayerApp(
                    viewModel = viewModel,
                    selectedPaletteId = selectedPaletteId,
                    activePalette = activePalette,
                    openLive = openLive, onLiveOpened = { openLive = false },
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
    openLive: Boolean, onLiveOpened: () -> Unit,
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
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val voiceSessionState by viewModel.voiceSessionState.collectAsStateWithLifecycle()
    val voiceEventLogs by viewModel.voiceEventLogs.collectAsStateWithLifecycle()

    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showNowPlayingTools by rememberSaveable { mutableStateOf(false) }
    var showVoiceDj by rememberSaveable { mutableStateOf(false) }
    val hub = viewModel.musicAI
    var openHub by rememberSaveable { mutableStateOf(false) }
    var showSettingsHub by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }

    var lightboxTrack by remember { mutableStateOf<Track?>(null) }
    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }

    val online = onlineState()
    val privateMode by viewModel.privateMode.collectAsStateWithLifecycle()
    val counts by viewModel.popular.collectAsStateWithLifecycle()
    val historyIds by viewModel.historyIds.collectAsStateWithLifecycle()
    val history by viewModel.recentTracks.collectAsStateWithLifecycle()
    val recent=if(privateMode) emptyList() else history
    val profile = remember { context.getSharedPreferences("tometo_profile",android.content.Context.MODE_PRIVATE) }
    var showPet by remember { mutableStateOf(profile.getBoolean("pet",true)) }
    var roam by remember { mutableStateOf(profile.getBoolean("roam",true)) }
    var resetPet by rememberSaveable { mutableIntStateOf(0) }
    val homeList=rememberLazyListState()
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.roundToPx() }
    val atHero by remember(threshold) { derivedStateOf {
        homeList.firstVisibleItemIndex == 0 && homeList.firstVisibleItemScrollOffset < threshold
    } }
    val onCover = destination == AppDestination.HOME && atHero
    var beforePlayer by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var autoQuery by remember { mutableStateOf<String?>(null) }
    fun go(next:AppDestination) {
        if (next == AppDestination.HOME && destination == next) homeList.requestScrollToItem(0)
        if(next==AppDestination.PLAYER && destination!=next) beforePlayer=destination
        autoQuery=null
        destination=next
    }
    BackHandler(enabled=destination!=AppDestination.HOME) {
        go(if(destination==AppDestination.PLAYER) beforePlayer else AppDestination.HOME)
    }
    var modalQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.pendingSearch.collect { song ->
            if(song!=null) {
                viewModel.pendingSearch.value=null
                showVoiceDj=false
                showSettingsHub=false
                modalQuery=song
                go(AppDestination.SEARCH)
                autoQuery=song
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
            go(AppDestination.SEARCH)
        } else {
            android.widget.Toast.makeText(context, "Share a YouTube or Spotify link", android.widget.Toast.LENGTH_SHORT).show()
        }
        onConsumed()
    }
    val pendingDeletes = viewModel.removedLists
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
                "pet_on","pet_off" -> {showPet=cmd=="pet_on";profile.edit { putBoolean("pet",showPet) }}
                "roam_on","roam_off" -> {roam=cmd=="roam_on";profile.edit { putBoolean("roam",roam) }}
                else -> {
                    showVoiceDj=false;showSettingsHub=false;showNowPlayingTools=false
                    when(cmd) {
                        "home" -> go(AppDestination.HOME)
                        "files" -> go(AppDestination.LIBRARY)
                        "library" -> go(AppDestination.LIBRARY)
                        "queue" -> showQueueSheet=true
                        "tools" -> showNowPlayingTools=true
                        "settings","key_settings" -> { openHub=cmd=="key_settings";showSettingsHub=true }
                        "scan" -> {go(AppDestination.LIBRARY);triggerScanDevice()}
                        "import" -> {go(AppDestination.LIBRARY);triggerImportFiles()}
                        "backup","restore" -> {openHub=false;showSettingsHub=true}
                        "phone_settings" -> context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,("package:"+context.packageName).toUri()))
                    }
                }
            }
        }
    }
    // Animate only the incoming surface. Keeping two destinations alive duplicates media effects.
    val entrance = remember(destination) { Animatable(0f) }
    LaunchedEffect(entrance) { entrance.animateTo(1f,tween(210)) }
    val keyboardVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    val live = voiceSessionState is com.example.ai.VoiceSessionState.Active ||
        voiceSessionState is com.example.ai.VoiceSessionState.Connecting
    LaunchedEffect(openLive) {
        if (openLive) {
            if (live) {
                showSettingsHub=false
                showVoiceDj=true
            }
            onLiveOpened()
        }
    }
    val ocean = rememberGraphicsLayer()
    val backdrop = rememberGraphicsLayer()
    val search: (String) -> Unit = { q ->
        modalQuery=q
        go(AppDestination.SEARCH)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(com.example.ui.components.LocalOcean provides ocean) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                val pending = pendingDeletes.firstOrNull()
                if (pending != null) {
                    val accessibility = androidx.compose.ui.platform.LocalAccessibilityManager.current
                    LaunchedEffect(pending) {
                        val duration = accessibility?.calculateRecommendedTimeoutMillis(
                            8000L, containsText=true, containsControls=true) ?: 8000L
                        kotlinx.coroutines.delay(duration)
                        pendingDeletes.remove(pending)
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).liquid(palette,22.dp,true)
                        .padding(horizontal=16.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Playlist removed", Modifier.weight(1f),color=palette.text15)
                        TextButton({viewModel.undoDelete(pending)},Modifier.testTag("undo_playlist")) {
                            Text("Undo", color=palette.accent5)
                        }
                    }
                } else SnackbarHost(snackbarHostState) { data ->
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
            topBar = { Spacer(Modifier.fillMaxWidth().statusBarsPadding().height(66.dp)) },
            bottomBar = {
                if(destination!=AppDestination.PLAYER) FloatingDock(destination,backdrop,
                    playbackState,
                    ::go,viewModel::togglePlayPause,viewModel::skipNext,viewModel::toggleFavorite,hideMiniPlayer=keyboardVisible)
            }
        ) { innerPadding ->
            val top=innerPadding.calculateTopPadding()
            val bottom=innerPadding.calculateBottomPadding()
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val remaining=1f-entrance.value
                    alpha=1f-.28f*remaining
                    if (destination == AppDestination.PLAYER) {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .94f)
                        scaleX = 1f - .14f * remaining
                        scaleY = 1f - .34f * remaining
                    }
                    translationY=7.dp.toPx()*remaining
                }.drawWithContent {
                    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        drawContent()
                        return@drawWithContent
                    }
                    backdrop.record { this@drawWithContent.drawContent() }
                    drawLayer(backdrop)
                }) {
                    TometoOceanBackdrop(Modifier.drawWithContent {
                        if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                            ocean.record { this@drawWithContent.drawContent() }
                            drawLayer(ocean)
                        } else drawContent()
                    }, playing=playbackState.isPlaying)
                    when (destination) {
                AppDestination.SEARCH, AppDestination.TOMETO -> Box(
                    Modifier.fillMaxSize().padding(top=top,bottom=bottom).consumeWindowInsets(innerPadding)) {
                            SearchScreen(
                                hub=hub,
                                startSearch=autoQuery==modalQuery, handleAction=viewModel::typedAction,playRequest=viewModel::playRequest, findSong=viewModel::searchSong,
                                ai = destination==AppDestination.TOMETO, openLiveVoice = { showVoiceDj=true },
                                query = modalQuery,
                                tracks = allTracks,
                                playbackState = playbackState,
                                onLocal = { go(AppDestination.LIBRARY) },
                                onQueryChange = { autoQuery=null; modalQuery = it },
                                onPlayTrack = { track, queue ->
                                    viewModel.playTrack(track, queue)
                                    if(playbackState.isControllerReady) go(AppDestination.PLAYER)
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToQueue = viewModel::addToQueueNext,
                                onAddToPlaylist = { trackForPlaylistPicker = it },
                                live = live,
                                recent = recent,
                                onExternalPlayback = viewModel::pauseForHandoff,
                                getCachedSearch = viewModel::getCachedYouTubeSearch,
                                onCacheSearch = viewModel::cacheYouTubeSearch,
                            )
                }
                AppDestination.HOME -> Discover(allTracks,recent,if(privateMode) emptyList() else counts,playbackState,
                    online,{ search("") },
                    homeList,bottom,viewModel::playTrack,
                    { viewModel.updateSearchQuery(""); viewModel.selectFilter(LibraryFilter.DEVICE)
                        go(AppDestination.LIBRARY); triggerScanDevice() },Modifier.padding(top=top),
                    onResume = viewModel::resumeTrack,
                    onBrowseImports = { viewModel.updateSearchQuery(""); viewModel.selectFilter(LibraryFilter.IMPORTED); go(AppDestination.LIBRARY) })
                AppDestination.PLAYER -> {
                    NowPlayingScreen(
                        playbackState = playbackState,
                        bottomInsetPadding = PaddingValues(bottom=bottom),
                        onTimer=viewModel::setSleepTimer,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onSeekTo = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onOpenQueue = { showQueueSheet = true },
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                    )
                }

                AppDestination.LIBRARY -> {
                    LibraryScreen(
                        historyIds = if(privateMode) emptyList() else historyIds,
                        privateMode = privateMode,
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
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = { id ->
                            viewModel.deletePlaylist(id)
                        },
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                        onScanDeviceMusic = {
                            viewModel.updateSearchQuery("")
                            viewModel.selectFilter(com.example.data.LibraryFilter.DEVICE)
                            triggerScanDevice()
                        },
                        onImportAudioFiles = triggerImportFiles,
                        onFindSongs = { search("") },
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                        onRemoveImportedTrack = viewModel::removeImportedTrack
                    )
                }
                    }
                }
                Box(Modifier.fillMaxWidth()) {
                    AppHeader(destination,{go(AppDestination.HOME)},{go(beforePlayer)},
                        {openHub=false;showSettingsHub=true}, {
                            if (live || destination == AppDestination.TOMETO) showVoiceDj=true
                            else go(AppDestination.TOMETO)
                        },live,playbackState.currentTrack,{optionsTrack=it})
                    if(showPet && onCover && !showNowPlayingTools) {
                        PetLayer(playbackState,true,roam,top,bottom,resetPet,false)
                    }
                }
            }
        }
        }
        if (showNowPlayingTools) {
            AudioToolsSheet(
                playbackState = playbackState,
                onDismiss = { showNowPlayingTools = false },
                onSetSpeed = viewModel::setPlaybackSpeed,
                onSelectEqPreset = viewModel::selectEqPreset,
            )
        }
    }

    if (showSettingsHub) {
        SettingsHubSheet(
            family={ if(viewModel.cloud.email.isNotEmpty()) FamilySharingPanel(viewModel.cloud,hub) },
            account={ AccountPanel(viewModel.cloud,hub) },hub=hub,openHub=openHub,diagnostic={viewModel.diagnosticsForSettings()},
            selectedPaletteId = selectedPaletteId,
            activePalette = activePalette,
            onSelectPalette = viewModel::selectPalette,
            backup={exportLibrary.launch("Tometo-library.json")},
            restore={restoreLibrary.launch(arrayOf("application/json","text/plain"))},
            privateMode=privateMode,onPrivate=viewModel::setPrivate,
            roaming=roam,onRoaming={roam=it;profile.edit { putBoolean("roam",it) }},
            showPet=showPet,onPet={showPet=it;profile.edit { putBoolean("pet",it) }},
            onOpenNowPlayingTools = { showNowPlayingTools = true },
            onDismiss = { showSettingsHub = false }
        )
    }

    optionsTrack?.let { track ->
        TrackOptionsSheet(
            onViewCoverArt = { lightboxTrack = track },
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
        val notifications = androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) viewModel.startVoiceDj()
            else android.widget.Toast.makeText(context,"Allow notifications for background Live controls.",android.widget.Toast.LENGTH_LONG).show()
        }
        VoiceDjSheet(
            keyboard = {
                showVoiceDj=false
                go(AppDestination.TOMETO)
            },
            sessionState = voiceSessionState,
            eventLogs = voiceEventLogs,
            hasKey = hub.key.isNotBlank(),
            configureKey = { showVoiceDj=false; openHub=true; showSettingsHub=true },
            onStartVoiceSession = {
                if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else viewModel.startVoiceDj()
            },
            onStopVoiceSession = viewModel::stopVoiceDj,
            onDismiss = {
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
