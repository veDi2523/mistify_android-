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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed ambient Liquid Glass backdrop that cross-fades smoothly between album-art
 * or theme colors and drifts soft glow orbs (paused when reduced motion is enabled).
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

    val phase = if (reduced) {
        0.15f
    } else {
        val transition = rememberInfiniteTransition(label = "liquidDrift")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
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
                Brush.verticalGradient(
                    colors = listOf(animatedTop, animatedBottom),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val orb1Center = Offset(
                x = w * (0.28f + 0.16f * cos(phase)),
                y = h * (0.22f + 0.08f * sin(phase)),
            )
            val orb2Center = Offset(
                x = w * (0.76f + 0.14f * sin(phase * 0.8f)),
                y = h * (0.48f + 0.12f * cos(phase * 0.8f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedGlow.copy(alpha = 0.42f), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.85f,
                ),
                center = orb1Center,
                radius = w * 0.85f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedTop.copy(alpha = 0.36f), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.78f,
                ),
                center = orb2Center,
                radius = w * 0.78f,
            )
        }
        content()
    }
}
