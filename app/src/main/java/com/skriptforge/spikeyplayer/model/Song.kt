package com.skriptforge.spikeyplayer.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val path: String
) {
    companion object {
        /** Pseudo-ID für Webradio-Streams, die als "Song" im Mini-Player angezeigt werden. */
        const val RADIO_ID = -1L
    }
}

/** Übergeordneter Ordner des Titels; leer, wenn der Pfad keinen Ordner enthält. */
val Song.folderPath: String
    get() = path.substringBeforeLast('/', "")

val Song.isRadio: Boolean
    get() = id == Song.RADIO_ID
