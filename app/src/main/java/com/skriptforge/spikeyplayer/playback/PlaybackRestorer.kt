package com.skriptforge.spikeyplayer.playback

import android.content.Context
import com.google.gson.Gson
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository
import com.skriptforge.spikeyplayer.data.PlaylistRepository
import com.skriptforge.spikeyplayer.data.SongRepository

/**
 * Stellt die Warteschlange ohne laufende UI wieder her, z. B. wenn der Nutzer nach dem
 * Beenden der App über Bluetooth-Kopfhörer oder die Medientasten auf "Play" drückt.
 */
class PlaybackRestorer(context: Context) {
    private val appContext = context.applicationContext
    private val gson = Gson()

    suspend fun restore(): RestoredQueue? {
        val stateRepository = PlaybackStateRepository(appContext, gson)
        val saved = stateRepository.load()
        if (saved.mediaId == null && saved.context == null) return null

        val songRepository = SongRepository(appContext, gson)
        val playlistRepository = PlaylistRepository(appContext, gson)
        songRepository.loadSongs()

        return QueueResolver.resolve(
            saved = saved,
            songs = songRepository.songs.value,
            favorites = songRepository.favorites.value,
            playlists = playlistRepository.playlists.value
        )
    }
}
