package com.mystify.android.core

import android.content.Context
import android.provider.MediaStore
import java.io.File

/**
 * Queries Android MediaStore for direct POSIX audio file paths (zero file copying).
 */
object LocalMusicScanner {
    fun scanTracks(context: Context): List<TrackDto> {
        val out = mutableListOf<TrackDto>()
        val projection = arrayOf(
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext()) {
                    val path = cursor.getString(dataIdx) ?: continue
                    if (!File(path).exists()) continue
                    val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() } ?: File(path).nameWithoutExtension
                    val artist = cursor.getString(artistIdx)?.takeIf { it != "<unknown>" }.orEmpty()
                    val album = cursor.getString(albumIdx)?.takeIf { it != "<unknown>" }.orEmpty()
                    val durMs = cursor.getLong(durIdx).coerceAtLeast(0L)
                    out += TrackDto(
                        uri = "spotify:local:$path",
                        title = title,
                        artistNames = artist.ifBlank { "Local file" },
                        album = if (album.isNotBlank()) AlbumRefDto(uri = "", name = album) else null,
                        durationMs = durMs,
                        playable = true,
                    )
                }
            }
        }
        return out
    }

    fun uniqueFolders(tracks: List<TrackDto>): List<String> = tracks
        .mapNotNull { t -> t.uri.removePrefix("spotify:local:").takeIf { it.isNotBlank() } }
        .mapNotNull { File(it).parent }
        .distinct()
}
