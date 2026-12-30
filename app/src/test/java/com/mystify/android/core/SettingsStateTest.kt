package com.mystify.android.core

import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStateTest {

    @Test
    fun clamping_enforces_valid_ranges_and_fallbacks() {
        val raw = MystifySettings(
            audio = AudioSettings(
                streamingQualityIndex = 99,
                volumeLevel = "invalid",
                crossfadeSecs = 0,
                shuffleMode = "unknown",
                audioCacheLimitMb = 99999,
            ),
            appearance = AppearanceSettings(
                layoutMode = "other",
                autoThemeMode = "other",
                dayStartHour = 30,
                nightStartHour = -2,
                backgroundMotion = "weird",
                glassBlur = 2.0f,
                glassOpacity = 0.01f,
                glassTint = 5.0f,
                visualizerColorMode = "neon",
                coverShape = "hex",
            ),
            performance = PerformanceSettings(
                graphicsQuality = "ultra",
                artworkQuality = "8k",
                frameRateLimit = "144",
            ),
        ).clamped()

        assertEquals(5, raw.audio.streamingQualityIndex)
        assertEquals("normal", raw.audio.volumeLevel)
        assertEquals(1, raw.audio.crossfadeSecs)
        assertEquals("random", raw.audio.shuffleMode)
        assertEquals(4096, raw.audio.audioCacheLimitMb)

        assertEquals("liquid", raw.appearance.layoutMode)
        assertEquals("manual", raw.appearance.autoThemeMode)
        assertEquals(23, raw.appearance.dayStartHour)
        assertEquals(0, raw.appearance.nightStartHour)
        assertEquals("fluid", raw.appearance.backgroundMotion)
        assertEquals(1f, raw.appearance.glassBlur, 0.001f)
        assertEquals(0.25f, raw.appearance.glassOpacity, 0.001f)
        assertEquals(0.40f, raw.appearance.glassTint, 0.001f)
        assertEquals("accent", raw.appearance.visualizerColorMode)
        assertEquals("rounded", raw.appearance.coverShape)

        assertEquals("maximum", raw.performance.graphicsQuality)
        assertEquals("default", raw.performance.artworkQuality)
        assertEquals("adaptive", raw.performance.frameRateLimit)
    }

    @Test
    fun artwork_target_px_respects_quality_preset() {
        assertEquals(240, MystifySettings(performance = PerformanceSettings(artworkQuality = "low")).artworkTargetPx(640))
        assertEquals(640, MystifySettings(performance = PerformanceSettings(artworkQuality = "default")).artworkTargetPx(640))
        assertEquals(1200, MystifySettings(performance = PerformanceSettings(artworkQuality = "highest")).artworkTargetPx(640))
        assertEquals(200, MystifySettings(performance = PerformanceSettings(artworkQuality = "highest")).artworkTargetPx(200))
    }

    @Test
    fun frame_delay_and_glass_flags_honor_energy_saver_and_graphics_off() {
        val saver = MystifySettings(performance = PerformanceSettings(energySaver = true))
        assertEquals(33L, saver.effectiveFrameDelayMs())
        assertFalse(saver.shouldAnimateGlass())

        val ninety = MystifySettings(performance = PerformanceSettings(frameRateLimit = "90"))
        assertEquals(11L, ninety.effectiveFrameDelayMs())
        assertTrue(ninety.shouldAnimateGlass())

        val flat = MystifySettings(appearance = AppearanceSettings(layoutMode = "flat"))
        assertFalse(flat.shouldAnimateGlass())

        val off = MystifySettings(performance = PerformanceSettings(graphicsQuality = "off"))
        assertFalse(off.shouldAnimateGlass())
        assertTrue(off.shouldReduceMotion(systemReduced = false))
    }

    @Test
    fun reduce_motion_combines_system_user_and_graphics_off() {
        val defaults = MystifySettings()
        assertFalse(defaults.shouldReduceMotion(systemReduced = false))
        assertTrue(defaults.shouldReduceMotion(systemReduced = true))
        assertTrue(MystifySettings(performance = PerformanceSettings(reduceMotion = true)).shouldReduceMotion(false))
        assertTrue(MystifySettings(performance = PerformanceSettings(graphicsQuality = "off")).shouldReduceMotion(false))
    }

    @Test
    fun scheduled_theme_resolves_day_and_night_hours() {
        val scheduled = MystifySettings(
            appearance = AppearanceSettings(
                autoThemeMode = "schedule",
                dayThemeId = "daylight",
                nightThemeId = "aurora",
                dayStartHour = 7,
                nightStartHour = 19,
            ),
        )
        assertEquals("daylight", scheduled.scheduledThemeId("dusk", hourOfDay = 12))
        assertEquals("aurora", scheduled.scheduledThemeId("dusk", hourOfDay = 22))
        assertEquals("aurora", scheduled.scheduledThemeId("dusk", hourOfDay = 5))
    }

    @Test
    fun audio_settings_dto_json_matches_rust_camel_case_fields() {
        val dto = AudioSettings(
            streamingQualityIndex = 5,
            normalizeVolume = true,
            volumeLevel = "loud",
            crossfadeEnabled = true,
            crossfadeSecs = 8,
            smartCrossfade = false,
            gaplessPlayback = true,
            autoAdvance = false,
            shuffleMode = "balanced",
            keepQueue = true,
            pauseOnDisconnect = false,
        ).toBridgeDto()
        val encoded = commandJson.encodeToString(dto)
        assertTrue(encoded.contains("\"streamingQualityIndex\":5"))
        assertTrue(encoded.contains("\"volumeLevel\":\"loud\""))
        assertTrue(encoded.contains("\"crossfadeSecs\":8"))
        assertTrue(encoded.contains("\"shuffleMode\":\"balanced\""))
        assertTrue(encoded.contains("\"pauseOnDisconnect\":false"))
    }

    @Test
    fun background_source_and_blur_dim_are_clamped() {
        val bad = AppearanceSettings(
            backgroundSource = "invalid",
            customBackgroundPath = "   ",
            backgroundBlur = 4f,
            backgroundDim = 0.01f,
        ).clamped()
        assertEquals("theme", bad.backgroundSource)
        assertEquals(null, bad.customBackgroundPath)
        assertEquals(1f, bad.backgroundBlur, 0.001f)
        assertEquals(0.15f, bad.backgroundDim, 0.001f)

        val good = AppearanceSettings(
            backgroundSource = "custom_image",
            customBackgroundPath = "/data/user/0/bg.jpg",
            backgroundBlur = 0.5f,
            backgroundDim = 0.7f,
        ).clamped()
        assertEquals("custom_image", good.backgroundSource)
        assertEquals("/data/user/0/bg.jpg", good.customBackgroundPath)
        assertEquals(0.5f, good.backgroundBlur, 0.001f)
        assertEquals(0.7f, good.backgroundDim, 0.001f)
    }

    @Test
    fun greeting_matches_device_hour_windows() {
        assertEquals("Good morning", greetingForHour(5))
        assertEquals("Good morning", greetingForHour(11))
        assertEquals("Good afternoon", greetingForHour(12))
        assertEquals("Good afternoon", greetingForHour(16))
        assertEquals("Good evening", greetingForHour(17))
        assertEquals("Good evening", greetingForHour(23))
        assertEquals("Good evening", greetingForHour(0))
        assertEquals("Good evening", greetingForHour(4))
    }
}
