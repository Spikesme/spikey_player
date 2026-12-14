package com.skriptforge.spikeyplayer.playback

import androidx.media3.common.MediaItem
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository
import com.skriptforge.spikeyplayer.model.PlaybackContext
import com.skriptforge.spikeyplayer.model.Playlist
import com.skriptforge.spikeyplayer.model.Song
import com.skriptforge.spikeyplayer.model.folderPath

data class RestoredQueue(
    val mediaItems: List<MediaItem>,
    val startIndex: Int,
    val positionMs: Long,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
    val context: PlaybackContext
)

/**
 * Baut aus dem gespeicherten Zustand die Warteschlange wieder auf, und zwar aus der
 * Quelle, die zuletzt gespielt wurde (Playlist, Favoriten, Künstler, Ordner, alle Titel, Radio).
 * Wird sowohl vom ViewModel als auch vom PlaybackService (Bluetooth-/Medientasten-Wiederaufnahme) genutzt.
 */
object QueueResolver {

    /** Die Titel, die zu einem Abspielkontext gehören, in Bibliotheksreihenfolge. */
    fun songsFor(
        context: PlaybackContext?,
        songs: List<Song>,
        favorites: Set<Long>,
        playlists: List<Playlist>
    ): List<Song> = when (context?.type) {
        null, PlaybackContext.Type.ALL -> songs
        PlaybackContext.Type.FAVORITES -> songs.filter { it.id in favorites }
        PlaybackContext.Type.PLAYLIST -> {
            val ids = playlists.find { it.id == context.id }?.songIds?.toSet() ?: emptySet()
            songs.filter { it.id in ids }
        }
        PlaybackContext.Type.ARTIST -> songs.filter { it.artist == context.id }
        PlaybackContext.Type.FOLDER -> songs.filter { it.folderPath == context.id }
        PlaybackContext.Type.RADIO -> emptyList()
    }

    fun resolve(
        saved: PlaybackStateRepository.SavedState,
        songs: List<Song>,
        favorites: Set<Long>,
        playlists: List<Playlist>
    ): RestoredQueue? {
        val context = saved.context
        if (saved.mediaId == null && context == null) return null

        if (context?.type == PlaybackContext.Type.RADIO) {
            val station = saved.radioStation ?: return null
            return RestoredQueue(
                mediaItems = listOf(station.toMediaItem()),
                startIndex = 0,
                positionMs = 0L,
                repeatMode = saved.repeatMode,
                shuffleModeEnabled = saved.shuffleModeEnabled,
                context = context
            )
        }

        if (songs.isEmpty()) return null

        var resolvedContext = context ?: PlaybackContext.ALL
        var queue = songsFor(resolvedContext, songs, favorites, playlists)

        // Quelle existiert nicht mehr (z. B. gelöschte Playlist): die zuletzt gespielte Reihenfolge verwenden.
        if (queue.isEmpty() && saved.queueIds.isNotEmpty()) {
            val byId = songs.associateBy { it.id }
            queue = saved.queueIds.mapNotNull { byId[it] }
        }
        if (queue.isEmpty()) {
            queue = songs
            resolvedContext = PlaybackContext.ALL
        }

        val lastId = saved.mediaId?.toLongOrNull()
        val startIndex = queue.indexOfFirst { it.id == lastId }
        return RestoredQueue(
            mediaItems = queue.toMediaItems(),
            startIndex = startIndex.coerceAtLeast(0),
            positionMs = if (startIndex >= 0) saved.position else 0L,
            repeatMode = saved.repeatMode,
            shuffleModeEnabled = saved.shuffleModeEnabled,
            context = resolvedContext
        )
    }
}
