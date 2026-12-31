package com.wanderwildwood.dajiki.write

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SheetListTest {
    private val nov8 = LocalDate.of(2026, 11, 8)

    @Test
    fun aDatedNameIsTakenApart() {
        assertEquals(DatedName(nov8, null, ""), datedName("2026-11-08.txt"))
        assertEquals(DatedName(nov8, LocalTime.of(19, 12), ""), datedName("2026-11-08 1912.md"))
        assertEquals(DatedName(nov8, LocalTime.of(19, 12), " (1)"), datedName("2026-11-08 1912 (1).txt"))
        assertEquals(DatedName(nov8, null, " (this phone)"), datedName("2026-11-08 (this phone).txt"))
    }

    @Test
    fun aChosenNameIsKept() {
        assertNull(datedName("Letter to Ada.txt"))
        assertNull(datedName("2026-11-08 walk.txt"))
        assertNull(datedName("2026-02-31.txt"))
        assertNull(datedName("2026-11-08 9999.txt"))
        assertEquals("Letter to Ada", ownName("Letter to Ada.txt"))
        assertEquals("Ch. 2", ownName("Ch. 2"))
    }

    @Test
    fun theSixDaysBeforeTodayGoByWeekday() {
        assertFalse(isThisWeek(nov8, nov8))
        assertTrue(isThisWeek(nov8.minusDays(1), nov8))
        assertTrue(isThisWeek(nov8.minusDays(6), nov8))
        assertFalse(isThisWeek(nov8.minusDays(7), nov8))
        assertFalse(isThisWeek(nov8.plusDays(1), nov8))
    }

    @Test
    fun theFirstLineWithWordsIsShown() {
        assertEquals("The frost came", firstLine("\n  The frost came \nearly".toByteArray(), cut = false))
        assertEquals("", firstLine(ByteArray(0), cut = false))
        assertEquals("", firstLine("\n\n".toByteArray(), cut = false))
        assertEquals("\u2026", firstLine("\n\n".toByteArray(), cut = true))
    }

    @Test
    fun aLetterSplitByTheCutIsNoFault() {
        val bytes = "caf\u00e9".toByteArray()
        assertEquals("caf", firstLine(bytes.copyOf(bytes.size - 1), cut = true))
        assertNull(firstLine(bytes.copyOf(bytes.size - 1), cut = false))
        assertNull(firstLine(byteArrayOf(0x41, 0xFF.toByte(), 0x41), cut = false))
    }
}
