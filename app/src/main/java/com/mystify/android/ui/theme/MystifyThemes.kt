package com.mystify.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import java.util.Calendar

/**
 * All 12 Mystify themes transferred from Mystify CSS presets, including native dynamic drivers
 * for `daylight`, `chameleon`, `dynamic`, and `spectrum`.
 */
object MystifyAllThemes {
    val ALL: List<MystifyPalette> = listOf(
        MystifyPalettes.Aurora,
        MystifyPalettes.Dusk,
        MystifyPalette(
            id = "bubblegum",
            name = "Bubblegum",
            bgTop = Color(0xFF8C3A72),
            bgBottom = Color(0xFF2A1140),
            bgGlow = Color(0x5CFF9AD1),
            panel = Color(0xFF35183F),
            raised = Color(0xFF4A2355),
            hover = Color(0xFF61306D),
            text = Color(0xFFFFF4FB),
            muted = Color(0xFFE6BFDC),
            accent = Color(0xFFFF9AD1),
            panelRadius = 36.dp,
            cardRadius = 24.dp,
            coverRadius = 24.dp,
            blurDp = 30.dp,
        ),
        MystifyPalette(
            id = "daylight",
            name = "Daylight",
            bgTop = Color(0xFF1B2F5C),
            bgBottom = Color(0xFF4A3560),
            bgGlow = Color(0x52FFC27A),
            panel = Color(0xFF232D4D),
            raised = Color(0xFF303B5E),
            hover = Color(0xFF3D496F),
            text = Color(0xFFF6F4FF),
            muted = Color(0xFFC3C8E0),
            accent = Color(0xFFFFC27A),
            panelRadius = 24.dp,
            cardRadius = 18.dp,
            coverRadius = 14.dp,
            blurDp = 26.dp,
        ),
        MystifyPalette(
            id = "chameleon",
            name = "Chameleon",
            bgTop = Color(0xFF101418),
            bgBottom = Color(0xFF101418),
            bgGlow = Color(0x448FC7FF),
            panel = Color(0xFF1A2128),
            raised = Color(0xFF27313B),
            hover = Color(0xFF34414E),
            text = Color(0xFFF1F5F9),
            muted = Color(0xFFB4C0CC),
            accent = Color(0xFF8FC7FF),
            panelRadius = 20.dp,
            cardRadius = 14.dp,
            coverRadius = 22.dp,
            blurDp = 22.dp,
        ),
        MystifyPalette(
            id = "dynamic",
            name = "Dynamic",
            bgTop = Color(0xFF121814),
            bgBottom = Color(0xFF0A0A0A),
            bgGlow = Color(0x551ED760),
            panel = Color(0xFF121212),
            raised = Color(0xFF242424),
            hover = Color(0xFF333333),
            text = Color(0xFFFFFFFF),
            muted = Color(0xFFC2C2C2),
            accent = Color(0xFF1ED760),
            panelRadius = 14.dp,
            cardRadius = 12.dp,
            coverRadius = 12.dp,
            blurDp = 18.dp,
        ),
        MystifyPalette(
            id = "spectrum",
            name = "Spectrum",
            bgTop = Color(0xFF18080F),
            bgBottom = Color(0xFF000000),
            bgGlow = Color(0x55FF7A7A),
            panel = Color(0xFF08080A),
            raised = Color(0xFF16161A),
            hover = Color(0xFF24242A),
            text = Color(0xFFFFFFFF),
            muted = Color(0xFFB0B0BA),
            accent = Color(0xFFFF7A7A),
            panelRadius = 14.dp,
            cardRadius = 12.dp,
            coverRadius = 10.dp,
            blurDp = 16.dp,
        ),
        MystifyPalette(
            id = "arcade",
            name = "Arcade",
            bgTop = Color(0xFF1A0930),
            bgBottom = Color(0xFF08030F),
            bgGlow = Color(0x5235E6FF),
            panel = Color(0xFF12081F),
            raised = Color(0xFF1F1033),
            hover = Color(0xFF2F1A4B),
            text = Color(0xFFF7EFFF),
            muted = Color(0xFFBDA8DC),
            accent = Color(0xFF35E6FF),
            panelRadius = 8.dp,
            cardRadius = 6.dp,
            coverRadius = 4.dp,
            blurDp = 12.dp,
        ),
        MystifyPalette(
            id = "blueprint",
            name = "Blueprint",
            bgTop = Color(0xFF0D2B52),
            bgBottom = Color(0xFF0A2242),
            bgGlow = Color(0x33FFD166),
            panel = Color(0xFF0D2B52),
            raised = Color(0xFF143866),
            hover = Color(0xFF1C487F),
            text = Color(0xFFF2F8FF),
            muted = Color(0xFFA9C6E6),
            accent = Color(0xFFFFD166),
            panelRadius = 4.dp,
            cardRadius = 4.dp,
            coverRadius = 2.dp,
            blurDp = 10.dp,
        ),
        MystifyPalette(
            id = "compact",
            name = "Compact",
            bgTop = Color(0xFF13161B),
            bgBottom = Color(0xFF0B0D10),
            bgGlow = Color(0x338AB4FF),
            panel = Color(0xFF13161B),
            raised = Color(0xFF1C2027),
            hover = Color(0xFF282E37),
            text = Color(0xFFEEF1F5),
            muted = Color(0xFF9FA8B5),
            accent = Color(0xFF8AB4FF),
            panelRadius = 6.dp,
            cardRadius = 6.dp,
            coverRadius = 4.dp,
            blurDp = 8.dp,
        ),
        MystifyPalette(
            id = "terminal",
            name = "Terminal",
            bgTop = Color(0xFF051108),
            bgBottom = Color(0xFF000000),
            bgGlow = Color(0x3339FF6A),
            panel = Color(0xFF050805),
            raised = Color(0xFF0D160E),
            hover = Color(0xFF16281A),
            text = Color(0xFFC8FFD2),
            muted = Color(0xFF7FBF8C),
            accent = Color(0xFF39FF6A),
            panelRadius = 2.dp,
            cardRadius = 2.dp,
            coverRadius = 2.dp,
            blurDp = 0.dp,
        ),
        MystifyPalette(
            id = "vinyl",
            name = "Vinyl",
            bgTop = Color(0xFF362116),
            bgBottom = Color(0xFF1A100B),
            bgGlow = Color(0x44F0A350),
            panel = Color(0xFF271A13),
            raised = Color(0xFF36261C),
            hover = Color(0xFF483427),
            text = Color(0xFFFBEEDD),
            muted = Color(0xFFCFB59C),
            accent = Color(0xFFF0A350),
            panelRadius = 18.dp,
            cardRadius = 16.dp,
            coverRadius = 32.dp,
            blurDp = 18.dp,
        ),
    )

