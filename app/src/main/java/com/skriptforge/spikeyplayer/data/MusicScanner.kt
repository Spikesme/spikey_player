package com.skriptforge.spikeyplayer.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.skriptforge.spikeyplayer.model.Song

class MusicScanner(private val context: Context) {

    fun scanSongs(): List<Song> {
        val songList = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA
        )

        // Sehr kurze Clips (unter 10 Sekunden) schon in der Abfrage ausschließen
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
        // Groß-/Kleinschreibung beim Sortieren ignorieren
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val cursor = try {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
        } catch (e: SecurityException) {
            // Berechtigung noch nicht erteilt
            null
        }

        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dataColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (it.moveToNext()) {
                val path = it.getString(dataColumn) ?: ""

                // WhatsApp-Sprachnachrichten und -Audios ausschließen
                if (path.contains("WhatsApp", ignoreCase = true)) continue

                val id = it.getLong(idColumn)
                val albumId = it.getLong(albumIdColumn)

                songList.add(
                    Song(
                        id = id,
                        title = it.getString(titleColumn) ?: "Unknown",
                        artist = it.getString(artistColumn) ?: "Unknown",
                        album = it.getString(albumColumn) ?: "Unknown",
                        duration = it.getLong(durationColumn),
                        contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                        albumArtUri = ContentUris.withAppendedId(ALBUM_ART_URI, albumId),
                        path = path
                    )
                )
            }
        }
        return songList
    }

    companion object {
        private const val MIN_DURATION_MS = 10_000L
        private val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}
