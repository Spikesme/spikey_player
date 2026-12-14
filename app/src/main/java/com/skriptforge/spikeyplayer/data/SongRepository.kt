package com.skriptforge.spikeyplayer.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.skriptforge.spikeyplayer.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SongRepository(context: Context, private val gson: Gson) {
    private val scanner = MusicScanner(context)
    private val sharedPreferences =
        context.getSharedPreferences(PlaybackStateRepository.PREFS_NAME, Context.MODE_PRIVATE)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs = _songs.asStateFlow()

    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites = _favorites.asStateFlow()

    init {
        loadFavorites()
    }

    /** Scannt den MediaStore im Hintergrund, damit der UI-Thread nicht blockiert. */
    suspend fun loadSongs() {
        _songs.value = withContext(Dispatchers.IO) { scanner.scanSongs() }
    }

    private fun loadFavorites() {
        val favJson = sharedPreferences.getString("favorites", null) ?: return
        val type = object : TypeToken<Set<Long>>() {}.type
        _favorites.value = runCatching { gson.fromJson<Set<Long>>(favJson, type) }.getOrNull() ?: emptySet()
    }

    private fun saveFavorites() {
        sharedPreferences.edit().putString("favorites", gson.toJson(_favorites.value)).apply()
    }

    fun toggleFavorite(songId: Long) {
        val currentFavorites = _favorites.value.toMutableSet()
        if (!currentFavorites.remove(songId)) {
            currentFavorites.add(songId)
        }
        _favorites.value = currentFavorites
        saveFavorites()
    }
}
