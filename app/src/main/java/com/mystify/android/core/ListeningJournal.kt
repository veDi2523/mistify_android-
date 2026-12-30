package com.mystify.android.core

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File

@Serializable
data class PlayRecord(
    val uri: String,
    val title: String,
    val artistNames: String,
    val durationMs: Long,
    val playedAtMs: Long,
)

@Serializable
data class StatsSummary(
    val totalPlays: Int = 0,
    val totalMinutes: Long = 0L,
    val weeklyPlays: Int = 0,
    val weeklyMinutes: Long = 0L,
    val topTracks: List<Pair<String, Int>> = emptyList(),
    val topArtists: List<Pair<String, Int>> = emptyList(),
    val recent: List<PlayRecord> = emptyList(),
)

/**
 * Private on-device listening history journal (`filesDir/mystify/listening/plays.jsonl`).
 * Records stay strictly on the device and can be cleared anytime.
 */
class ListeningJournal(context: Context) {
    private val file: File = context.filesDir
        .resolve("mystify/listening/plays.jsonl")
        .apply { parentFile?.mkdirs() }

    private var lastRecordedUri: String = ""
    private var lastRecordedAtMs: Long = 0L

    @Synchronized
    fun recordPlay(track: TrackDto, nowMs: Long = System.currentTimeMillis()) {
        if (track.uri.isBlank()) return
        // Avoid duplicate rows from rapid state refreshes on the same song.
        if (track.uri == lastRecordedUri && (nowMs - lastRecordedAtMs) < 30_000L) return
        lastRecordedUri = track.uri
        lastRecordedAtMs = nowMs
        val rec = PlayRecord(
            uri = track.uri,
            title = track.title.ifBlank { "Untitled" },
            artistNames = track.artistNames.ifBlank { "Unknown artist" },
            durationMs = track.durationMs.coerceAtLeast(0L),
            playedAtMs = nowMs,
        )
        runCatching { file.appendText(bridgeJson.encodeToString(rec) + "\n") }
    }

    @Synchronized
    fun loadSummary(nowMs: Long = System.currentTimeMillis()): StatsSummary {
        if (!file.exists()) return StatsSummary()
        val weekAgo = nowMs - 7L * 24L * 60L * 60L * 1000L
        val records = file.useLines { seq ->
            seq.mapNotNull { line ->
                runCatching { bridgeJson.decodeFromString<PlayRecord>(line) }.getOrNull()
            }.toList()
        }
        val weekly = records.filter { it.playedAtMs >= weekAgo }
        val topTracks = records
            .groupingBy { "${it.title} — ${it.artistNames}" }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }
        val topArtists = records
            .groupingBy { it.artistNames }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }
        return StatsSummary(
            totalPlays = records.size,
            totalMinutes = records.sumOf { it.durationMs } / 60_000L,
            weeklyPlays = weekly.size,
            weeklyMinutes = weekly.sumOf { it.durationMs } / 60_000L,
            topTracks = topTracks,
            topArtists = topArtists,
            recent = records.asReversed().take(30),
        )
    }

    @Synchronized
    fun clear() {
        runCatching { file.delete() }
        lastRecordedUri = ""
        lastRecordedAtMs = 0L
    }
}
