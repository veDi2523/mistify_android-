package com.mystify.android.core

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Calendar
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/**
 * Full transferable Mystify Audio, Appearance, and Performance preferences.
 * Persisted locally in SharedPreferences (`mystify_settings_json`).
 */
@Serializable
data class AudioSettings(
    val streamingQualityIndex: Int = 0, // 0=Auto, 1=Low, 2=Normal, 3=High, 4=VeryHigh, 5=Lossless
    val normalizeVolume: Boolean = true,
    val volumeLevel: String = "normal", // loud | normal | quiet
    val crossfadeEnabled: Boolean = false,
    val crossfadeSecs: Int = 5, // 1..12
    val smartCrossfade: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val autoAdvance: Boolean = true,
    val shuffleMode: String = "random", // random | balanced | fresh | smart
    val keepQueue: Boolean = false,
    val pauseOnDisconnect: Boolean = true,
    val fadeSleepTimer: Boolean = true,
    val playlistOnlyMode: Boolean = false,
    val addToSpotifyHistory: Boolean = true,
    val audioCacheLimitMb: Int = 1024, // 128..4096
) {
    fun clamped(): AudioSettings = copy(
        streamingQualityIndex = streamingQualityIndex.coerceIn(0, 5),
        volumeLevel = if (volumeLevel in VOLUME_LEVELS) volumeLevel else "normal",
        crossfadeSecs = crossfadeSecs.coerceIn(1, 12),
        shuffleMode = if (shuffleMode in SHUFFLE_MODES) shuffleMode else "random",
        audioCacheLimitMb = audioCacheLimitMb.coerceIn(128, 4096),
    )

    fun toBridgeDto(): AudioSettingsDto = clamped().let {
        AudioSettingsDto(
            streamingQualityIndex = it.streamingQualityIndex,
            normalizeVolume = it.normalizeVolume,
            volumeLevel = it.volumeLevel,
            crossfadeEnabled = it.crossfadeEnabled,
            crossfadeSecs = it.crossfadeSecs,
            smartCrossfade = it.smartCrossfade,
            gaplessPlayback = it.gaplessPlayback,
            autoAdvance = it.autoAdvance,
            shuffleMode = it.shuffleMode,
            keepQueue = it.keepQueue,
            pauseOnDisconnect = it.pauseOnDisconnect,
        )
    }

    companion object {
        val QUALITY_LABELS = listOf(
            "Auto",
            "Low",
            "Normal",
            "High",
            "Very High",
            "Lossless",
        )
        val QUALITY_HINTS = listOf(
            "Matches network",
            "96 kbps Ogg (lowest)",
            "96 kbps Ogg",
            "160 kbps Ogg",
            "320 kbps Ogg (Premium)",
            "FLAC up to 24-bit (Premium)",
        )
        val VOLUME_LEVELS = listOf("loud", "normal", "quiet")
        val SHUFFLE_MODES = listOf("random", "balanced", "fresh", "smart")
        val CACHE_LIMIT_STEPS_MB = listOf(128, 256, 512, 1024, 2048, 4096)
    }
}

@Serializable
data class AppearanceSettings(
    val layoutMode: String = "liquid", // liquid | flat
    val autoThemeMode: String = "manual", // manual | schedule
    val dayThemeId: String = "daylight",
    val nightThemeId: String = "aurora",
    val dayStartHour: Int = 7, // 0..23
    val nightStartHour: Int = 19, // 0..23
    val backgroundSource: String = "theme", // theme | cover_art | custom_image
    val customBackgroundPath: String? = null,
    val backgroundBlur: Float = 0.55f, // 0f..1f
    val backgroundDim: Float = 0.58f, // 0.15f..0.88f
    val dynamicAccentFromArt: Boolean = true,
    val movingBackground: Boolean = true,
    val backgroundMotion: String = "fluid", // classic | fluid
    val glassBlur: Float = 0.72f, // 0f..1f
    val glassOpacity: Float = 0.54f, // 0.25f..0.90f
    val glassTint: Float = 0.16f, // 0f..0.40f
    val visualizerEnabled: Boolean = true,
    val visualizerColorMode: String = "accent", // accent | white | rainbow
    val coverShape: String = "rounded", // rounded | square | circle
    val libraryCoversOnly: Boolean = false,
) {
    fun clamped(): AppearanceSettings = copy(
        layoutMode = if (layoutMode == "flat") "flat" else "liquid",
        autoThemeMode = if (autoThemeMode == "schedule") "schedule" else "manual",
        dayStartHour = dayStartHour.coerceIn(0, 23),
        nightStartHour = nightStartHour.coerceIn(0, 23),
        backgroundSource = if (backgroundSource in BACKGROUND_SOURCES) backgroundSource else "theme",
        customBackgroundPath = customBackgroundPath?.takeIf { it.isNotBlank() },
        backgroundBlur = backgroundBlur.coerceIn(0f, 1f),
        backgroundDim = backgroundDim.coerceIn(0.15f, 0.88f),
        backgroundMotion = if (backgroundMotion == "classic") "classic" else "fluid",
        glassBlur = glassBlur.coerceIn(0f, 1f),
        glassOpacity = glassOpacity.coerceIn(0.25f, 0.90f),
        glassTint = glassTint.coerceIn(0f, 0.40f),
        visualizerColorMode = if (visualizerColorMode in VISUALIZER_COLORS) visualizerColorMode else "accent",
        coverShape = if (coverShape in COVER_SHAPES) coverShape else "rounded",
    )

    companion object {
        val BACKGROUND_SOURCES = listOf("theme", "cover_art", "custom_image")
        val VISUALIZER_COLORS = listOf("accent", "white", "rainbow")
        val COVER_SHAPES = listOf("rounded", "square", "circle")

        fun defaultGlass() = AppearanceSettings().let { d ->
            Triple(d.glassBlur, d.glassOpacity, d.glassTint)
        }
    }
}

