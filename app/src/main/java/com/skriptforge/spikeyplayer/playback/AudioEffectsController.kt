package com.skriptforge.spikeyplayer.playback

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log

/**
 * Hängt Equalizer, Bass Boost und Virtualizer an die Audio-Session des Players. Lebt im
 * [PlaybackService], damit der Klang auch ohne geöffnete App (z. B. Bluetooth-Resume) gilt.
 *
 * Effekte, die das Gerät nicht kann oder die sich nicht anlegen lassen, bleiben null; die UI blendet
 * sie anhand von [info] aus. Fehler beim Setzen werden nur geloggt, nie an den Player weitergereicht.
 */
class AudioEffectsController(
    private val context: Context,
    private var settings: AudioEffectSettings
) {
    private var sessionId = NO_SESSION
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    /** Wechselt auf eine (neue) Audio-Session des Players. */
    fun attach(audioSessionId: Int) {
        if (audioSessionId == sessionId) return
        release()
        if (audioSessionId == NO_SESSION) return
        sessionId = audioSessionId

        equalizer = create("Equalizer") { Equalizer(PRIORITY, audioSessionId) }
            ?.keepIf { it.numberOfBands > 0 }
        bassBoost = create("BassBoost") { BassBoost(PRIORITY, audioSessionId) }
            ?.keepIf { it.strengthSupported }
        virtualizer = create("Virtualizer") { Virtualizer(PRIORITY, audioSessionId) }
            ?.keepIf { it.strengthSupported }

        // System-Equalizer (z. B. vom Hersteller) dürfen sich ebenfalls an die Session hängen
        sendControlSessionBroadcast(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
        applySettings()
    }

    fun update(newSettings: AudioEffectSettings) {
        settings = newSettings
        applySettings()
    }

    fun info(): AudioEffectsInfo {
        val eq = equalizer
        val frequencies = mutableListOf<Int>()
        var minLevel = 0
        var maxLevel = 0
        if (eq != null) {
            runCatching {
                val range = eq.bandLevelRange
                minLevel = range[0].toInt()
                maxLevel = range[1].toInt()
                for (band in 0 until eq.numberOfBands) {
                    frequencies += eq.getCenterFreq(band.toShort()) / 1000 // mHz → Hz
                }
            }.onFailure {
                Log.w(TAG, "Equalizer-Bänder nicht lesbar", it)
                frequencies.clear()
            }
        }
        return AudioEffectsInfo(
            bandFrequenciesHz = frequencies,
            minBandLevel = minLevel,
            maxBandLevel = maxLevel,
            bassBoostSupported = bassBoost != null,
            virtualizerSupported = virtualizer != null
        )
    }

    private fun applySettings() {
        val enabled = settings.enabled
        equalizer?.let { eq ->
            runCatching {
                val range = eq.bandLevelRange
                for (band in 0 until eq.numberOfBands) {
                    val level = settings.bandLevels.getOrElse(band) { 0 }
                        .coerceIn(range[0].toInt(), range[1].toInt())
                    eq.setBandLevel(band.toShort(), level.toShort())
                }
                eq.enabled = enabled
            }.onFailure { Log.w(TAG, "Equalizer konnte nicht gesetzt werden", it) }
        }
        bassBoost?.let { bb ->
            runCatching {
                val strength = settings.bassBoostStrength.coerceIn(0, AudioEffectSettings.MAX_STRENGTH)
                bb.setStrength(strength.toShort())
                bb.enabled = enabled && strength > 0
            }.onFailure { Log.w(TAG, "Bass Boost konnte nicht gesetzt werden", it) }
        }
        virtualizer?.let { v ->
            runCatching {
                val strength = settings.virtualizerStrength.coerceIn(0, AudioEffectSettings.MAX_STRENGTH)
                v.setStrength(strength.toShort())
                v.enabled = enabled && strength > 0
            }.onFailure { Log.w(TAG, "Virtualizer konnte nicht gesetzt werden", it) }
        }
    }

    fun release() {
        if (sessionId != NO_SESSION) {
            sendControlSessionBroadcast(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        equalizer = null
        bassBoost = null
        virtualizer = null
        sessionId = NO_SESSION
    }

    private fun sendControlSessionBroadcast(action: String) {
        val intent = Intent(action)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        context.sendBroadcast(intent)
    }

    /** Manche Geräte werfen beim Anlegen (Effekt fehlt, Engine belegt); dann ohne diesen Effekt weiter. */
    private inline fun <T> create(name: String, block: () -> T): T? = try {
        block()
    } catch (e: Exception) {
        Log.w(TAG, "$name nicht verfügbar", e)
        null
    }

    /** Gibt den Effekt frei, wenn er die Bedingung nicht erfüllt (sonst bliebe er an der Session hängen). */
    private inline fun <T : AudioEffect> T.keepIf(predicate: (T) -> Boolean): T? =
        if (runCatching { predicate(this) }.getOrDefault(false)) this else {
            release()
            null
        }

    private companion object {
        const val TAG = "AudioEffects"
        const val PRIORITY = 0
        // Gleicher Wert wie Media3 C.AUDIO_SESSION_ID_UNSET, das aber UnstableApi ist
        const val NO_SESSION = AudioManager.AUDIO_SESSION_ID_GENERATE
    }
}
