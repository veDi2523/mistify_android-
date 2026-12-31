package com.mystify.android.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mystify.android.core.AppLanguage
import com.mystify.android.core.CardDto
import com.mystify.android.core.I18n
import com.mystify.android.core.StatsSummary
import com.mystify.android.core.TrackDto
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.screens.DetailScreen
import com.mystify.android.ui.screens.DevicesJamSheet
import com.mystify.android.ui.screens.EqualizerSheet
import com.mystify.android.ui.screens.HomeScreen
import com.mystify.android.ui.screens.LibraryScreen
import com.mystify.android.ui.screens.LocalMusicSheet
import com.mystify.android.ui.screens.LyricsSheet
import com.mystify.android.ui.screens.MorphingMiniPlayer
import com.mystify.android.ui.screens.NowPlayingOverlay
import com.mystify.android.ui.screens.QueueSheet
import com.mystify.android.ui.screens.SearchScreen
import com.mystify.android.ui.screens.SettingsThemesSheet
import com.mystify.android.ui.screens.StatsSheet
import com.mystify.android.ui.state.AppViewModel
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import com.mystify.android.ui.theme.springClickable
import kotlinx.coroutines.launch

enum class MainTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Search("Search", Icons.Rounded.Search),
    Library("Library", Icons.Rounded.LibraryMusic),
}

private enum class ActiveSheet {
    Lyrics,
    Equalizer,
    Queue,
    Settings,
    Devices,
    LocalMusic,
    Stats,
    AddToPlaylist,
}

