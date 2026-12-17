package com.skriptforge.spikeyplayer.data

import android.content.Context
import androidx.core.content.edit
import com.skriptforge.spikeyplayer.playback.AudioEffectSettings

/**
 * Klang-Einstellungen in der gemeinsamen Datei spikey_player_prefs. Gelesen vom PlaybackService
 * (auch ohne geöffnete App), geschrieben vom MusicViewModel. Bewusst ohne Gson, damit keine
 * ProGuard-Regeln nötig sind.
 */
class AudioEffectsRepository(context: Context) {
    private val prefs =
        context.getSharedPreferences(PlaybackStateRepository.PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AudioEffectSettings = AudioEffectSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        // Leerer String = eigene Einstellungen (putString mit null würde den Schlüssel löschen)
        presetId = prefs.getString(KEY_PRESET, AudioEffectSettings().presetId)?.takeIf { it.isNotEmpty() },
        bandLevels = prefs.getString(KEY_BAND_LEVELS, null)
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList(),
        bassBoostStrength = prefs.getInt(KEY_BASS_BOOST, 0),
        virtualizerStrength = prefs.getInt(KEY_VIRTUALIZER, 0)
    )

    fun save(settings: AudioEffectSettings) {
        prefs.edit {
            putBoolean(KEY_ENABLED, settings.enabled)
            putString(KEY_PRESET, settings.presetId.orEmpty())
            putString(KEY_BAND_LEVELS, settings.bandLevels.joinToString(","))
            putInt(KEY_BASS_BOOST, settings.bassBoostStrength)
            putInt(KEY_VIRTUALIZER, settings.virtualizerStrength)
        }
    }

    private companion object {
        const val KEY_ENABLED = "fx_enabled"
        const val KEY_PRESET = "fx_preset"
        const val KEY_BAND_LEVELS = "fx_band_levels"
        const val KEY_BASS_BOOST = "fx_bass_boost_strength"
        const val KEY_VIRTUALIZER = "fx_virtualizer_strength"
    }
}
