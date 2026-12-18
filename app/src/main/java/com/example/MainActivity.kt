package com.example

import android.Manifest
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
import com.example.ai.configureAppCheck
import com.example.data.Track
import com.example.ui.components.CoverArtLightboxDialog
import com.example.ui.components.MiniPlayerBar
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

        // Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent.takeUnless { it.action == Intent.ACTION_SEND })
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

    var destination by rememberSaveable { mutableStateOf(AppDestination.PLAYER) }
    var isFocusMode by rememberSaveable { mutableStateOf(false) }
    var showNowPlayingTools by rememberSaveable { mutableStateOf(false) }
    var showVoiceDj by rememberSaveable { mutableStateOf(false) }
    var showSettingsHub by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var searchModalTab by rememberSaveable { mutableStateOf<SearchModalTab?>(null) }
    var lightboxTrack by remember { mutableStateOf<Track?>(null) }
    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }

    if (destination != AppDestination.PLAYER) {
        BackHandler { destination = AppDestination.PLAYER }
    } else if (isFocusMode) {
        BackHandler { isFocusMode = false }
    }

    val recent by viewModel.recentTracks.collectAsStateWithLifecycle()
    var modalQuery by rememberSaveable { mutableStateOf("") }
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

    Box(modifier = Modifier.fillMaxSize()) {
        TometoOceanBackdrop()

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
            topBar = {
                TometoTopBar(
                    destination = destination,
                    isFocusMode = isFocusMode,
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    positionMs = playbackState.positionMs,
                    isDarkTheme = activePalette.isDark,
                    onSelectDestination = { destination = it },
                    onOpenSearch = {
                        searchModalTab = if (hasConnection(context)) SearchModalTab.ONLINE else SearchModalTab.LIBRARY
                    },
                    onToggleTheme = { viewModel.toggleDayNightTheme(activePalette.isDark) },
                    onOpenSettings = { showSettingsHub = true },
                    onTomatoPick = {
                        viewModel.pickTomatoSurprise()
                        destination = AppDestination.PLAYER
                    }
                )
            },
            bottomBar = {
                if (destination != AppDestination.PLAYER) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            onOpenNowPlaying = { destination = AppDestination.PLAYER },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onOpenVoiceDj = { showVoiceDj = true }
                        )
                    }
                }
            }
        ) { innerPadding ->
            when (destination) {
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
            selectedPaletteId = selectedPaletteId,
            activePalette = activePalette,
            isScanningDevice = isScanningDevice,
            onSelectPalette = viewModel::selectPalette,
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
            activeTab = tab,
            query = modalQuery,
            tracks = allTracks,
            playbackState = playbackState,
            onSelectTab = { searchModalTab = it },
            onQueryChange = { modalQuery = it },
            onPlayTrack = { track, queue ->
                viewModel.playTrack(track, queue)
                destination = AppDestination.PLAYER
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onAddToQueue = viewModel::addToQueueNext,
            onAddToPlaylist = { trackForPlaylistPicker = it },
            onOpenVoiceDj = { showVoiceDj = true },
            recent = recent,
            onExternalPlayback = viewModel::pauseForHandoff,
            onDismiss = { searchModalTab = null; modalQuery = "" }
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
        VoiceDjSheet(
            sessionState = voiceSessionState,
            eventLogs = voiceEventLogs,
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

@Composable
private fun TometoTopBar(
    destination: AppDestination,
    isFocusMode: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    isDarkTheme: Boolean,
    onSelectDestination: (AppDestination) -> Unit,
    onOpenSearch: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onTomatoPick: () -> Unit
) {
    val palette = LocalTometoPalette.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth >= 720.dp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1200.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Brand mark + "Tometo Player"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectDestination(AppDestination.PLAYER) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("brand_home_button")
            ) {
                TometoBrandLogo(
                    tint = palette.accent5,
                    modifier = Modifier.size(width = if (isWide) 36.dp else 28.dp, height = if (isWide) 33.dp else 25.dp)
                )
                if (isWide) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            letterSpacing = (-1.1).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.text15,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy((-4).dp)) {
                        Text(
                            text = "Tometo",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                letterSpacing = (-0.6).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.text15,
                            maxLines = 1
                        )
                        Text(
                            text = "Player",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                letterSpacing = (-0.2).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Glass Pill Nav (hidden in Focus Mode, matching `body.focus nav{display:none}`)
            if (!isFocusMode) {
                if (isWide) {
                    Surface(
                        shape = RoundedCornerShape(38.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(58.dp)
                            .shadow(10.dp, RoundedCornerShape(38.dp), ambientColor = palette.shadeShadow, spotColor = palette.shadeShadow)
                            .clip(RoundedCornerShape(38.dp))
                            .background(Brush.linearGradient(colors = palette.dockColors))
                            .border(1.dp, palette.glassStroke, RoundedCornerShape(38.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NavPillItem(
                                icon = Icons.Rounded.Album,
                                label = stringResource(R.string.nav_player),
                                selected = destination == AppDestination.PLAYER,
                                onClick = { onSelectDestination(AppDestination.PLAYER) },
                                testTag = "nav_player_button"
                            )
                            NavPillItem(
                                icon = Icons.Rounded.LibraryMusic,
                                label = stringResource(R.string.nav_library),
                                selected = destination == AppDestination.LIBRARY,
                                onClick = { onSelectDestination(AppDestination.LIBRARY) },
                                testTag = "nav_library_button"
                            )
                            NavPillItem(
                                icon = Icons.Rounded.Search,
                                label = stringResource(R.string.nav_search),
                                selected = false,
                                onClick = onOpenSearch,
                                testTag = "nav_search_button"
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (destination != AppDestination.PLAYER) {
                            IconButton(
                                onClick = { onSelectDestination(AppDestination.PLAYER) },
                                modifier = Modifier.testTag("nav_player_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = stringResource(R.string.nav_player),
                                    tint = palette.text15
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onSelectDestination(
                                    if (destination == AppDestination.LIBRARY) AppDestination.PLAYER else AppDestination.LIBRARY
                                )
                            },
                            modifier = Modifier.testTag("nav_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = stringResource(R.string.nav_library),
                                tint = if (destination == AppDestination.LIBRARY) palette.accent5 else palette.text15
                            )
                        }
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.testTag("nav_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.nav_search),
                                tint = palette.text15
                            )
                        }
                    }
                }
            }

            // Right tools: Theme Toggle, Settings Gear, Dancing Tomato Mascot
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isWide) 10.dp else 4.dp)
            ) {
                GlassToolIconButton(
                    icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                    showGlassShell = isWide,
                    onClick = onToggleTheme,
                    testTag = "top_bar_theme_toggle"
                )
                GlassToolIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    showGlassShell = isWide,
                    onClick = onOpenSettings,
                    testTag = "top_bar_settings_button"
                )
                TometoMascotButton(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionMs = positionMs,
                    onClick = onTomatoPick,
                    buttonSize = if (isWide) 52.dp else 48.dp
                )
            }
        }
    }
}

@Composable
private fun NavPillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalTometoPalette.current
    val pillModifier = if (selected) {
        Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.accent5.copy(alpha = 0.24f),
                        palette.accent5.copy(alpha = 0.08f)
                    )
                )
            )
            .border(1.dp, palette.accent5.copy(alpha = 0.28f), CircleShape)
    } else {
        Modifier
            .height(48.dp)
            .clip(CircleShape)
    }

    Row(
        modifier = pillModifier
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent5 else palette.textSecondary,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected) palette.accent5 else palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun GlassToolIconButton(
    icon: ImageVector,
    contentDescription: String,
    showGlassShell: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalTometoPalette.current
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        if (showGlassShell) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(colors = palette.dockColors))
                    .border(1.dp, palette.glassStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = palette.text15,
                    modifier = Modifier.size(21.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = palette.text15,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
