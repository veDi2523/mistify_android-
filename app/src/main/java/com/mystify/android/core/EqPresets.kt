package com.mystify.android.core

import kotlin.math.roundToInt

data class EqPreset(val name: String, val basicGains: List<Float>)

/**
 * Transferred verbatim from Mystify desktop (`model.rs` & `equalizer.rs`).
 */
object EqPresets {
    val PRO_FREQUENCIES: List<String> = listOf(
        "32", "63", "125", "250", "500", "1k", "2k", "4k", "6k", "8k", "12k", "16k",
    )
    val BASIC_INDICES: List<Int> = listOf(1, 3, 5, 7, 8, 11)

    val EFFECTS: List<String> = listOf(
        "None",
        "Underwater",
        "Underwater Wave",
        "Lo-Fi",
        "Telephone",
        "Echo",
        "Chorus",
        "Reverb",
    )

    val PRESETS: List<EqPreset> = listOf(
        EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("Acoustic", listOf(4f, 3f, 1f, 1.5f, 2.5f, 2f)),
        EqPreset("Bass Booster", listOf(5f, 4f, 3f, 1f, 0f, 0f)),
        EqPreset("Bass Reducer", listOf(-3f, -3f, -1f, 0f, 0f, 0f)),
        EqPreset("Classical", listOf(4f, 3f, 0f, 0f, 0f, 3f)),
        EqPreset("Dance", listOf(5f, 3f, 0f, 1f, 3f, 4f)),
        EqPreset("Deep", listOf(4f, 2f, 0f, 1f, 3f, 2f)),
        EqPreset("Electronic", listOf(4f, 2f, 0f, 0f, 3f, 5f)),
        EqPreset("Hip-Hop", listOf(5f, 3f, 0f, 1f, 2f, 1f)),
        EqPreset("Jazz", listOf(3f, 1f, 0f, 1f, 2f, 3f)),
        EqPreset("Latin", listOf(3f, 0f, 0f, 1f, 3f, 4f)),
        EqPreset("Loudness", listOf(5f, 3f, 0f, 0f, 3f, 4f)),
        EqPreset("Lounge", listOf(3f, 0f, 0f, 0f, 2f, 3f)),
        EqPreset("Piano", listOf(3f, 1f, 0f, 1f, 2f, 3f)),
        EqPreset("Pop", listOf(-1f, -1f, 2f, 3f, 2f, 0f)),
        EqPreset("R&B", listOf(4f, 2f, 0f, 1f, 2f, 1f)),
        EqPreset("Rock", listOf(4f, 2f, 0f, 1f, 3f, 4f)),
        EqPreset("Small Speakers", listOf(4f, 2f, 0f, -1f, -2f, -2f)),
        EqPreset("Spoken Word", listOf(-2f, -1f, 0f, 2f, 3f, 1f)),
        EqPreset("Treble Booster", listOf(0f, 0f, 0f, 1f, 3f, 5f)),
        EqPreset("Treble Reducer", listOf(0f, 0f, 0f, -2f, -3f, -3f)),
        EqPreset("Vocal Booster", listOf(-1f, -2f, 0f, 3f, 3f, 2f)),
    )

    val NOTE_NAMES: List<String> = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val CAMELOT_MAJOR: List<String> = listOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
    val CAMELOT_MINOR: List<String> = listOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

    val WHITE_KEYS: List<Int> = listOf(0, 2, 4, 5, 7, 9, 11)
    val BLACK_KEYS: List<Pair<Int, Float>> = listOf(1 to 0.68f, 3 to 1.68f, 6 to 3.68f, 8 to 4.68f, 10 to 5.68f)

    fun expandBasicToPro(basicGains: List<Float>): List<Float> {
        val out = MutableList(12) { 0f }
        BASIC_INDICES.forEachIndexed { idx, proIdx ->
            out[proIdx] = basicGains.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
        }
        return out
    }

    fun pitchClass(semitones: Float): Int {
        val mod = semitones.roundToInt() % 12
        return if (mod < 0) mod + 12 else mod
    }

    fun pitchKeyLabel(semitones: Float, minor: Boolean): String {
        val pc = pitchClass(semitones)
        return if (minor) "${CAMELOT_MINOR[pc]} / ${NOTE_NAMES[pc]} Min"
        else "${CAMELOT_MAJOR[pc]} / ${NOTE_NAMES[pc]} Maj"
    }

    /** Maps a tapped piano pitch class (0..11) to the shortest semitone shift in -6..+6. */
    fun shortestSemitoneShift(pitchClass: Int): Float {
        val s = ((pitchClass % 12) + 12) % 12
        return if (s > 6) (s - 12).toFloat() else s.toFloat()
    }
}
