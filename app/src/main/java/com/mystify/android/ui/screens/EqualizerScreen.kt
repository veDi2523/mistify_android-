package com.mystify.android.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mystify.android.core.EqConfigDto
import com.mystify.android.core.EqPresets
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import com.mystify.android.ui.theme.springClickable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun EqualizerSheet(
    eqConfig: EqConfigDto,
    selectedPreset: Int,
    proMode: Boolean,
    playing: Boolean,
    spectrumReader: (FloatArray) -> Int,
    onTogglePro: () -> Unit,
    onUpdateEq: (EqConfigDto, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val settings = com.mystify.android.core.LocalMystifySettings.current
    val visualizerOn = settings.appearance.visualizerEnabled && settings.performance.graphicsQuality != "off"
    val visualizerColorMode = settings.appearance.visualizerColorMode
    val frameDelayMs = settings.effectiveFrameDelayMs().coerceAtLeast(16L)
    val bands = 24
    var spectrum by remember { mutableStateOf(FloatArray(bands)) }

    LaunchedEffect(playing, visualizerOn, frameDelayMs) {
        if (!visualizerOn) {
            spectrum = FloatArray(bands)
            return@LaunchedEffect
        }
        val buf = FloatArray(bands)
        while (true) {
            if (playing) {
                spectrumReader(buf)
                spectrum = buf.copyOf()
            } else {
                spectrum = FloatArray(bands) { i -> spectrum[i] * 0.85f }
            }
            delay(frameDelayMs)
        }
    }

    LiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Equalizer & Pitch",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.text,
                    )
                    Text(
                        text = if (proMode) "12-band Pro • Live FFT" else "6-band Basic • Live FFT",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
                Switch(
                    checked = eqConfig.enabled,
                    onCheckedChange = { onUpdateEq(eqConfig.copy(enabled = it), selectedPreset) },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                )
                Spacer(Modifier.width(8.dp))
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

            // Live FFT Spectrum Visualizer
            if (visualizerOn) {
                GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.48f, modifier = Modifier.fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        val barCount = spectrum.size
                        val gap = 4.dp.toPx()
                        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                        spectrum.forEachIndexed { idx, level ->
                            val barColor = when (visualizerColorMode) {
                                "white" -> Color.White
                                "rainbow" -> Color.hsv((idx.toFloat() / barCount) * 320f, 0.78f, 1f)
                                else -> palette.accent
                            }
                            val h = (level.coerceIn(0f, 1f) * size.height).coerceAtLeast(3.dp.toPx())
                            val x = idx * (barW + gap)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(barColor, barColor.copy(alpha = 0.28f)),
                                ),
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                    }
                }
            }

            // 22 Mystify Presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(EqPresets.PRESETS) { idx, preset ->
                    val active = idx == selectedPreset
                    GlassSurface(
                        shape = CircleShape,
                        tintAlpha = if (active) 0.78f else 0.42f,
                        modifier = Modifier.springClickable {
                            val proGains = EqPresets.expandBasicToPro(preset.basicGains)
                            onUpdateEq(eqConfig.copy(enabled = true, gains = proGains), idx)
                        },
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) palette.accent else palette.text,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Basic / Pro Mode toggle + Sliders
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Bands", style = MaterialTheme.typography.titleMedium, color = palette.text, modifier = Modifier.weight(1f))
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.55f,
                    modifier = Modifier.springClickable(onClick = onTogglePro),
                ) {
                    Text(
                        text = if (proMode) "Switch to 6-band" else "Switch to 12-band",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            val bandIndices = if (proMode) (0 until 12).toList() else EqPresets.BASIC_INDICES
            GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.48f, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bandIndices.forEach { bandIdx ->
                        val gain = eqConfig.gains.getOrElse(bandIdx) { 0f }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = EqPresets.PRO_FREQUENCIES[bandIdx],
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                modifier = Modifier.width(34.dp),
                            )
                            Slider(
                                value = gain,
                                onValueChange = { v ->
                                    val updated = eqConfig.gains.toMutableList()
                                    if (bandIdx in updated.indices) updated[bandIdx] = v
                                    onUpdateEq(eqConfig.copy(enabled = true, gains = updated), -1)
                                },
                                valueRange = -12f..12f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.text,
                                    activeTrackColor = palette.accent,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "%+.1f".format(gain),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.text,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(38.dp),
                            )
                        }
                    }
                }
            }

            // 8 DSP Sound Effects
            Text("Sound Effects", style = MaterialTheme.typography.titleMedium, color = palette.text)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(EqPresets.EFFECTS) { idx, label ->
                    val active = eqConfig.effectIndex == idx
                    GlassSurface(
                        shape = CircleShape,
                        tintAlpha = if (active) 0.78f else 0.42f,
                        modifier = Modifier.springClickable {
                            onUpdateEq(eqConfig.copy(enabled = true, effectIndex = idx), selectedPreset)
                        },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) palette.accent else palette.text,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Interactive 12-Key Piano Pitch & Key Shifter (Camelot)
            val pitchLabel = EqPresets.pitchKeyLabel(eqConfig.pitchSemitones, minor = false)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pitch & Key Shifter", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Text(
                        text = "%+.0f st • %s".format(eqConfig.pitchSemitones, pitchLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                    )
                }
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.5f,
                    modifier = Modifier.springClickable {
                        onUpdateEq(eqConfig.copy(pitchSemitones = 0f), selectedPreset)
                    },
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PianoKeyShifter(
                        activePitchClass = EqPresets.pitchClass(eqConfig.pitchSemitones),
                        accent = palette.accent,
                        onSelectPitchClass = { pc ->
                            val shift = EqPresets.shortestSemitoneShift(pc)
                            onUpdateEq(eqConfig.copy(pitchSemitones = shift), selectedPreset)
                        },
                    )
                    Slider(
                        value = eqConfig.pitchSemitones,
                        onValueChange = { onUpdateEq(eqConfig.copy(pitchSemitones = it.roundToInt().toFloat()), selectedPreset) },
                        valueRange = -12f..12f,
                        steps = 23,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.text,
                            activeTrackColor = palette.accent,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PianoKeyShifter(
    activePitchClass: Int,
    accent: Color,
    onSelectPitchClass: (Int) -> Unit,
) {
    val reduced = LocalReducedMotion.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
    ) {
        val whiteWidth = maxWidth / 7f
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            EqPresets.WHITE_KEYS.forEach { pc ->
                val selected = pc == activePitchClass
                val fillAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.88f,
                    animationSpec = MystifyMotion.motionSpec(MystifyMotion.SnappySpring, reduced),
                    label = "whiteKey",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, topEnd = 4.dp))
                        .background(if (selected) accent else Color.White.copy(alpha = fillAlpha))
                        .springClickable(pressedScale = 0.94f) { onSelectPitchClass(pc) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        text = EqPresets.NOTE_NAMES[pc],
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF0A1014),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
        EqPresets.BLACK_KEYS.forEach { (pc, pos) ->
            val selected = pc == activePitchClass
            val w = whiteWidth * 0.62f
            Box(
                modifier = Modifier
                    .offset(x = whiteWidth * pos)
                    .width(w)
                    .height(62.dp)
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(if (selected) accent else Color(0xFF141820))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .springClickable(pressedScale = 0.92f) { onSelectPitchClass(pc) },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    text = EqPresets.NOTE_NAMES[pc],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color(0xFF0A1014) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}