data class AppBackgroundMedia(
    val currentCoverUrl: String? = null,
    val customImagePath: String? = null,
)

val LocalBackgroundMedia = staticCompositionLocalOf { AppBackgroundMedia() }

/** Returns a device-time greeting ("Good morning" / "Good afternoon" / "Good evening"). */
fun greetingForHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
    val h = ((hourOfDay % 24) + 24) % 24
    return when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
}

@Serializable
data class PerformanceSettings(
    val graphicsQuality: String = "maximum", // maximum | medium | off
    val blurredArtwork: Boolean = true,
    val artworkQuality: String = "default", // low | default | highest
    val frameRateLimit: String = "adaptive", // 60 | 90 | adaptive
    val energySaver: Boolean = false,
    val reduceMotion: Boolean = false,
) {
    fun clamped(): PerformanceSettings = copy(
        graphicsQuality = if (graphicsQuality in GRAPHICS_QUALITIES) graphicsQuality else "maximum",
        artworkQuality = if (artworkQuality in ARTWORK_QUALITIES) artworkQuality else "default",
        frameRateLimit = if (frameRateLimit in FRAME_RATES) frameRateLimit else "adaptive",
    )

    companion object {
        val GRAPHICS_QUALITIES = listOf("maximum", "medium", "off")
        val ARTWORK_QUALITIES = listOf("low", "default", "highest")
        val FRAME_RATES = listOf("60", "90", "adaptive")
    }
}

@Serializable
data class MystifySettings(
    val audio: AudioSettings = AudioSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val performance: PerformanceSettings = PerformanceSettings(),
) {
    fun clamped(): MystifySettings = copy(
        audio = audio.clamped(),
        appearance = appearance.clamped(),
        performance = performance.clamped(),
    )

    /** Target image width hint passed to `ImageSetDto.pick()`. */
    fun artworkTargetPx(preferredPx: Int = 640): Int {
        val cap = when (performance.artworkQuality) {
            "low" -> 240
            "highest" -> 1200
            else -> 640
        }
        return if (performance.artworkQuality == "highest" && preferredPx >= 400) {
            1200
        } else {
            minOf(preferredPx, cap)
        }
    }

    /** Frame interval used by soft animation/visualizer loops. */
    fun effectiveFrameDelayMs(): Long = when {
        performance.energySaver -> 33L // ~30 fps
        performance.frameRateLimit == "60" -> 16L
        performance.frameRateLimit == "90" -> 11L
        else -> 16L
    }

    /** True when translucent glass highlights/blur should be active. */
    fun shouldAnimateGlass(): Boolean {
        return appearance.layoutMode != "flat" &&
            performance.graphicsQuality != "off" &&
            !performance.energySaver
    }

    /** Combines Android's global animator scale with user Reduce Motion & Graphics Off. */
    fun shouldReduceMotion(systemReduced: Boolean): Boolean {
        return systemReduced ||
            performance.reduceMotion ||
            performance.graphicsQuality == "off"
    }

    /** Resolves which theme ID is active when automatic schedule mode is enabled. */
    fun scheduledThemeId(fallbackThemeId: String, hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        if (appearance.autoThemeMode != "schedule") return fallbackThemeId
        val day = appearance.dayStartHour.coerceIn(0, 23)
        val night = appearance.nightStartHour.coerceIn(0, 23)
        val isDay = if (day < night) {
            hourOfDay in day until night
        } else if (day > night) {
            hourOfDay >= day || hourOfDay < night
        } else {
            true
        }
        return if (isDay) appearance.dayThemeId else appearance.nightThemeId
    }
}

val LocalMystifySettings = staticCompositionLocalOf { MystifySettings() }

object SettingsStore {
    private const val PREFS_NAME = "mystify_prefs"
    private const val KEY_SETTINGS = "mystify_settings_json"
    private const val KEY_PAUSE_ON_DISCONNECT = "pause_on_disconnect"

    fun load(context: Context): MystifySettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return MystifySettings()
        return runCatching { bridgeJson.decodeFromString<MystifySettings>(raw).clamped() }
            .getOrDefault(MystifySettings())
    }

    fun save(context: Context, settings: MystifySettings) {
        val clean = settings.clamped()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SETTINGS, bridgeJson.encodeToString(clean))
            .putBoolean(KEY_PAUSE_ON_DISCONNECT, clean.audio.pauseOnDisconnect)
            .apply()
    }

    fun shouldPauseOnDisconnect(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PAUSE_ON_DISCONNECT, true)
    }
}
