package com.mystify.android.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

val bridgeJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
}

val commandJson = Json {
    classDiscriminator = "type"
    encodeDefaults = true
}

sealed interface BridgeResult<out T> {
    data class Success<T>(val data: T) : BridgeResult<T>
    data class Failure(val message: String) : BridgeResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.data
}

inline fun <reified T> decodeBridgeResult(
    raw: String,
    json: Json = bridgeJson,
): BridgeResult<T> {
    return try {
        val element = json.parseToJsonElement(raw)
        if (element is JsonObject && element.size == 1 && element.containsKey("error")) {
            val err = runCatching { element["error"]?.jsonPrimitive?.content }.getOrNull()
            if (!err.isNullOrBlank()) return BridgeResult.Failure(err)
        }
        BridgeResult.Success(json.decodeFromString<T>(raw))
    } catch (e: Exception) {
        BridgeResult.Failure(e.message ?: "Failed to decode native response")
    }
}

@Serializable
data class OkDto(val ok: Boolean = false)

@Serializable
data class SessionInfoDto(
    val authenticated: Boolean = false,
    val username: String? = null,
)

@Serializable
data class DeviceCodeDto(
    val deviceCode: String = "",
    val userCode: String = "",
    val verificationUri: String = "",
    val verificationUriComplete: String = "",
    val expiresIn: Long = 0L,
    val interval: Long = 5L,
)

@Serializable
data class DevicePollDto(
    val status: String = "pending",
    val username: String? = null,
)

@Serializable
data class ImageSourceDto(
    val url: String = "",
    val width: Int? = null,
    val height: Int? = null,
)

@Serializable
data class ImageSetDto(
    val sources: List<ImageSourceDto> = emptyList(),
) {
    fun pick(targetWidth: Int = 640): String? {
        if (sources.isEmpty()) return null
        val larger = sources
            .filter { (it.width ?: it.height ?: 0) >= targetWidth }
            .minByOrNull { it.width ?: it.height ?: Int.MAX_VALUE }
        return (larger ?: sources.maxByOrNull { it.width ?: it.height ?: 0 })?.url?.takeIf { it.isNotBlank() }
    }
}

@Serializable
data class ArtistRefDto(
    val uri: String = "",
    val name: String = "",
)

@Serializable
data class AlbumRefDto(
    val uri: String = "",
    val name: String = "",
)

@Serializable
data class TrackDto(
    val uri: String = "",
    val title: String = "",
    val artists: List<ArtistRefDto> = emptyList(),
    @SerialName("artist_names") val artistNames: String = "",
    val album: AlbumRefDto? = null,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    val art: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    val playable: Boolean = true,
    val explicit: Boolean = false,
    @SerialName("track_number") val trackNumber: Int = 0,
    @SerialName("disc_number") val discNumber: Int = 1,
    val playcount: Long? = null,
)

@Serializable
data class CardDto(
    val uri: String = "",
    val kind: String = "Other",
    val title: String = "",
    val subtitle: String = "",
    val art: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    val round: Boolean = false,
    val track: TrackDto? = null,
)

@Serializable
data class HomeChipDto(
    val id: String = "",
    val label: String = "",
)

@Serializable
data class HomeSectionDto(
    val uri: String = "",
    val title: String = "",
    val subtitle: String = "",
    val cards: List<CardDto> = emptyList(),
)

@Serializable
data class HomeDataDto(
    val greeting: String = "",
    val chips: List<HomeChipDto> = emptyList(),
    val sections: List<HomeSectionDto> = emptyList(),
)

@Serializable
data class SearchDataDto(
    val query: String = "",
    val tracks: List<TrackDto> = emptyList(),
    val albums: List<CardDto> = emptyList(),
    val artists: List<CardDto> = emptyList(),
    val playlists: List<CardDto> = emptyList(),
)

@Serializable
data class LibraryItemDto(
    val uri: String = "",
    val kind: String = "Playlist",
    val name: String = "",
    val subtitle: String = "",
    val art: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    val pinned: Boolean = false,
    val count: Long? = null,
    val collaborative: Boolean = false,
)

@Serializable
data class LibraryDto(
    val items: List<LibraryItemDto> = emptyList(),
    val totalCount: Long = 0L,
)

@Serializable
data class PlaylistPageDto(
    val uri: String = "",
    val title: String = "",
    val description: String = "",
    val owner: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val art: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    val tracks: List<TrackDto> = emptyList(),
    @SerialName("total_tracks") val totalTracks: Long = 0L,
    @SerialName("total_ms") val totalMs: Long = 0L,
    val followers: Long = 0L,
)

@Serializable
data class AlbumPageDto(
    val uri: String = "",
    val title: String = "",
    val artists: List<ArtistRefDto> = emptyList(),
    @SerialName("artist_names") val artistNames: String = "",
    val art: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    val tracks: List<TrackDto> = emptyList(),
    @SerialName("total_ms") val totalMs: Long = 0L,
    val year: String = "",
    @SerialName("album_type") val albumType: String = "",
    val label: String = "",
)

@Serializable
data class ArtistPageDto(
    val uri: String = "",
    val name: String = "",
    val bio: String = "",
    @SerialName("monthly_listeners") val monthlyListeners: Long = 0L,
    val followers: Long = 0L,
    val art: ImageSetDto = ImageSetDto(),
    @SerialName("header_art") val headerArt: ImageSetDto = ImageSetDto(),
    val color: Long? = null,
    @SerialName("top_tracks") val topTracks: List<TrackDto> = emptyList(),
    val albums: List<CardDto> = emptyList(),
    val singles: List<CardDto> = emptyList(),
    val verified: Boolean = false,
)