    fun byId(id: String): MystifyPalette = ALL.find { it.id == id } ?: MystifyPalettes.Aurora

    /** Native Kotlin driver for `themes/daylight.css` interpolating sky across 24 hours. */
    fun daylightAtHour(base: MystifyPalette, hourFloat: Float): MystifyPalette {
        val stops = listOf(
            Triple(0f, Color(0xFF070B1F), Color(0xFF141A3A)) to Color(0xFFA9B8FF),
            Triple(5f, Color(0xFF101638), Color(0xFF3A2A55)) to Color(0xFFC9B4FF),
            Triple(7f, Color(0xFF27406F), Color(0xFFA5566A)) to Color(0xFFFFB48A),
            Triple(10f, Color(0xFF1C4F86), Color(0xFF2F6F96)) to Color(0xFFFFD97A),
            Triple(15f, Color(0xFF1A4A80), Color(0xFF33698A)) to Color(0xFFFFD08A),
            Triple(18f, Color(0xFF33305F), Color(0xFFA04F4C)) to Color(0xFFFFB07A),
            Triple(20f, Color(0xFF1A1C46), Color(0xFF59325F)) to Color(0xFFF3A6C8),
            Triple(24f, Color(0xFF070B1F), Color(0xFF141A3A)) to Color(0xFFA9B8FF),
        )
        val h = hourFloat.coerceIn(0f, 24f)
        val hiIdx = stops.indexOfFirst { it.first.first >= h }.coerceAtLeast(1)
        val lo = stops[hiIdx - 1]
        val hi = stops[hiIdx]
        val t = ((h - lo.first.first) / (hi.first.first - lo.first.first).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        val top = lerp(lo.first.second, hi.first.second, t)
        val bottom = lerp(lo.first.third, hi.first.third, t)
        val accent = lerp(lo.second, hi.second, t)
        return base.copy(
            bgTop = top,
            bgBottom = bottom,
            bgGlow = accent.copy(alpha = 0.35f),
            panel = lerp(top, Color.Black, 0.45f),
            raised = lerp(top, Color.White, 0.08f),
            accent = accent,
        )
    }

    /** Resolves dynamic theme drivers (`daylight`, `chameleon`, `dynamic`, `spectrum`). */
    fun resolveDynamic(
        base: MystifyPalette,
        coverAccent: Color?,
        coverDark: Color?,
        spectrumHue: Float,
    ): MystifyPalette = when (base.id) {
        "daylight" -> {
            val cal = Calendar.getInstance()
            val h = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
            daylightAtHour(base, h)
        }
        "chameleon" -> {
            if (coverAccent == null) base else {
                val baseDark = coverDark ?: lerp(coverAccent, Color.Black, 0.82f)
                base.copy(
                    bgTop = lerp(baseDark, coverAccent, 0.25f),
                    bgBottom = lerp(baseDark, Color.Black, 0.5f),
                    bgGlow = coverAccent.copy(alpha = 0.4f),
                    panel = lerp(baseDark, coverAccent, 0.14f),
                    raised = lerp(baseDark, coverAccent, 0.22f),
                    accent = coverAccent,
                )
            }
        }
        "dynamic" -> {
            if (coverAccent == null) base else {
                base.copy(
                    bgTop = coverDark ?: lerp(coverAccent, Color.Black, 0.72f),
                    bgGlow = coverAccent.copy(alpha = 0.48f),
                    accent = coverAccent,
                )
            }
        }
        "spectrum" -> {
            val rainbow = Color.hsv(spectrumHue % 360f, 0.72f, 0.98f)
            base.copy(
                bgGlow = rainbow.copy(alpha = 0.4f),
                bgTop = lerp(rainbow, Color.Black, 0.84f),
                accent = rainbow,
            )
        }
        else -> if (coverAccent != null) base.copy(accent = coverAccent) else base
    }
}