@Composable
fun MainScaffold(
    viewModel: AppViewModel,
    activeLanguage: AppLanguage,
    isOffline: Boolean,
    hasAudioPermission: Boolean,
    localTracks: List<TrackDto>,
    statsSummary: StatsSummary,
    onSelectLanguage: (String) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onClearBackgroundImage: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRescanLocalMusic: () -> Unit,
    onRefreshStats: () -> Unit,
    onClearStats: () -> Unit,
    onCopyDebugInfo: () -> Unit,
    onEnsurePlaybackService: () -> Unit,
) {
    val homeState by viewModel.homeState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val libraryState by viewModel.libraryState.collectAsState()
    val gridMode by viewModel.libraryGridMode.collectAsState()
    val detailState by viewModel.detailState.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val likedUris by viewModel.likedUris.collectAsState()
    val savedLibraryUris by viewModel.savedLibraryUris.collectAsState()
    val commandError by viewModel.commandError.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val lyricsOffsets by viewModel.lyricsOffsets.collectAsState()
    val eqConfig by viewModel.eqConfig.collectAsState()
    val eqPresetIdx by viewModel.eqPresetIndex.collectAsState()
    val eqProMode by viewModel.eqProMode.collectAsState()
    val queueItems by viewModel.queueItems.collectAsState()
    val shuffleMode by viewModel.shuffleMode.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val devicesStatus by viewModel.devicesStatus.collectAsState()
    val palette by viewModel.palette.collectAsState()

    var activeTab by remember { mutableStateOf(MainTab.Home) }
    var activeDetailUri by remember { mutableStateOf<String?>(null) }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }
    var pendingPlaylistTrack by remember { mutableStateOf<TrackDto?>(null) }

    androidx.compose.runtime.LaunchedEffect(activeSheet, playerState.nowPlaying?.uri) {
        if (activeSheet == ActiveSheet.Lyrics && playerState.nowPlaying != null) {
            viewModel.loadLyricsForCurrent()
        }
    }
    androidx.compose.runtime.LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            kotlinx.coroutines.delay(2400L)
            viewModel.clearStatusBanner()
        }
    }

    val expansion = remember { Animatable(0f) }
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = activeSheet != null || expansion.value > 0.05f || activeDetailUri != null) {
        when {
            activeSheet != null -> activeSheet = null
            expansion.value > 0.05f -> scope.launch {
                expansion.animateTo(
                    0f,
                    MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                )
            }
            else -> activeDetailUri = null
        }
    }

    val openCard: (CardDto) -> Unit = { card ->
        if (card.track != null) {
            onEnsurePlaybackService()
            viewModel.playTrack(card.track)
        } else if (card.uri.isNotBlank()) {
            activeDetailUri = card.uri
            viewModel.openDetail(card.uri)
        }
    }

    val bottomClearance = if (playerState.nowPlaying != null) 168.dp else 94.dp

    LiquidBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            AnimatedContent(
                targetState = activeDetailUri to activeTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "mainContent",
                modifier = Modifier.fillMaxSize(),
            ) { (detailUri, tab) ->
                if (detailUri != null) {
                    DetailScreen(
                        state = detailState,
                        playingTrackUri = playerState.nowPlaying?.uri,
                        likedUris = likedUris,
                        savedLibraryUris = savedLibraryUris,
                        onBack = { activeDetailUri = null },
                        onRetry = { viewModel.openDetail(detailUri) },
                        onPlayTracks = { label, uri, tracks, start ->
                            onEnsurePlaybackService()
                            viewModel.playContext(label, uri, tracks, start)
                        },
                        onShufflePlay = { label, uri, tracks ->
                            onEnsurePlaybackService()
                            viewModel.playContext(label, uri, tracks.shuffled(), 0)
                        },
                        onToggleLike = viewModel::toggleLike,
                        onToggleSaveEntity = viewModel::toggleSaveEntity,
                        onAddToPlaylist = { track ->
                            pendingPlaylistTrack = track
                            activeSheet = ActiveSheet.AddToPlaylist
                        },
                        onOpenCard = openCard,
                        bottomPadding = PaddingValues(bottom = bottomClearance),
                    )
                } else {
                    when (tab) {
                        MainTab.Home -> HomeScreen(
                            state = homeState,
                            onRetry = viewModel::loadHome,
                            onCardClick = openCard,
                            onToggleTheme = { activeSheet = ActiveSheet.Settings },
                            bottomPadding = PaddingValues(bottom = bottomClearance),
                        )
                        MainTab.Search -> SearchScreen(
                            query = searchQuery,
                            state = searchState,
                            playingTrackUri = playerState.nowPlaying?.uri,
                            likedUris = likedUris,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            onTrackClick = {
                                onEnsurePlaybackService()
                                viewModel.playTrack(it)
                            },
                            onCardClick = openCard,
                            onToggleLike = viewModel::toggleLike,
                            onAddToPlaylist = { track ->
                                pendingPlaylistTrack = track
                                activeSheet = ActiveSheet.AddToPlaylist
                            },
                            bottomPadding = PaddingValues(bottom = bottomClearance),
                        )
                        MainTab.Library -> LibraryScreen(
                            state = libraryState,
                            gridMode = gridMode,
                            onToggleGridMode = viewModel::toggleLibraryGridMode,
                            onItemClick = { uri ->
                                activeDetailUri = uri
                                viewModel.openDetail(uri)
                            },
                            onRetry = viewModel::loadLibrary,
                            onLogout = viewModel::logout,
                            bottomPadding = PaddingValues(bottom = bottomClearance),
                        )
                    }
                }
            }

            // Floating MiniPlayer + Glass Bottom Navigation
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val bannerMsg = statusBanner
                if (bannerMsg != null) {
                    GlassSurface(
                        cornerRadius = 16.dp,
                        tintAlpha = 0.80f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(onClick = viewModel::clearStatusBanner),
                    ) {
                        Text(
                            text = bannerMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                val playbackErr = playerState.error?.takeIf { it.isNotBlank() }
                val errMsg = commandError ?: playbackErr
                if (errMsg != null) {
                    GlassSurface(
                        cornerRadius = 16.dp,
                        tintAlpha = 0.84f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(
                                onClick = {
                                    if (commandError != null) {
                                        viewModel.clearCommandError()
                                    } else {
                                        onEnsurePlaybackService()
                                        viewModel.retryCurrentTrack()
                                    }
                                },
                            ),
                    ) {
                        Text(
                            text = if (commandError == null && playbackErr != null) {
                                "$errMsg  ·  Tap to retry"
                            } else {
                                errMsg
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFB4B4),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                if (playerState.nowPlaying != null) {
                    MorphingMiniPlayer(
                        playerState = playerState,
                        positionProvider = viewModel::positionMs,
                        onTogglePause = {
                            onEnsurePlaybackService()
                            viewModel.togglePause()
                        },
                        onNext = viewModel::next,
                        onExpand = {
                            scope.launch {
                                expansion.animateTo(
                                    1f,
                                    MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                                )
                            }
                        },
                    )
                }
                FloatingGlassBottomBar(
                    activeTab = activeTab,
                    onSelectTab = { tab ->
                        activeTab = tab
                        activeDetailUri = null
                    },
                )
            }
        }

        if (expansion.value > 0.01f && playerState.nowPlaying != null) {
            NowPlayingOverlay(
                expansion = expansion.value,
                playerState = playerState,
                liked = playerState.nowPlaying?.uri?.let { it in likedUris } ?: false,
                positionProvider = viewModel::positionMs,
                onDismiss = {
                    scope.launch {
                        expansion.animateTo(
                            0f,
                            MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                        )
                    }
                },
                onTogglePause = {
                    onEnsurePlaybackService()
                    viewModel.togglePause()
                },
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onSeekMs = viewModel::seekMs,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeat,
                onToggleLike = { playerState.nowPlaying?.uri?.let(viewModel::toggleLike) },
                onOpenLyrics = {
                    viewModel.loadLyricsForCurrent()
                    activeSheet = ActiveSheet.Lyrics
                },
                onOpenEq = { activeSheet = ActiveSheet.Equalizer },
                onOpenQueue = {
                    viewModel.refreshQueue()
                    activeSheet = ActiveSheet.Queue
                },
                onOpenDevices = { activeSheet = ActiveSheet.Devices },
                onAddToPlaylist = {
                    playerState.nowPlaying?.let { track ->
                        pendingPlaylistTrack = track
                        activeSheet = ActiveSheet.AddToPlaylist
                    }
                },
            )
        }

        // Phase 2 & 3 Modal Glass Sheets with spring slide-in/out
        AnimatedVisibility(
            visible = activeSheet != null,
            enter = slideInVertically(
                animationSpec = if (reduced) {
                    androidx.compose.animation.core.snap()
                } else {
                    spring(dampingRatio = 0.82f, stiffness = 320f)
                },
                initialOffsetY = { it },
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                animationSpec = if (reduced) {
                    androidx.compose.animation.core.snap()
                } else {
                    spring(dampingRatio = 0.85f, stiffness = 360f)
                },
                targetOffsetY = { it },
            ) + fadeOut(tween(150)),
        ) {
            val currentUri = playerState.nowPlaying?.uri.orEmpty()
            when (activeSheet) {
                ActiveSheet.Lyrics -> LyricsSheet(
                    trackTitle = playerState.nowPlaying?.title.orEmpty(),
                    lyricsState = lyricsState,
                    timingOffsetMs = lyricsOffsets[currentUri] ?: 0L,
                    playing = playerState.playing,
                    positionProvider = viewModel::positionMs,
                    onAdjustOffset = { delta -> viewModel.adjustLyricOffset(currentUri, delta) },
                    onSeekMs = viewModel::seekMs,
                    onRetry = viewModel::loadLyricsForCurrent,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.AddToPlaylist -> {
                    val track = pendingPlaylistTrack ?: playerState.nowPlaying
                    val playlists = (libraryState as? com.mystify.android.ui.state.UiState.Ready)?.data?.items
                        ?.filter { it.kind.equals("Playlist", ignoreCase = true) || it.uri.startsWith("spotify:playlist:") }
                        .orEmpty()
                    if (track != null) {
                        com.mystify.android.ui.screens.AddToPlaylistSheet(
                            track = track,
                            playlists = playlists,
                            onSelectPlaylist = { playlistUri, playlistName ->
                                viewModel.addTrackToPlaylist(playlistUri, playlistName, track.uri)
                                activeSheet = null
                            },
                            onCreatePlaylist = { name ->
                                viewModel.createPlaylistAndAdd(name, track.uri)
                                activeSheet = null
                            },
                            onDismiss = { activeSheet = null },
                        )
                    }
                }
                ActiveSheet.Equalizer -> EqualizerSheet(
                    eqConfig = eqConfig,
                    selectedPreset = eqPresetIdx,
                    proMode = eqProMode,
                    playing = playerState.playing,
                    spectrumReader = viewModel::readSpectrum,
                    onTogglePro = viewModel::toggleEqProMode,
                    onUpdateEq = viewModel::updateEq,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.Queue -> QueueSheet(
                    items = queueItems,
                    shuffleMode = shuffleMode,
                    onSelectShuffleMode = viewModel::setShuffleMode,
                    onPlayUpcoming = viewModel::playUpcoming,
                    onMoveUpcoming = viewModel::moveUpcoming,
                    onClearUpcoming = viewModel::clearUpcoming,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.Settings -> SettingsThemesSheet(
                    selectedThemeId = palette.id,
                    settings = settings,
                    activeLanguage = activeLanguage,
                    isOffline = isOffline,
                    onSelectTheme = viewModel::selectTheme,
                    onUpdateAudio = viewModel::updateAudio,
                    onUpdateAppearance = viewModel::updateAppearance,
                    onUpdatePerformance = viewModel::updatePerformance,
                    onResetGlass = viewModel::resetGlass,
                    onPickBackgroundImage = onPickBackgroundImage,
                    onClearBackgroundImage = onClearBackgroundImage,
                    onSelectLanguage = onSelectLanguage,
                    onOpenEqualizer = { activeSheet = ActiveSheet.Equalizer },
                    onOpenDevicesCast = { activeSheet = ActiveSheet.Devices },
                    onOpenLocalMusic = {
                        if (hasAudioPermission) onRescanLocalMusic()
                        activeSheet = ActiveSheet.LocalMusic
                    },
                    onOpenStats = {
                        onRefreshStats()
                        activeSheet = ActiveSheet.Stats
                    },
                    onCopyDebugInfo = onCopyDebugInfo,
                    currentFormatLabel = playerState.formatLabel,
                    onReloadCurrentTrack = if (playerState.nowPlaying != null) {
                        {
                            onEnsurePlaybackService()
                            viewModel.reloadCurrentTrack()
                        }
                    } else null,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.Devices -> DevicesJamSheet(
                    statusMessage = devicesStatus,
                    onResolveJamLink = viewModel::resolveJamLink,
                    onScanCastDevices = viewModel::scanCastSpeakers,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.LocalMusic -> LocalMusicSheet(
                    tracks = localTracks,
                    hasPermission = hasAudioPermission,
                    playingTrackUri = playerState.nowPlaying?.uri,
                    likedUris = likedUris,
                    onRequestPermission = onRequestAudioPermission,
                    onRescan = onRescanLocalMusic,
                    onPlayTracks = { tracks, idx ->
                        onEnsurePlaybackService()
                        viewModel.playContext("Local Music", "spotify:local:all", tracks, idx)
                    },
                    onToggleLike = viewModel::toggleLike,
                    onDismiss = { activeSheet = null },
                )
                ActiveSheet.Stats -> StatsSheet(
                    summary = statsSummary,
                    onClearHistory = onClearStats,
                    onDismiss = { activeSheet = null },
                )
                null -> Unit
            }
        }
    }
}

@Composable
private fun FloatingGlassBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = CircleShape,
        tintAlpha = 0.66f,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
        ) {
            val tabWidth = maxWidth / MainTab.entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * activeTab.ordinal,
                animationSpec = MystifyMotion.motionSpec(
                    spring(
                        dampingRatio = MystifyMotion.SnappySpring.dampingRatio,
                        stiffness = MystifyMotion.SnappySpring.stiffness,
                    ),
                    reduced,
                ),
                label = "navPillOffset",
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.22f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .springClickable(pressedScale = 0.92f) { onSelectTab(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = I18n.tr(tab.label),
                            tint = if (selected) palette.accent else palette.muted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = I18n.tr(tab.label),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.accent else palette.muted,
                        )
                    }
                }
            }
        }
    }
}
