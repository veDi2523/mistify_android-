package com.mystify.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mystify.android.core.LocalBackgroundMedia
import com.mystify.android.core.LocalMystifySettings
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import com.mystify.android.ui.theme.shouldUseHardwareBlur
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed ambient Liquid Glass backdrop supporting theme orbs, current track cover art,
 * or a user-picked custom image (with blur & dim controls and readable overlay scrim).
 */
@Composable
fun LiquidBackground(
    modifier: Modifier = Modifier,
    primaryColor: Color = LocalMystifyPalette.current.bgTop,
    secondaryColor: Color = LocalMystifyPalette.current.bgBottom,
    glowColor: Color = LocalMystifyPalette.current.bgGlow,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val settings = LocalMystifySettings.current
    val bgMedia = LocalBackgroundMedia.current
    val appearance = settings.appearance
    val perf = settings.performance

    val imageModel: Any? = when (appearance.backgroundSource) {
        "custom_image" -> bgMedia.customImagePath?.takeIf { it.isNotBlank() && File(it).exists() }?.let(::File)
        "cover_art" -> bgMedia.currentCoverUrl?.takeIf { it.isNotBlank() }
        else -> null
    }
    val hasImageBg = imageModel != null

    val allowGlow = perf.graphicsQuality != "off"
    val isFluid = appearance.backgroundMotion == "fluid"
    val animateDrift = !hasImageBg &&
        !reduced &&
        appearance.movingBackground &&
        appearance.layoutMode != "flat" &&
        allowGlow &&
        !perf.energySaver

    val animatedTop by animateColorAsState(
        targetValue = primaryColor,
        animationSpec = MystifyMotion.motionSpec(tween(900), reduced),
        label = "bgTop",
    )
    val animatedBottom by animateColorAsState(
        targetValue = secondaryColor,
        animationSpec = MystifyMotion.motionSpec(tween(900), reduced),
        label = "bgBottom",
    )
    val animatedGlow by animateColorAsState(
        targetValue = glowColor,
        animationSpec = MystifyMotion.motionSpec(tween(900), reduced),
        label = "bgGlow",
    )

    val phase = if (!animateDrift) {
        0.15f
    } else {
        val driftDurationMs = when {
            isFluid && perf.frameRateLimit == "90" -> 18_000
            isFluid -> 20_000
            else -> 32_000
        }
        val transition = rememberInfiniteTransition(label = "liquidDrift")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = driftDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "driftPhase",
        )
        value
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (appearance.layoutMode == "flat" && perf.graphicsQuality == "off") {
                    Brush.verticalGradient(colors = listOf(animatedBottom, animatedBottom))
                } else {
                    Brush.verticalGradient(colors = listOf(animatedTop, animatedBottom))
                },
            ),
    ) {
        if (hasImageBg) {
            val blurRadius = if (allowGlow && shouldUseHardwareBlur() && appearance.backgroundBlur > 0.02f) {
                (appearance.backgroundBlur * 28f).dp
            } else {
                0.dp
            }
            val dim = appearance.backgroundDim.coerceIn(0.15f, 0.88f)
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier),
            )
            // Gradient scrim keeps text & glass controls readable over bright or busy images.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = (dim * 0.85f).coerceIn(0.12f, 0.88f)),
                                animatedBottom.copy(alpha = (dim + 0.14f).coerceIn(0.28f, 0.94f)),
                            ),
                        ),
                    ),
            )
        } else if (allowGlow && appearance.layoutMode != "flat") {
            val amp = if (isFluid) 0.18f else 0.08f
            val alphaScale = if (perf.graphicsQuality == "medium") 0.65f else 1f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val orb1Center = Offset(
                    x = w * (0.28f + amp * cos(phase)),
                    y = h * (0.22f + (amp * 0.5f) * sin(phase)),
                )
                val orb2Center = Offset(
                    x = w * (0.76f + (amp * 0.85f) * sin(phase * 0.8f)),
                    y = h * (0.48f + (amp * 0.7f) * cos(phase * 0.8f)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(animatedGlow.copy(alpha = 0.42f * alphaScale), Color.Transparent),
                        center = orb1Center,
                        radius = w * (if (isFluid) 0.90f else 0.76f),
                    ),
                    center = orb1Center,
                    radius = w * (if (isFluid) 0.90f else 0.76f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(animatedTop.copy(alpha = 0.36f * alphaScale), Color.Transparent),
                        center = orb2Center,
                        radius = w * 0.78f,
                    ),
                    center = orb2Center,
                    radius = w * 0.78f,
                )
            }
        }
        content()
    }
}
