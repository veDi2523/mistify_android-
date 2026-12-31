package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.mystify.android.core.PlayerStateDto
import com.mystify.android.ui.components.ArtworkImage
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.components.formatDurationMs
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import com.mystify.android.ui.theme.springClickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Floating MiniPlayer bar that fluidly expands into the full-screen Now Playing sheet.
 */
@Composable
fun MorphingMiniPlayer(
    playerState: PlayerStateDto,
    positionProvider: () -> Long,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playerState.nowPlaying ?: return
    val palette = LocalMystifyPalette.current
    val density = LocalDensity.current
    val expandThresholdPx = remember(density) { with(density) { 40.dp.toPx() } }
    var posMs by remember(track.uri) { mutableLongStateOf(playerState.positionMs) }

    LaunchedEffect(playerState.playing, track.uri) {
        while (playerState.playing) {
            posMs = positionProvider()
            delay(250L)
        }
        posMs = positionProvider()
    }

    val progress = if (playerState.durationMs > 0) {
        (posMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(expandThresholdPx) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragCancel = { totalDrag = 0f },
                    onDragEnd = {
                        if (totalDrag < -expandThresholdPx) onExpand()
                        totalDrag = 0f
                    },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                )
            }
            .springClickable(pressedScale = 0.97f, onClick = onExpand),
        cornerRadius = 22.dp,
        tintAlpha = 0.68f,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    url = track.art.pick(200),
                    contentDescription = track.title,
                    cornerRadius = 12.dp,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artistNames,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (playerState.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playerState.playing) "Pause" else "Play",
                    tint = palette.text,
                    modifier = Modifier
                        .size(38.dp)
                        .springClickable(pressedScale = 0.85f, onClick = onTogglePause)
                        .padding(6.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.muted,
                    modifier = Modifier
                        .size(38.dp)
                        .springClickable(pressedScale = 0.85f, onClick = onNext)
                        .padding(6.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * Full-screen Liquid Glass Now Playing sheet with velocity-aware spring dismiss,
 * horizontal swipe cover-art track skipping, and dynamic cover-art color extraction.
 */
@Composable
fun NowPlayingOverlay(
    expansion: Float,
    playerState: PlayerStateDto,
    liked: Boolean,
    positionProvider: () -> Long,
    onDismiss: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenLyrics: () -> Unit = {},
    onOpenEq: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
) {
    val track = playerState.nowPlaying ?: return
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val settings = com.mystify.android.core.LocalMystifySettings.current
    val useArtColors = settings.appearance.dynamicAccentFromArt &&
        settings.performance.blurredArtwork &&
        settings.performance.graphicsQuality != "off"
    var dynamicTop by remember { mutableStateOf(palette.bgTop) }
    var dynamicGlow by remember { mutableStateOf(palette.bgGlow) }
    val artUrl = track.art.pick(settings.artworkTargetPx(640))

    LaunchedEffect(artUrl, palette, useArtColors) {
        dynamicTop = palette.bgTop
        dynamicGlow = palette.bgGlow
        if (!useArtColors || artUrl.isNullOrBlank()) return@LaunchedEffect
        try {
            val loader = SingletonImageLoader.get(context)
            val request = ImageRequest.Builder(context)
                .data(artUrl)
                .allowHardware(false)
                .build()
            val bmp = loader.execute(request).image?.toBitmap() ?: return@LaunchedEffect
            val (topColor, glowColor) = withContext(Dispatchers.Default) {
                val p = Palette.from(bmp).generate()
                val darkMuted = p.getDarkMutedColor(0)
                val vibrant = p.getVibrantColor(0)
                val top = if (darkMuted != 0) Color(darkMuted) else palette.bgTop
                val glow = if (vibrant != 0) Color(vibrant).copy(alpha = 0.55f) else palette.bgGlow
                top to glow
            }
            dynamicTop = topColor
            dynamicGlow = glowColor
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            dynamicTop = palette.bgTop
            dynamicGlow = palette.bgGlow
        }
    }

    var posMs by remember(track.uri) { mutableLongStateOf(playerState.positionMs) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerState.playing, track.uri, dragging) {
        while (playerState.playing && !dragging) {
            posMs = positionProvider()
            delay(200L)
        }
        if (!dragging) posMs = positionProvider()
    }

    val coverSwipeX = remember { Animatable(0f) }
    val dragDismissY = remember { Animatable(0f) }
    val dismissDistancePx = remember(density) { with(density) { 120.dp.toPx() } }
    val skipDistancePx = remember(density) { with(density) { 80.dp.toPx() } }

    LaunchedEffect(expansion) {
        if (expansion <= 0.02f && dragDismissY.value > 0f) {
            dragDismissY.snapTo(0f)
        }
    }

    val activeFraction = if (dragging) {
        dragFraction
    } else if (playerState.durationMs > 0) {
        (posMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val heartScale by animateFloatAsState(
        targetValue = if (liked) 1.18f else 1f,
        animationSpec = MystifyMotion.motionSpec(MystifyMotion.PlayfulSpring, reduced),
        label = "npHeartScale",
    )
    val playScale by animateFloatAsState(
        targetValue = if (playerState.playing) 1f else 0.94f,
        animationSpec = MystifyMotion.motionSpec(MystifyMotion.PlayfulSpring, reduced),
        label = "npPlayScale",
    )
    val shuffleTint by animateColorAsState(
        targetValue = if (playerState.shuffle) palette.accent else palette.muted,
        animationSpec = MystifyMotion.motionSpec(tween(200), reduced),
        label = "shuffleTint",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = expansion.coerceIn(0f, 1f)
                    translationY = (1f - expansion) * viewportHeightPx + dragDismissY.value
                }
                .pointerInput(dismissDistancePx) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragCancel = {
                            velocityTracker.resetTracking()
                            scope.launch {
                                dragDismissY.animateTo(
                                    0f,
                                    MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                                )
                            }
                        },
                        onDragEnd = {
                            val vy = velocityTracker.calculateVelocity().y
                            velocityTracker.resetTracking()
                            if (dragDismissY.value > dismissDistancePx || vy > 1200f) {
                                onDismiss()
                            } else {
                                scope.launch {
                                    dragDismissY.animateTo(
                                        0f,
                                        MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                                    )
                                }
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val next = (dragDismissY.value + dragAmount).coerceAtLeast(0f)
                            scope.launch { dragDismissY.snapTo(next) }
                        },
                    )
                },
        ) {
            LiquidBackground(
                primaryColor = dynamicTop,
                secondaryColor = palette.bgBottom,
                glowColor = dynamicGlow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Handle & Collapse row
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse",
                            tint = palette.text,
                            modifier = Modifier
                                .size(36.dp)
                                .springClickable(onClick = onDismiss)
                                .padding(4.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "PLAYING FROM",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                            )
                            Text(
                                text = playerState.contextLabel.ifBlank { "Mystify" },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.size(36.dp))
                    }

                    Spacer(Modifier.weight(0.6f))

                    // Swipeable Cover Art with spring tilt & settle
                    AnimatedContent(
                        targetState = track.uri to artUrl,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(initialScale = 0.92f)) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 1.04f))
                        },
                        label = "coverTransition",
                    ) { (targetUri, targetArtUrl) ->
                        ArtworkImage(
                            url = targetArtUrl,
                            contentDescription = track.title,
                            cornerRadius = 28.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .aspectRatio(1f)
                                .offset { IntOffset(coverSwipeX.value.roundToInt(), 0) }
                                .graphicsLayer {
                                    rotationZ = (coverSwipeX.value / 45f).coerceIn(-10f, 10f)
                                    val scale = if (playerState.playing) 1f else 0.93f
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .pointerInput(targetUri, skipDistancePx) {
                                    detectHorizontalDragGestures(
                                        onDragCancel = {
                                            scope.launch {
                                                coverSwipeX.animateTo(
                                                    0f,
                                                    MystifyMotion.motionSpec(MystifyMotion.PlayfulSpring, reduced),
                                                )
                                            }
                                        },
                                        onDragEnd = {
                                            val dx = coverSwipeX.value
                                            scope.launch {
                                                when {
                                                    dx < -skipDistancePx -> onNext()
                                                    dx > skipDistancePx -> onPrevious()
                                                }
                                                coverSwipeX.animateTo(
                                                    0f,
                                                    MystifyMotion.motionSpec(MystifyMotion.PlayfulSpring, reduced),
                                                )
                                            }
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            scope.launch { coverSwipeX.snapTo(coverSwipeX.value + dragAmount) }
                                        },
                                    )
                                },
                        )
                    }

                Spacer(Modifier.weight(0.7f))

                // Title / Artist / Like row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.artistNames,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .springClickable(pressedScale = 0.85f, onClick = onAddToPlaylist),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = palette.text,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer {
                                scaleX = heartScale
                                scaleY = heartScale
                            }
                            .springClickable(pressedScale = 0.85f, onClick = onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Toggle like",
                            tint = if (liked) palette.accent else palette.text,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Seek bar with tabular timestamps
                Slider(
                    value = activeFraction,
                    onValueChange = {
                        dragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        onSeekMs((dragFraction * playerState.durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = palette.text,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = formatDurationMs(
                            if (dragging) (dragFraction * playerState.durationMs).toLong() else posMs,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatDurationMs(playerState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                }

                val playbackError = playerState.error?.takeIf { it.isNotBlank() }
                if (playbackError != null) {
                    Spacer(Modifier.height(10.dp))
                    GlassSurface(
                        cornerRadius = 14.dp,
                        tintAlpha = 0.82f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(onClick = onTogglePause),
                    ) {
                        Text(
                            text = "$playbackError  ·  Tap to retry",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFB4B4),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Spacer(Modifier.height(18.dp))
                }

                // Main transport controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = shuffleTint,
                        modifier = Modifier
                            .size(44.dp)
                            .springClickable(onClick = onToggleShuffle)
                            .padding(9.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = palette.text,
                        modifier = Modifier
                            .size(56.dp)
                            .springClickable(pressedScale = 0.86f, onClick = onPrevious)
                            .padding(6.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
                            .background(palette.accent)
                            .springClickable(pressedScale = 0.9f, onClick = onTogglePause),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = playerState.playing,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.7f) + fadeIn(tween(140))) togetherWith
                                    (scaleOut(targetScale = 0.7f) + fadeOut(tween(120)))
                            },
                            label = "playPauseIcon",
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) "Pause" else "Play",
                                tint = Color(0xFF061014),
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = palette.text,
                        modifier = Modifier
                            .size(56.dp)
                            .springClickable(pressedScale = 0.86f, onClick = onNext)
                            .padding(6.dp),
                    )
                    Icon(
                        imageVector = if (playerState.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playerState.repeat == "off") palette.muted else palette.accent,
                        modifier = Modifier
                            .size(44.dp)
                            .springClickable(onClick = onCycleRepeat)
                            .padding(9.dp),
                    )
                }

                if (playerState.formatLabel.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    GlassSurface(shape = CircleShape, tintAlpha = 0.45f) {
                        Text(
                            text = playerState.formatLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NowPlayingActionPill("Lyrics", onOpenLyrics, Modifier.weight(1f))
                    NowPlayingActionPill("EQ & Key", onOpenEq, Modifier.weight(1f))
                    NowPlayingActionPill("Queue", onOpenQueue, Modifier.weight(1f))
                    NowPlayingActionPill("Cast", onOpenDevices, Modifier.weight(1f))
                }

                Spacer(Modifier.weight(0.3f))
                }
            }
        }
    }
}

@Composable
private fun NowPlayingActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMystifyPalette.current
    GlassSurface(
        shape = CircleShape,
        tintAlpha = 0.5f,
        modifier = modifier.springClickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.text,
            )
        }
    }
}
