package com.mystify.android.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mystify.android.core.CardDto
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.screens.DetailScreen
import com.mystify.android.ui.screens.HomeScreen
import com.mystify.android.ui.screens.LibraryScreen
import com.mystify.android.ui.screens.MorphingMiniPlayer
import com.mystify.android.ui.screens.NowPlayingOverlay
import com.mystify.android.ui.screens.SearchScreen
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

@Composable
fun MainScaffold(
    viewModel: AppViewModel,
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
    val commandError by viewModel.commandError.collectAsState()

    var activeTab by remember { mutableStateOf(MainTab.Home) }
    var activeDetailUri by remember { mutableStateOf<String?>(null) }

    val expansion = remember { Animatable(0f) }
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = expansion.value > 0.05f || activeDetailUri != null) {
        if (expansion.value > 0.05f) {
            scope.launch {
                expansion.animateTo(
                    0f,
                    MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                )
            }
        } else {
            activeDetailUri = null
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
                        onOpenCard = openCard,
                        bottomPadding = PaddingValues(bottom = bottomClearance),
                    )
                } else {
                    when (tab) {
                        MainTab.Home -> HomeScreen(
                            state = homeState,
                            onRetry = viewModel::loadHome,
                            onCardClick = openCard,
                            onToggleTheme = viewModel::togglePalettePreset,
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
                val errMsg = commandError
                if (errMsg != null) {
                    GlassSurface(
                        cornerRadius = 16.dp,
                        tintAlpha = 0.78f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(onClick = viewModel::clearCommandError),
                    ) {
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.ui.graphics.Color(0xFFFFB4B4),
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
            )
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
                    androidx.compose.animation.core.spring(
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
                            contentDescription = tab.label,
                            tint = if (selected) palette.accent else palette.muted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.accent else palette.muted,
                        )
                    }
                }
            }
        }
    }
}
