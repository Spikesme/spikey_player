package com.skriptforge.spikeyplayer.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun twoDigitMinorIsNewerThanSingleDigit() {
        assertTrue(VersionComparator.compare("1.10", "1.9") > 0)
        assertTrue(VersionComparator.compare("1.9", "1.10") < 0)
    }

    @Test
    fun tagPrefixIsIgnored() {
        assertEquals(0, VersionComparator.compare("v1.3", "1.3"))
        assertTrue(VersionComparator.compare("v1.3", "1.2") > 0)
        assertEquals("1.3", VersionComparator.normalize("v1.3"))
    }

    @Test
    fun missingPartsCountAsZero() {
        assertEquals(0, VersionComparator.compare("1.3", "1.3.0"))
        assertTrue(VersionComparator.compare("1.3.1", "1.3") > 0)
        assertTrue(VersionComparator.compare("2.0", "1.99.99") > 0)
    }

    @Test
    fun suffixesAreIgnored() {
        assertEquals(0, VersionComparator.compare("1.4-beta", "1.4"))
    }
}
