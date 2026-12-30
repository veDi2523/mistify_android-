package com.mystify.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.R

@Immutable
data class MystifyPalette(
    val id: String,
    val name: String,
    val bgTop: Color,
    val bgBottom: Color,
    val bgGlow: Color,
    val panel: Color,
    val raised: Color,
    val hover: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val panelRadius: Dp,
    val cardRadius: Dp,
    val coverRadius: Dp,
    val blurDp: Dp,
)

/** Built-in Liquid Glass presets matching Mystify's `themes/aurora.css` and `themes/dusk.css`. */
object MystifyPalettes {
    val Aurora = MystifyPalette(
        id = "aurora",
        name = "Aurora",
        bgTop = Color(0xFF0F3D4A),
        bgBottom = Color(0xFF070D1F),
        bgGlow = Color(0x5C3EF0B0),
        panel = Color(0xFF0D1F2B),
        raised = Color(0xFF15303F),
        hover = Color(0xFF1F4354),
        text = Color(0xFFEFFFFB),
        muted = Color(0xFFA9CFCE),
        accent = Color(0xFF5CF2C0),
        panelRadius = 28.dp,
        cardRadius = 18.dp,
        coverRadius = 14.dp,
        blurDp = 32.dp,
    )

    val Dusk = MystifyPalette(
        id = "dusk",
        name = "Dusk",
        bgTop = Color(0xFF6B3550),
        bgBottom = Color(0xFF140F26),
        bgGlow = Color(0x52FFA25C),
        panel = Color(0xFF241A33),
        raised = Color(0xFF352645),
        hover = Color(0xFF483457),
        text = Color(0xFFFFF3EA),
        muted = Color(0xFFDCBFC4),
        accent = Color(0xFFFFB27A),
        panelRadius = 22.dp,
        cardRadius = 14.dp,
        coverRadius = 10.dp,
        blurDp = 24.dp,
    )
}

val SpotifyMixUI = FontFamily(
    Font(R.font.spotify_mix_ui_regular, FontWeight.Normal),
    Font(R.font.spotify_mix_ui_bold, FontWeight.Bold),
)

val SpotifyMixUITitle = FontFamily(
    Font(R.font.spotify_mix_ui_title_bold, FontWeight.Bold),
    Font(R.font.spotify_mix_ui_title_extrabold, FontWeight.ExtraBold),
)

val MystifyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpotifyMixUITitle,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SpotifyMixUITitle,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SpotifyMixUITitle,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SpotifyMixUI,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SpotifyMixUI,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SpotifyMixUI,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = SpotifyMixUI,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = SpotifyMixUI,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

val LocalMystifyPalette = staticCompositionLocalOf { MystifyPalettes.Aurora }

@Composable
fun MystifyTheme(
    palette: MystifyPalette = MystifyPalettes.Aurora,
    dynamicAccent: Color? = null,
    content: @Composable () -> Unit,
) {
    val activeAccent = dynamicAccent ?: palette.accent
    val effectivePalette = palette.copy(accent = activeAccent)
    val colorScheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = Color(0xFF061014),
        secondary = palette.muted,
        background = palette.bgBottom,
        surface = palette.panel,
        surfaceVariant = palette.raised,
        onBackground = palette.text,
        onSurface = palette.text,
        onSurfaceVariant = palette.muted,
    )

    CompositionLocalProvider(LocalMystifyPalette provides effectivePalette) {
        ProvideReducedMotion {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = MystifyTypography,
                content = content,
            )
        }
    }
}