@Serializable
data class PlayerStateDto(
    val nowPlaying: TrackDto? = null,
    val contextUri: String = "",
    val contextLabel: String = "",
    val contextLen: Int = 0,
    val contextIndex: Int = 0,
    val shuffle: Boolean = false,
    val repeat: String = "off",
    val autoAdvance: Boolean = true,
    val audioLoading: Boolean = false,
    val playing: Boolean = false,
    val paused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.8f,
    val error: String? = null,
    val formatLabel: String = "",
    val queuedCount: Int = 0,
    val upcomingCount: Int = 0,
    val playbackGeneration: Long = 0L,
)

@Serializable
data class SyllableDto(
    val start: Int = 0,
    @SerialName("start_ms") val startMs: Long = 0L,
    @SerialName("end_ms") val endMs: Long? = null,
)

@Serializable
data class LyricLineDto(
    @SerialName("start_ms") val startMs: Long = 0L,
    @SerialName("end_ms") val endMs: Long? = null,
    val words: String = "",
    val syllables: List<SyllableDto> = emptyList(),
    val translation: String? = null,
    @SerialName("background_words") val backgroundWords: String? = null,
    @SerialName("is_background") val isBackground: Boolean = false,
)

@Serializable
data class LyricsDto(
    @SerialName("sync_type") val syncType: String = "",
    val lines: List<LyricLineDto> = emptyList(),
    val provider: String? = null,
    @SerialName("provider_display_name") val providerDisplayName: String? = null,
    val language: String? = null,
    @SerialName("is_rtl") val isRtl: Boolean = false,
)

@Serializable
data class UpcomingItemDto(
    val index: Int = 0,
    val source: String = "context",
    val track: TrackDto = TrackDto(),
)

@Serializable
data class EqConfigDto(
    val enabled: Boolean = false,
    val gains: List<Float> = List(12) { 0f },
    val effectIndex: Int = 0,
    val pitchSemitones: Float = 0f,
    val pitchCurrentOnly: Boolean = false,
    val autoPreamp: Boolean = true,
)

@Serializable
data class AudioSettingsDto(
    val streamingQualityIndex: Int = 0,
    val normalizeVolume: Boolean = true,
    val volumeLevel: String = "normal",
    val crossfadeEnabled: Boolean = false,
    val crossfadeSecs: Int = 5,
    val smartCrossfade: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val autoAdvance: Boolean = true,
    val shuffleMode: String = "random",
    val keepQueue: Boolean = false,
    val pauseOnDisconnect: Boolean = true,
)

@Serializable
data class CastSpeakerDto(
    val id: String = "",
    val name: String = "",
    val model: String = "",
    val video: Boolean = false,
)

@Serializable
sealed interface PlayerCommandDto {
    @Serializable
    @SerialName("PlayContext")
    data class PlayContext(
        val label: String,
        val uri: String,
        val tracks: List<TrackDto>,
        val start: Int,
    ) : PlayerCommandDto

    @Serializable
    @SerialName("PlayTrack")
    data class PlayTrack(val track: TrackDto) : PlayerCommandDto

    @Serializable
    @SerialName("TogglePause")
    data object TogglePause : PlayerCommandDto

    @Serializable
    @SerialName("Pause")
    data object Pause : PlayerCommandDto

    @Serializable
    @SerialName("Next")
    data object Next : PlayerCommandDto

    @Serializable
    @SerialName("Previous")
    data object Previous : PlayerCommandDto

    @Serializable
    @SerialName("SeekMs")
    data class SeekMs(val ms: Long) : PlayerCommandDto

    @Serializable
    @SerialName("SetVolume")
    data class SetVolume(val volume: Float) : PlayerCommandDto

    @Serializable
    @SerialName("ToggleShuffle")
    data object ToggleShuffle : PlayerCommandDto

    @Serializable
    @SerialName("SetShuffleMode")
    data class SetShuffleMode(val mode: String) : PlayerCommandDto

    @Serializable
    @SerialName("SetSmartCrossfade")
    data class SetSmartCrossfade(val enabled: Boolean) : PlayerCommandDto

    @Serializable
    @SerialName("CycleRepeat")
    data object CycleRepeat : PlayerCommandDto

    @Serializable
    @SerialName("SetRepeat")
    data class SetRepeat(val mode: String) : PlayerCommandDto

    @Serializable
    @SerialName("PlayNext")
    data class PlayNext(val track: TrackDto) : PlayerCommandDto

    @Serializable
    @SerialName("AddToQueue")
    data class AddToQueue(val track: TrackDto) : PlayerCommandDto

    @Serializable
    @SerialName("PlayUpcoming")
    data class PlayUpcoming(val index: Int) : PlayerCommandDto

    @Serializable
    @SerialName("MoveUpcoming")
    data class MoveUpcoming(val from: Int, val to: Int) : PlayerCommandDto

    @Serializable
    @SerialName("ClearUpcoming")
    data object ClearUpcoming : PlayerCommandDto

    @Serializable
    @SerialName("Stop")
    data object Stop : PlayerCommandDto
}
