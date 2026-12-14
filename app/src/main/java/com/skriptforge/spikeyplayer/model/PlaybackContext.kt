package com.skriptforge.spikeyplayer.model

/**
 * Beschreibt, WAS gerade abgespielt wird (alle Titel, eine Playlist, die Favoriten, ...).
 * Wird persistiert, damit die Warteschlange nach einem App-Neustart aus derselben
 * Quelle wiederhergestellt werden kann.
 */
data class PlaybackContext(
    val type: Type,
    /** Playlist-ID, Künstlername, Ordnerpfad oder Sender-UUID, je nach [type]. */
    val id: String? = null,
    /** Anzeigename (Playlist-Name, Künstler, Ordnername, Sendername). */
    val name: String? = null
) {
    enum class Type { ALL, FAVORITES, PLAYLIST, ARTIST, FOLDER, RADIO }

    companion object {
        val ALL = PlaybackContext(Type.ALL)
        val FAVORITES = PlaybackContext(Type.FAVORITES)

        fun playlist(playlist: Playlist) = PlaybackContext(Type.PLAYLIST, playlist.id, playlist.name)
        fun artist(artist: String) = PlaybackContext(Type.ARTIST, artist, artist)
        fun folder(folderPath: String) =
            PlaybackContext(Type.FOLDER, folderPath, folderPath.substringAfterLast('/'))
        fun radio(station: RadioStation) = PlaybackContext(Type.RADIO, station.uuid, station.name)
    }
}
