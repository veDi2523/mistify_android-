package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.core.LocalMystifySettings
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.shouldUseHardwareBlur

/**
 * Translucent frosted glass container with layered sheen and a 1dp specular border.
 * Honors user layout mode (`liquid` / `flat`), graphics quality, energy saver, and glass sliders.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    tintAlpha: Float = 0.54f,
    highlightAlpha: Float = 0.16f,
    blurEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val settings = LocalMystifySettings.current
    val appearance = settings.appearance
    val perf = settings.performance

    val useGlass = blurEnabled && settings.shouldAnimateGlass()
    // Scale caller tintAlpha relative to the default 0.54f glassOpacity slider.
    val opacityScale = (appearance.glassOpacity / 0.54f).coerceIn(0.46f, 1.65f)
    val scaledAlpha = (tintAlpha * opacityScale).coerceIn(0.24f, 0.96f)
    val effectiveAlpha = when {
        appearance.layoutMode == "flat" || perf.graphicsQuality == "off" -> 0.94f
        perf.energySaver -> (scaledAlpha + 0.14f).coerceAtMost(0.92f)
        useGlass && shouldUseHardwareBlur() -> scaledAlpha
        else -> (scaledAlpha + 0.08f).coerceAtMost(0.88f)
    }

    val blurFactor = if (useGlass) appearance.glassBlur.coerceIn(0f, 1f) else 0f
    val borderScale = (appearance.glassTint / 0.16f).coerceIn(0f, 2.5f)
    val effectiveHighlight = if (useGlass) (highlightAlpha * borderScale).coerceIn(0f, 0.45f) else 0.06f

    val baseBrush = Brush.verticalGradient(
        colors = listOf(
            palette.raised.copy(alpha = (effectiveAlpha + 0.10f * blurFactor).coerceAtMost(0.97f)),
            palette.panel.copy(alpha = effectiveAlpha.coerceIn(0.24f, 0.96f)),
        ),
    )

    val specularBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (effectiveHighlight + 0.06f * blurFactor).coerceAtMost(0.55f)),
            Color.White.copy(alpha = (effectiveHighlight * 0.35f).coerceAtMost(0.25f)),
        ),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .border(width = 1.dp, brush = specularBorder, shape = shape),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(baseBrush),
        )
        if (useGlass && blurFactor > 0.05f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.08f * blurFactor),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        content()
    }
}
