package com.mystify.android.core

import com.mystify.android.ui.theme.MystifyAllThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2And3Test {
    @Test
    fun all22EqPresetsAnd8EffectsPresent() {
        assertEquals(22, EqPresets.PRESETS.size)
        assertEquals(8, EqPresets.EFFECTS.size)
        assertEquals(12, EqPresets.PRO_FREQUENCIES.size)
    }

    @Test
    fun camelotAndPianoKeyMappingAccurate() {
        assertEquals("8B / C Maj", EqPresets.pitchKeyLabel(0f, minor = false))
        assertEquals("5A / C Min", EqPresets.pitchKeyLabel(0f, minor = true))
        assertEquals(0f, EqPresets.shortestSemitoneShift(0), 0.001f)
        assertEquals(-5f, EqPresets.shortestSemitoneShift(7), 0.001f)
    }

    @Test
    fun expandBasicToProMapsExpectedIndices() {
        val pro = EqPresets.expandBasicToPro(listOf(5f, 4f, 3f, 2f, 1f, -2f))
        assertEquals(12, pro.size)
        assertEquals(5f, pro[1], 0.001f)
        assertEquals(-2f, pro[11], 0.001f)
        assertEquals(0f, pro[0], 0.001f)
    }

    @Test
    fun all12ThemesLoadedAndDaylightInterpolates() {
        assertEquals(12, MystifyAllThemes.ALL.size)
        val daylight = MystifyAllThemes.byId("daylight")
        val midnight = MystifyAllThemes.daylightAtHour(daylight, 0f)
        val noon = MystifyAllThemes.daylightAtHour(daylight, 12f)
        assertNotEquals(midnight.bgTop, noon.bgTop)
    }

    @Test
    fun all13TransferredLanguagesPlusEnglishPresentAndArabicIsRtl() {
        assertEquals(14, I18n.LANGUAGES.size)
        assertTrue(I18n.LANGUAGES.first { it.code == "ar" }.rtl)
        assertEquals("Hello Alice", I18n.tf("Hello {name}", "name" to "Alice"))
    }
}
