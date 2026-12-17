package com.skriptforge.spikeyplayer.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class EqPresetTest {

    private val fiveBands = listOf(60, 230, 910, 3600, 14000)

    @Test
    fun `Stützfrequenzen ergeben genau die Preset-Werte`() {
        assertEquals(listOf(500, 300, -100, 300, 500), EqPreset.ROCK.levelsFor(fiveBands, -1500, 1500))
    }

    @Test
    fun `Normal ist überall null`() {
        assertEquals(List(10) { 0 }, EqPreset.FLAT.levelsFor(listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000), -1200, 1200))
    }

    @Test
    fun `Frequenzen außerhalb der Stützpunkte nehmen den Randwert`() {
        assertEquals(listOf(600, 0), EqPreset.BASS.levelsFor(listOf(20, 20000), -1500, 1500))
    }

    @Test
    fun `Zwischenwerte werden logarithmisch interpoliert und auf ganze dB gerundet`() {
        // Mitte zwischen 60 Hz (6 dB) und 230 Hz (4 dB) auf der Log-Achse: ~117 Hz → 5 dB
        assertEquals(listOf(500), EqPreset.BASS.levelsFor(listOf(117), -1500, 1500))
    }

    @Test
    fun `Pegel werden auf den Gerätebereich begrenzt`() {
        assertEquals(listOf(300, 300, -100, 300, 300), EqPreset.ROCK.levelsFor(fiveBands, -300, 300))
    }

    @Test
    fun `fromId findet Presets und liefert null für eigene Einstellungen`() {
        assertEquals(EqPreset.VOCAL, EqPreset.fromId("vocal"))
        assertEquals(null, EqPreset.fromId(null))
        assertEquals(null, EqPreset.fromId("gibtsnicht"))
    }
}
