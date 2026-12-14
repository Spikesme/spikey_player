package com.skriptforge.spikeyplayer.update

import android.content.Context
import androidx.core.content.edit
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository

/** Update-Einstellungen in der gemeinsamen Datei spikey_player_prefs. */
class UpdatePreferences(context: Context) {

    private val prefs =
        context.getSharedPreferences(PlaybackStateRepository.PREFS_NAME, Context.MODE_PRIVATE)

    var autoCheckEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CHECK, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_CHECK, value) }

    var lastCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_CHECK, value) }

    var skippedVersion: String?
        get() = prefs.getString(KEY_SKIPPED_VERSION, null)
        set(value) = prefs.edit { putString(KEY_SKIPPED_VERSION, value) }

    /** true, wenn die letzte automatische Prüfung mindestens 24 h zurückliegt (oder die Uhr zurückgestellt wurde). */
    fun isAutoCheckDue(now: Long = System.currentTimeMillis()): Boolean {
        val last = lastCheckMillis
        return last == 0L || now < last || now - last >= AUTO_CHECK_INTERVAL_MS
    }

    companion object {
        private const val KEY_AUTO_CHECK = "update_auto_check"
        private const val KEY_LAST_CHECK = "update_last_check"
        private const val KEY_SKIPPED_VERSION = "update_skipped_version"
        const val AUTO_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}
