package com.skriptforge.spikeyplayer.data

import android.content.Context
import androidx.core.content.edit
import androidx.media3.common.Player
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.skriptforge.spikeyplayer.model.PlaybackContext
import com.skriptforge.spikeyplayer.model.RadioStation

/**
 * Persistiert den Wiedergabezustand (letzter Titel, Position, Repeat/Shuffle, Abspielkontext,
 * Warteschlange, Sleep-Timer), damit App und PlaybackService ihn unabhängig voneinander
 * wiederherstellen können.
 */
class PlaybackStateRepository(context: Context, private val gson: Gson) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class SavedState(
        val mediaId: String?,
        val position: Long,
        val repeatMode: Int,
        val shuffleModeEnabled: Boolean,
        val context: PlaybackContext?,
        val queueIds: List<Long>,
        val radioStation: RadioStation?
    )

    fun load(): SavedState = SavedState(
        mediaId = prefs.getString(KEY_SONG_ID, null),
        position = prefs.getLong(KEY_POSITION, 0L),
        repeatMode = prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF),
        shuffleModeEnabled = prefs.getBoolean(KEY_SHUFFLE_MODE, false),
        context = loadContext(),
        queueIds = prefs.getString(KEY_QUEUE_IDS, null)
            ?.split(',')
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList(),
        radioStation = loadRadioStation()
    )

    fun loadContext(): PlaybackContext? = loadJson(KEY_CONTEXT, PlaybackContext::class.java)

    fun loadRadioStation(): RadioStation? = loadJson(KEY_RADIO_STATION, RadioStation::class.java)

    /** Fortschritt und Wiedergabemodi; wird häufig aufgerufen (alle paar Sekunden). */
    fun saveProgress(mediaId: String, position: Long, repeatMode: Int, shuffleModeEnabled: Boolean) {
        prefs.edit {
            putString(KEY_SONG_ID, mediaId)
            putLong(KEY_POSITION, position)
            putInt(KEY_REPEAT_MODE, repeatMode)
            putBoolean(KEY_SHUFFLE_MODE, shuffleModeEnabled)
        }
    }

    /** Welche Quelle gespielt wird und welche Titel in welcher Reihenfolge in der Warteschlange sind. */
    fun saveQueue(context: PlaybackContext, queueIds: List<Long>) {
        prefs.edit {
            putString(KEY_CONTEXT, gson.toJson(context))
            putString(KEY_QUEUE_IDS, queueIds.joinToString(","))
        }
    }

    fun saveRadio(station: RadioStation) {
        prefs.edit {
            putString(KEY_CONTEXT, gson.toJson(PlaybackContext.radio(station)))
            putString(KEY_RADIO_STATION, gson.toJson(station))
            putString(KEY_QUEUE_IDS, "")
        }
    }

    fun saveSleepTimerEnd(endMillis: Long) {
        prefs.edit { putLong(KEY_SLEEP_TIMER_END, endMillis) }
    }

    fun getSleepTimerEnd(): Long = prefs.getLong(KEY_SLEEP_TIMER_END, 0L)

    private fun <T> loadJson(key: String, type: Class<T>): T? {
        val json = prefs.getString(key, null) ?: return null
        return try {
            gson.fromJson(json, type)
        } catch (e: JsonSyntaxException) {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "spikey_player_prefs"
        private const val KEY_SONG_ID = "last_song_id"
        private const val KEY_POSITION = "last_position"
        private const val KEY_REPEAT_MODE = "last_repeat_mode"
        private const val KEY_SHUFFLE_MODE = "last_shuffle_mode"
        private const val KEY_CONTEXT = "playback_context"
        private const val KEY_QUEUE_IDS = "last_queue_ids"
        private const val KEY_RADIO_STATION = "last_radio_station"
        private const val KEY_SLEEP_TIMER_END = "sleep_timer_end"
    }
}
