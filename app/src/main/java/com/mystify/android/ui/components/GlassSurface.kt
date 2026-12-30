package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.shouldUseHardwareBlur

/**
 * Translucent frosted glass container with a 1dp specular border.
 * Uses hardware blur only on API 31+ and falls back to layered translucent scrims on API 26–30.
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
    val useBlur = blurEnabled && shouldUseHardwareBlur()

    val baseBrush = Brush.verticalGradient(
        colors = listOf(
            palette.raised.copy(alpha = (tintAlpha + 0.12f).coerceAtMost(0.88f)),
            palette.panel.copy(alpha = tintAlpha.coerceIn(0.25f, 0.85f)),
        ),
    )

    val specularBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = highlightAlpha + 0.08f),
            Color.White.copy(alpha = highlightAlpha * 0.35f),
        ),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .border(width = 1.dp, brush = specularBorder, shape = shape),
    ) {
        if (useBlur) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blur(18.dp)
                    .background(baseBrush),
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(baseBrush),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        content()
    }
}
