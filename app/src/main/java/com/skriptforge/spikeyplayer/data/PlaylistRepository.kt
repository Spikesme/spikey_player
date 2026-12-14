package com.skriptforge.spikeyplayer.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.skriptforge.spikeyplayer.model.Playlist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class PlaylistRepository(context: Context, private val gson: Gson) {
    private val sharedPreferences =
        context.getSharedPreferences(PlaybackStateRepository.PREFS_NAME, Context.MODE_PRIVATE)

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists = _playlists.asStateFlow()

    init {
        loadPlaylists()
    }

    private fun loadPlaylists() {
        val playlistJson = sharedPreferences.getString("playlists", null) ?: return
        val type = object : TypeToken<List<Playlist>>() {}.type
        _playlists.value = runCatching { gson.fromJson<List<Playlist>>(playlistJson, type) }.getOrNull() ?: emptyList()
    }

    private fun savePlaylists() {
        sharedPreferences.edit().putString("playlists", gson.toJson(_playlists.value)).apply()
    }

    fun createPlaylist(name: String) {
        val newPlaylist = Playlist(id = UUID.randomUUID().toString(), name = name)
        _playlists.value = _playlists.value + newPlaylist
        savePlaylists()
    }

    fun deletePlaylists(playlistIds: Set<String>) {
        _playlists.value = _playlists.value.filterNot { playlistIds.contains(it.id) }
        savePlaylists()
    }

    fun addSongToPlaylist(playlistId: String, songId: Long) {
        _playlists.value = _playlists.value.map {
            if (it.id == playlistId && !it.songIds.contains(songId)) {
                it.copy(songIds = it.songIds + songId)
            } else it
        }
        savePlaylists()
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Long) {
        _playlists.value = _playlists.value.map {
            if (it.id == playlistId) {
                it.copy(songIds = it.songIds - songId)
            } else it
        }
        savePlaylists()
    }
}
