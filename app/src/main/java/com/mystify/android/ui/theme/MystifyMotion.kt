package com.mystify.android.ui.theme

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Shared physics-based spring motion vocabulary for Mystify Android.
 */
object MystifyMotion {
    /** Button presses, toggles, chip selection, heart bounce, pill indicator slides. */
    val SnappySpring: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 500f,
    )

    /** Mini-player <-> Now Playing expansion, bottom sheets, nav transitions, card expand. */
    val FluidSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 300f,
    )

    /** Like heart pop, play/pause icon morph, cover-art bounce on track skip. */
    val PlayfulSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.58f,
        stiffness = 380f,
    )

    /** Returns a snap spec when reduced motion is enabled, otherwise the given spring. */
    fun <T> motionSpec(spec: AnimationSpec<T>, reducedMotion: Boolean): AnimationSpec<T> {
        return if (reducedMotion) snap() else spec
    }

    fun isReducedMotion(context: Context): Boolean {
        return try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

val LocalReducedMotion = staticCompositionLocalOf { false }

/** API 31+ (Android 12) supports hardware-accelerated RenderEffect blur. */
fun shouldUseHardwareBlur(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= 31

@Composable
fun ProvideReducedMotion(
    forceReduce: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemReduced = remember(context) { MystifyMotion.isReducedMotion(context) }
    CompositionLocalProvider(LocalReducedMotion provides (systemReduced || forceReduce), content = content)
}

/**
 * Elastic spring press scale with subtle haptic feedback on click.
 */
fun Modifier.springClickable(
    pressedScale: Float = 0.95f,
    haptic: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = MystifyMotion.motionSpec(MystifyMotion.SnappySpring, reduced),
        label = "springPressScale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
        ) {
            if (haptic) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}
