package com.skriptforge.spikeyplayer.playback

import android.os.Bundle
import androidx.annotation.StringRes
import com.skriptforge.spikeyplayer.R
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Klang-Einstellungen (Equalizer, Bass Boost, Virtualizer). Gilt global für alle Ausgabegeräte.
 *
 * @param bandLevels Pegel je Equalizer-Band in Millibel (100 mB = 1 dB). Die Anzahl der Bänder
 *   hängt vom Gerät ab; eine leere Liste bedeutet "alle Bänder auf 0".
 * @param presetId ID des gewählten [EqPreset], null bei eigenen Einstellungen.
 * @param bassBoostStrength Stärke 0..1000.
 * @param virtualizerStrength Stärke 0..1000.
 */
data class AudioEffectSettings(
    val enabled: Boolean = false,
    val presetId: String? = EqPreset.FLAT.id,
    val bandLevels: List<Int> = emptyList(),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
) {
    fun toBundle(): Bundle = Bundle().apply {
        putBoolean(KEY_ENABLED, enabled)
        putIntArray(KEY_BAND_LEVELS, bandLevels.toIntArray())
        putInt(KEY_BASS_BOOST, bassBoostStrength)
        putInt(KEY_VIRTUALIZER, virtualizerStrength)
    }

    companion object {
        const val MAX_STRENGTH = 1000
        private const val KEY_ENABLED = "fx_enabled"
        private const val KEY_BAND_LEVELS = "fx_band_levels"
        private const val KEY_BASS_BOOST = "fx_bass_boost"
        private const val KEY_VIRTUALIZER = "fx_virtualizer"

        /** Liest Einstellungen aus einem Session-Command; null, wenn das Bundle keine enthält. */
        fun fromBundle(bundle: Bundle): AudioEffectSettings? {
            if (!bundle.containsKey(KEY_ENABLED)) return null
            return AudioEffectSettings(
                enabled = bundle.getBoolean(KEY_ENABLED),
                presetId = null, // nur für die UI relevant
                bandLevels = bundle.getIntArray(KEY_BAND_LEVELS)?.toList() ?: emptyList(),
                bassBoostStrength = bundle.getInt(KEY_BASS_BOOST),
                virtualizerStrength = bundle.getInt(KEY_VIRTUALIZER)
            )
        }
    }
}

/**
 * Was das Gerät an Klangeffekten unterstützt. Kommt vom [PlaybackService], weil nur der die Effekte
 * an die Audio-Session des Players hängt.
 *
 * @param bandFrequenciesHz Mittenfrequenz je Equalizer-Band; leer, wenn kein Equalizer verfügbar ist.
 */
data class AudioEffectsInfo(
    val bandFrequenciesHz: List<Int>,
    val minBandLevel: Int,
    val maxBandLevel: Int,
    val bassBoostSupported: Boolean,
    val virtualizerSupported: Boolean
) {
    val hasEqualizer: Boolean get() = bandFrequenciesHz.isNotEmpty()
    val isAvailable: Boolean get() = hasEqualizer || bassBoostSupported || virtualizerSupported

    fun toBundle(): Bundle = Bundle().apply {
        putIntArray(KEY_FREQUENCIES, bandFrequenciesHz.toIntArray())
        putInt(KEY_MIN_LEVEL, minBandLevel)
        putInt(KEY_MAX_LEVEL, maxBandLevel)
        putBoolean(KEY_BASS_SUPPORTED, bassBoostSupported)
        putBoolean(KEY_VIRTUALIZER_SUPPORTED, virtualizerSupported)
    }

    companion object {
        private const val KEY_FREQUENCIES = "fx_info_frequencies"
        private const val KEY_MIN_LEVEL = "fx_info_min_level"
        private const val KEY_MAX_LEVEL = "fx_info_max_level"
        private const val KEY_BASS_SUPPORTED = "fx_info_bass_supported"
        private const val KEY_VIRTUALIZER_SUPPORTED = "fx_info_virtualizer_supported"

        fun fromBundle(bundle: Bundle): AudioEffectsInfo? {
            if (!bundle.containsKey(KEY_FREQUENCIES)) return null
            return AudioEffectsInfo(
                bandFrequenciesHz = bundle.getIntArray(KEY_FREQUENCIES)?.toList() ?: emptyList(),
                minBandLevel = bundle.getInt(KEY_MIN_LEVEL),
                maxBandLevel = bundle.getInt(KEY_MAX_LEVEL),
                bassBoostSupported = bundle.getBoolean(KEY_BASS_SUPPORTED),
                virtualizerSupported = bundle.getBoolean(KEY_VIRTUALIZER_SUPPORTED)
            )
        }
    }
}

/**
 * Eigene Presets, unabhängig von den Presets des Geräts. Die Kurve ist über feste Stützfrequenzen
 * definiert und wird auf die tatsächlichen Bänder des Geräts umgerechnet (logarithmisch interpoliert),
 * damit sie mit 5, 6 oder 10 Bändern gleich klingt.
 */
enum class EqPreset(val id: String, @StringRes val labelRes: Int, private val gainsDb: List<Float>) {
    FLAT("flat", R.string.fx_preset_flat, listOf(0f, 0f, 0f, 0f, 0f)),
    BASS("bass", R.string.fx_preset_bass, listOf(6f, 4f, 0f, 0f, 0f)),
    ROCK("rock", R.string.fx_preset_rock, listOf(5f, 3f, -1f, 3f, 5f)),
    POP("pop", R.string.fx_preset_pop, listOf(-1f, 2f, 4f, 2f, -1f)),
    VOCAL("vocal", R.string.fx_preset_vocal, listOf(-2f, -1f, 3f, 4f, 1f)),
    CLASSICAL("classical", R.string.fx_preset_classical, listOf(4f, 2f, -1f, 2f, 3f));

    /** Pegel in Millibel für die gegebenen Bandfrequenzen, auf ganze dB gerundet und begrenzt. */
    fun levelsFor(frequenciesHz: List<Int>, minLevel: Int, maxLevel: Int): List<Int> =
        frequenciesHz.map { freq ->
            val db = interpolateDb(freq)
            (db.roundToInt() * 100).coerceIn(minLevel, maxLevel)
        }

    private fun interpolateDb(freqHz: Int): Float {
        val x = log10(freqHz.coerceAtLeast(1).toFloat())
        val xs = ANCHOR_FREQUENCIES_HZ.map { log10(it) }
        if (x <= xs.first()) return gainsDb.first()
        if (x >= xs.last()) return gainsDb.last()
        val i = xs.indexOfLast { it <= x }
        val t = (x - xs[i]) / (xs[i + 1] - xs[i])
        return gainsDb[i] + t * (gainsDb[i + 1] - gainsDb[i])
    }

    companion object {
        private val ANCHOR_FREQUENCIES_HZ = listOf(60f, 230f, 910f, 3600f, 14000f)

        fun fromId(id: String?): EqPreset? = entries.find { it.id == id }
    }
}
