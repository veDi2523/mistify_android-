package com.mystify.android.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MystifyMotionTest {
    @Test
    fun springSpecsMatchDesignConstants() {
        assertEquals(0.72f, MystifyMotion.SnappySpring.dampingRatio, 0.001f)
        assertEquals(500f, MystifyMotion.SnappySpring.stiffness, 0.001f)

        assertEquals(0.82f, MystifyMotion.FluidSpring.dampingRatio, 0.001f)
        assertEquals(300f, MystifyMotion.FluidSpring.stiffness, 0.001f)

        assertEquals(0.58f, MystifyMotion.PlayfulSpring.dampingRatio, 0.001f)
        assertEquals(380f, MystifyMotion.PlayfulSpring.stiffness, 0.001f)
    }

    @Test
    fun reducedMotionReturnsSnapSpec() {
        val spec = MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reducedMotion = true)
        assertTrue(spec is SnapSpec<Float>)
        val normal = MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reducedMotion = false)
        assertTrue(normal is SpringSpec<Float>)
    }

    @Test
    fun hardwareBlurGateMatchesApi31() {
        assertFalse(shouldUseHardwareBlur(sdkInt = 30))
        assertTrue(shouldUseHardwareBlur(sdkInt = 31))
    }
}
