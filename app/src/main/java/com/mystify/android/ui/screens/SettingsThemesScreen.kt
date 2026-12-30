package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.core.AppLanguage
import com.mystify.android.core.AppearanceSettings
import com.mystify.android.core.AudioSettings
import com.mystify.android.core.I18n
import com.mystify.android.core.MystifySettings
import com.mystify.android.core.PerformanceSettings
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyAllThemes
import com.mystify.android.ui.theme.springClickable
import kotlin.math.roundToInt

private enum class SettingsTab(val label: String) {
    Audio("Audio"),
    Appearance("Appearance"),
    Performance("Performance"),
    System("System"),
}

@Composable
fun SettingsThemesSheet(
    selectedThemeId: String,
    settings: MystifySettings,
    activeLanguage: AppLanguage,
    isOffline: Boolean,
    onSelectTheme: (String) -> Unit,
    onUpdateAudio: ((AudioSettings) -> AudioSettings) -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onUpdatePerformance: ((PerformanceSettings) -> PerformanceSettings) -> Unit,
    onResetGlass: () -> Unit,
    onPickBackgroundImage: () -> Unit,
    onClearBackgroundImage: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenDevicesCast: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenStats: () -> Unit,
    onCopyDebugInfo: () -> Unit,
    currentFormatLabel: String = "",
    onReloadCurrentTrack: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current
    var activeTab by remember { mutableStateOf(SettingsTab.Audio) }

    LiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = I18n.tr("Settings"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                if (isOffline) {
                    GlassSurface(shape = CircleShape, tintAlpha = 0.6f, modifier = Modifier.padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                            Text("Offline", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        }
                    }
                }
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.55f,
                    modifier = Modifier
                        .size(40.dp)
                        .springClickable(onClick = onDismiss),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text)
                    }
                }
            }

            // Spring-animated 4-tab segmented pill bar
            SettingsTabBar(activeTab = activeTab, onSelect = { activeTab = it })

            // Tab body
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    }
                },
                label = "settingsTabBody",
                modifier = Modifier.weight(1f),
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (tab) {
                        SettingsTab.Audio -> AudioTabContent(
                            audio = settings.audio,
                            currentFormatLabel = currentFormatLabel,
                            onReloadCurrentTrack = onReloadCurrentTrack,
                            onUpdate = onUpdateAudio,
                            onOpenEqualizer = onOpenEqualizer,
                        )
                        SettingsTab.Appearance -> AppearanceTabContent(
                            selectedThemeId = selectedThemeId,
                            appearance = settings.appearance,
                            onSelectTheme = onSelectTheme,
                            onUpdate = onUpdateAppearance,
                            onResetGlass = onResetGlass,
                            onPickBackgroundImage = onPickBackgroundImage,
                            onClearBackgroundImage = onClearBackgroundImage,
                        )
                        SettingsTab.Performance -> PerformanceTabContent(
                            perf = settings.performance,
                            onUpdate = onUpdatePerformance,
                        )
                        SettingsTab.System -> SystemTabContent(
                            activeLanguage = activeLanguage,
                            onSelectLanguage = onSelectLanguage,
                            onOpenDevicesCast = onOpenDevicesCast,
                            onOpenLocalMusic = onOpenLocalMusic,
                            onOpenStats = onOpenStats,
                            onCopyDebugInfo = onCopyDebugInfo,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsTabBar(activeTab: SettingsTab, onSelect: (SettingsTab) -> Unit) {
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current
    GlassSurface(shape = CircleShape, tintAlpha = 0.54f, modifier = Modifier.fillMaxWidth().height(46.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val tabWidth = maxWidth / SettingsTab.entries.size
            val offsetX by animateDpAsState(
                targetValue = tabWidth * activeTab.ordinal,
                animationSpec = if (reduced) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.74f, stiffness = 460f),
                label = "settingsTabPill",
            )
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.24f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                SettingsTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .springClickable(pressedScale = 0.94f) { onSelect(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) palette.accent else palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTabContent(
    audio: AudioSettings,
    currentFormatLabel: String,
    onReloadCurrentTrack: (() -> Unit)?,
    onUpdate: ((AudioSettings) -> AudioSettings) -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    SectionLabel("Streaming Quality")
    SettingsCard {
        val qIdx = audio.streamingQualityIndex.coerceIn(0, AudioSettings.QUALITY_LABELS.lastIndex)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(AudioSettings.QUALITY_LABELS[qIdx], style = MaterialTheme.typography.titleMedium, color = LocalMystifyPalette.current.text)
                Text(AudioSettings.QUALITY_HINTS[qIdx], style = MaterialTheme.typography.bodyMedium, color = LocalMystifyPalette.current.accent)
            }
            ChipRow(
                options = AudioSettings.QUALITY_LABELS,
                selectedIndex = qIdx,
                onSelect = { idx -> onUpdate { it.copy(streamingQualityIndex = idx) } },
            )
            if (currentFormatLabel.isNotBlank()) {
                Text(
                    text = "Playing now: $currentFormatLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMystifyPalette.current.accent,
                )
            }
            Text(
                text = "320 kbps & Lossless FLAC require Spotify Premium (Free accounts cap at 160 kbps).",
                style = MaterialTheme.typography.bodySmall,
                color = LocalMystifyPalette.current.muted,
            )
            if (onReloadCurrentTrack != null) {
                QuickNavPill("Reload current song at this quality", onReloadCurrentTrack, Modifier.fillMaxWidth())
            }
        }
    }

    SectionLabel("Volume & Transitions")
    SettingsCard {
        ToggleRow("Normalize volume", "Keep loudness consistent across tracks", audio.normalizeVolume) { v ->
            onUpdate { it.copy(normalizeVolume = v) }
        }
        if (audio.normalizeVolume) {
            DividerHairline()
            Text("Volume level", style = MaterialTheme.typography.labelMedium, color = LocalMystifyPalette.current.muted)
            SegmentedPills(
                options = listOf("loud" to "Loud (-11)", "normal" to "Normal (-14)", "quiet" to "Quiet (-19)"),
                selected = audio.volumeLevel,
                onSelect = { level -> onUpdate { it.copy(volumeLevel = level) } },
            )
        }
        DividerHairline()
        ToggleRow("Crossfade songs", "Overlap the end of one song into the next", audio.crossfadeEnabled) { v ->
            onUpdate { it.copy(crossfadeEnabled = v) }
        }
        if (audio.crossfadeEnabled) {
            SliderRow(
                label = "Crossfade length",
                valueText = "${audio.crossfadeSecs} s",
                value = audio.crossfadeSecs.toFloat(),
                range = 1f..12f,
                steps = 10,
                onValueChange = { s -> onUpdate { it.copy(crossfadeSecs = s.roundToInt()) } },
            )
        }
        DividerHairline()
        ToggleRow("Smart crossfade", "Preserve album intros & skip mismatched mixes", audio.smartCrossfade) { v ->
            onUpdate { it.copy(smartCrossfade = v) }
        }
        DividerHairline()
        ToggleRow("Gapless playback", "Remove silence between continuous tracks", audio.gaplessPlayback) { v ->
            onUpdate { it.copy(gaplessPlayback = v) }
        }
        DividerHairline()
        ToggleRow("Auto-advance", "Play recommended tracks after context ends", audio.autoAdvance) { v ->
            onUpdate { it.copy(autoAdvance = v) }
        }
    }

    SectionLabel("Playback & Queue")
    SettingsCard {
        Text("Shuffle style", style = MaterialTheme.typography.labelMedium, color = LocalMystifyPalette.current.muted)
        SegmentedPills(
            options = listOf("random" to "Random", "balanced" to "Balanced", "fresh" to "Fresh", "smart" to "Smart"),
            selected = audio.shuffleMode,
            onSelect = { mode -> onUpdate { it.copy(shuffleMode = mode) } },
        )
        DividerHairline()
        ToggleRow("Keep queue when changing song", "Preserve queued songs when picking another track", audio.keepQueue) { v ->
            onUpdate { it.copy(keepQueue = v) }
        }
        DividerHairline()
        ToggleRow("Pause on disconnect", "Stop playback when headphones or Bluetooth drop", audio.pauseOnDisconnect) { v ->
            onUpdate { it.copy(pauseOnDisconnect = v) }
        }
        DividerHairline()
        ToggleRow("Fade sleep timer", "Gradually lower volume during the last minute", audio.fadeSleepTimer) { v ->
            onUpdate { it.copy(fadeSleepTimer = v) }
        }
        DividerHairline()
        ToggleRow("Playlist-only mode", "Skip recommendations outside the active playlist", audio.playlistOnlyMode) { v ->
            onUpdate { it.copy(playlistOnlyMode = v) }
        }
        DividerHairline()
        ToggleRow("Record listening history", "Log played songs into on-device stats", audio.addToSpotifyHistory) { v ->
            onUpdate { it.copy(addToSpotifyHistory = v) }
        }
    }

    SectionLabel("Audio Cache")
    SettingsCard {
        val steps = AudioSettings.CACHE_LIMIT_STEPS_MB
        val stepIdx = steps.indexOfFirst { it >= audio.audioCacheLimitMb }.let { if (it < 0) steps.lastIndex else it }
        val label = if (audio.audioCacheLimitMb >= 1024) "${audio.audioCacheLimitMb / 1024} GB" else "${audio.audioCacheLimitMb} MB"
        SliderRow(
            label = "Audio cache limit",
            valueText = label,
            value = stepIdx.toFloat(),
            range = 0f..steps.lastIndex.toFloat(),
            steps = steps.size - 2,
            onValueChange = { v -> onUpdate { it.copy(audioCacheLimitMb = steps[v.roundToInt().coerceIn(0, steps.lastIndex)]) } },
        )
    }

    SectionLabel("DSP & Sound Tools")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickNavPill("Equalizer (6/12-band)", onOpenEqualizer, Modifier.weight(1f))
        QuickNavPill("Pitch & Key Shifter", onOpenEqualizer, Modifier.weight(1f))
    }
}

@Composable
private fun AppearanceTabContent(
    selectedThemeId: String,
    appearance: AppearanceSettings,
    onSelectTheme: (String) -> Unit,
    onUpdate: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onResetGlass: () -> Unit,
    onPickBackgroundImage: () -> Unit,
    onClearBackgroundImage: () -> Unit,
) {
    val palette = LocalMystifyPalette.current

    SectionLabel("App Background")
    SettingsCard {
        SegmentedPills(
            options = listOf("theme" to "Theme", "cover_art" to "Cover Art", "custom_image" to "Custom"),
            selected = appearance.backgroundSource,
            onSelect = { src -> onUpdate { it.copy(backgroundSource = src) } },
        )
        when (appearance.backgroundSource) {
            "cover_art" -> {
                Text(
                    "Uses the currently playing song's cover art behind the entire app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
            "custom_image" -> {
                val hasFile = !appearance.customBackgroundPath.isNullOrBlank()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavPill(if (hasFile) "Change Image" else "Pick Image", onPickBackgroundImage, Modifier.weight(1f))
                    if (hasFile) {
                        QuickNavPill("Clear", onClearBackgroundImage, Modifier.weight(0.6f))
                    }
                }
                if (!hasFile) {
                    Text(
                        "Pick a photo from your device to use as the app backdrop.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
            }
        }
        if (appearance.backgroundSource != "theme") {
            DividerHairline()
            SliderRow(
                label = "Background blur",
                valueText = "${(appearance.backgroundBlur * 100).roundToInt()}%",
                value = appearance.backgroundBlur,
                range = 0f..1f,
                onValueChange = { v -> onUpdate { it.copy(backgroundBlur = v) } },
            )
            SliderRow(
                label = "Background dim",
                valueText = "${(appearance.backgroundDim * 100).roundToInt()}%",
                value = appearance.backgroundDim,
                range = 0.15f..0.88f,
                onValueChange = { v -> onUpdate { it.copy(backgroundDim = v) } },
            )
        }
    }

    SectionLabel("Layout Style")
    SettingsCard {
        SegmentedPills(
            options = listOf("liquid" to "Liquid Glass", "flat" to "Flat Mystify"),
            selected = appearance.layoutMode,
            onSelect = { m -> onUpdate { it.copy(layoutMode = m) } },
        )
    }

    SectionLabel("Theme Gallery (${MystifyAllThemes.ALL.size})")
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp),
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        items(MystifyAllThemes.ALL, key = { it.id }) { theme ->
            val selected = theme.id == selectedThemeId
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(colors = listOf(theme.bgTop, theme.bgBottom)))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) theme.accent else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .springClickable { onSelectTheme(theme.id) }
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(theme.accent))
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(text = theme.name, style = MaterialTheme.typography.labelMedium, color = theme.text, maxLines = 1)
            }
        }
    }

    SectionLabel("Automatic Themes")
    SettingsCard {
        SegmentedPills(
            options = listOf("manual" to "Manual", "schedule" to "Schedule"),
            selected = appearance.autoThemeMode,
            onSelect = { m -> onUpdate { it.copy(autoThemeMode = m) } },
        )
        if (appearance.autoThemeMode == "schedule") {
            DividerHairline()
            Text("Day theme (${appearance.dayStartHour}:00)", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            ChipRow(
                options = MystifyAllThemes.ALL.map { it.name },
                selectedIndex = MystifyAllThemes.ALL.indexOfFirst { it.id == appearance.dayThemeId }.coerceAtLeast(0),
                onSelect = { idx -> onUpdate { it.copy(dayThemeId = MystifyAllThemes.ALL[idx].id) } },
            )
            SliderRow(
                label = "Day starts",
                valueText = "%02d:00".format(appearance.dayStartHour),
                value = appearance.dayStartHour.toFloat(),
                range = 0f..23f,
                steps = 22,
                onValueChange = { h -> onUpdate { it.copy(dayStartHour = h.roundToInt()) } },
            )
            DividerHairline()
            Text("Night theme (${appearance.nightStartHour}:00)", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            ChipRow(
                options = MystifyAllThemes.ALL.map { it.name },
                selectedIndex = MystifyAllThemes.ALL.indexOfFirst { it.id == appearance.nightThemeId }.coerceAtLeast(0),
                onSelect = { idx -> onUpdate { it.copy(nightThemeId = MystifyAllThemes.ALL[idx].id) } },
            )
            SliderRow(
                label = "Night starts",
                valueText = "%02d:00".format(appearance.nightStartHour),
                value = appearance.nightStartHour.toFloat(),
                range = 0f..23f,
                steps = 22,
                onValueChange = { h -> onUpdate { it.copy(nightStartHour = h.roundToInt()) } },
            )
        }
    }

    SectionLabel("Glass & Background")
    SettingsCard {
        ToggleRow("Dynamic accent from art", "Tint Now Playing backdrop from cover colors", appearance.dynamicAccentFromArt) { v ->
            onUpdate { it.copy(dynamicAccentFromArt = v) }
        }
        DividerHairline()
        ToggleRow("Moving background", "Drift soft ambient light behind glass surfaces", appearance.movingBackground) { v ->
            onUpdate { it.copy(movingBackground = v) }
        }
        if (appearance.movingBackground) {
            SegmentedPills(
                options = listOf("classic" to "Classic", "fluid" to "Fluid"),
                selected = appearance.backgroundMotion,
                onSelect = { m -> onUpdate { it.copy(backgroundMotion = m) } },
            )
        }
        DividerHairline()
        SliderRow(
            label = "Glass blur",
            valueText = "${(appearance.glassBlur * 100).roundToInt()}%",
            value = appearance.glassBlur,
            range = 0f..1f,
            onValueChange = { v -> onUpdate { it.copy(glassBlur = v) } },
        )
        SliderRow(
            label = "Glass opacity",
            valueText = "${(appearance.glassOpacity * 100).roundToInt()}%",
            value = appearance.glassOpacity,
            range = 0.25f..0.90f,
            onValueChange = { v -> onUpdate { it.copy(glassOpacity = v) } },
        )
        SliderRow(
            label = "Glass tint",
            valueText = "${(appearance.glassTint * 100).roundToInt()}%",
            value = appearance.glassTint,
            range = 0f..0.40f,
            onValueChange = { v -> onUpdate { it.copy(glassTint = v) } },
        )
        QuickNavPill("Reset glass defaults", onResetGlass, Modifier.fillMaxWidth())
    }

    SectionLabel("Visualizer & Covers")
    SettingsCard {
        ToggleRow("Spectrum visualizer", "Live FFT bars inside the Equalizer sheet", appearance.visualizerEnabled) { v ->
            onUpdate { it.copy(visualizerEnabled = v) }
        }
        if (appearance.visualizerEnabled) {
            SegmentedPills(
                options = listOf("accent" to "Accent", "white" to "White", "rainbow" to "Rainbow"),
                selected = appearance.visualizerColorMode,
                onSelect = { m -> onUpdate { it.copy(visualizerColorMode = m) } },
            )
        }
        DividerHairline()
        Text("Cover shape", style = MaterialTheme.typography.labelMedium, color = palette.muted)
        SegmentedPills(
            options = listOf("rounded" to "Rounded", "square" to "Square", "circle" to "Circle"),
            selected = appearance.coverShape,
            onSelect = { s -> onUpdate { it.copy(coverShape = s) } },
        )
        DividerHairline()
        ToggleRow("Library covers only", "Hide titles and subtitles in Library grid", appearance.libraryCoversOnly) { v ->
            onUpdate { it.copy(libraryCoversOnly = v) }
        }
    }
}

@Composable
private fun PerformanceTabContent(
    perf: PerformanceSettings,
    onUpdate: ((PerformanceSettings) -> PerformanceSettings) -> Unit,
) {
    val palette = LocalMystifyPalette.current

    SectionLabel("Graphics Quality")
    SettingsCard {
        SegmentedPills(
            options = listOf("maximum" to "Maximum", "medium" to "Medium", "off" to "Off"),
            selected = perf.graphicsQuality,
            onSelect = { q -> onUpdate { it.copy(graphicsQuality = q) } },
        )
        val hint = when (perf.graphicsQuality) {
            "off" -> "Solid panels and reduced motion. No glass effects."
            "medium" -> "Softer ambient glow with balanced translucency."
            else -> "Full Liquid Glass sheen, drift, and dynamic backdrops."
        }
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    }

    SectionLabel("Artwork & Rendering")
    SettingsCard {
        ToggleRow("Blurred artwork", "Extract ambient color backdrop from cover art", perf.blurredArtwork) { v ->
            onUpdate { it.copy(blurredArtwork = v) }
        }
        DividerHairline()
        Text("Artwork quality", style = MaterialTheme.typography.labelMedium, color = palette.muted)
        SegmentedPills(
            options = listOf("low" to "Low (240px)", "default" to "Default (640px)", "highest" to "High (1200px)"),
            selected = perf.artworkQuality,
            onSelect = { q -> onUpdate { it.copy(artworkQuality = q) } },
        )
    }

    SectionLabel("Frame Rate & Battery")
    SettingsCard {
        Text("Frame rate limit", style = MaterialTheme.typography.labelMedium, color = palette.muted)
        SegmentedPills(
            options = listOf("60" to "60 fps", "90" to "90 fps", "adaptive" to "Adaptive"),
            selected = perf.frameRateLimit,
            onSelect = { fps -> onUpdate { it.copy(frameRateLimit = fps) } },
        )
        DividerHairline()
        ToggleRow("Energy saver", "Cap animations near 30 fps and soften glass", perf.energySaver) { v ->
            onUpdate { it.copy(energySaver = v) }
        }
        DividerHairline()
        ToggleRow("Reduce motion", "Replace springs and background drift with instant snaps", perf.reduceMotion) { v ->
            onUpdate { it.copy(reduceMotion = v) }
        }
    }
}

@Composable
private fun SystemTabContent(
    activeLanguage: AppLanguage,
    onSelectLanguage: (String) -> Unit,
    onOpenDevicesCast: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenStats: () -> Unit,
    onCopyDebugInfo: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    SectionLabel("Tools")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickNavPill("Devices & Cast", onOpenDevicesCast, Modifier.weight(1f))
        QuickNavPill("Local Music", onOpenLocalMusic, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickNavPill("Listening Stats", onOpenStats, Modifier.weight(1f))
        QuickNavPill("Copy Debug Info", onCopyDebugInfo, Modifier.weight(1f))
    }

    SectionLabel("Language (${I18n.LANGUAGES.size})")
    GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            I18n.LANGUAGES.forEach { lang ->
                val active = lang.code == activeLanguage.code
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable(pressedScale = 0.98f) { onSelectLanguage(lang.code) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lang.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) palette.accent else palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (lang.rtl) {
                        Text("RTL", style = MaterialTheme.typography.labelSmall, color = palette.muted, modifier = Modifier.padding(end = 8.dp))
                    }
                    if (active) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = LocalMystifyPalette.current.text,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun DividerHairline() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.text)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = palette.accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = palette.text,
                activeTrackColor = palette.accent,
            ),
        )
    }
}

@Composable
private fun SegmentedPills(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (id, label) ->
            val active = id == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) palette.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                    .border(
                        width = 1.dp,
                        color = if (active) palette.accent else Color.White.copy(alpha = 0.12f),
                        shape = CircleShape,
                    )
                    .springClickable(pressedScale = 0.94f) { onSelect(id) }
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) palette.accent else palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) palette.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                    .border(
                        width = 1.dp,
                        color = if (active) palette.accent else Color.White.copy(alpha = 0.12f),
                        shape = CircleShape,
                    )
                    .springClickable(pressedScale = 0.94f) { onSelect(idx) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) palette.accent else palette.text,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QuickNavPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalMystifyPalette.current
    GlassSurface(
        cornerRadius = 18.dp,
        tintAlpha = 0.52f,
        modifier = modifier.springClickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.accent, maxLines = 1)
        }
    }
}
