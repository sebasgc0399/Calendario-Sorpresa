package com.calendariosorpresas.app.ui.picker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay

/**
 * The picker's dates (U2.1, U2.3, U2.4 and U2.6): no year, a page per month
 * with its own number of days, 29 February allowed, stored as "--MM-DD" in
 * the rules' format, and the impossible dates refused by the client.
 */
class PickerDatesTest {

    /** The couple doc's format, as the rules check it (U2.6, ux-contract S3). */
    private val rulesFormat = Regex("^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$")

    @Test
    fun `February shows 1 to 29, April, June, September and November 1 to 30, the rest 1 to 31`() {
        assertEquals(listOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31), (1..12).map(::daysInMonth))
    }

    @Test
    fun `a stored date reads as its month and day`() {
        assertEquals(MonthDay.of(4, 7), parsePickerDate("--04-07"))
        assertEquals(MonthDay.of(11, 3), parsePickerDate("--11-03"))
        assertEquals(MonthDay.of(1, 1), parsePickerDate("--01-01"))
        assertEquals(MonthDay.of(12, 31), parsePickerDate("--12-31"))
    }

    @Test
    fun `29 February is a date the picker offers, reads and stores`() {
        assertEquals(MonthDay.of(2, 29), parsePickerDate("--02-29"))
        assertEquals("--02-29", formatPickerDate(MonthDay.of(2, 29)))
    }

    @Test
    fun `the client refuses impossible dates, though the rules' format lets them through`() {
        listOf("--02-30", "--02-31", "--04-31", "--06-31", "--09-31", "--11-31").forEach { text ->
            assertTrue(text, rulesFormat.matches(text))
            assertNull(text, parsePickerDate(text))
        }
    }

    @Test
    fun `anything but the rules' format reads as no date`() {
        listOf(
            null, "", "04-07", "--4-07", "--04-7", "--00-10", "--13-01", "--04-00", "--04-32",
            "2026-04-07", "--04-07 ", " --04-07", "--04/07", "--0a-07", "--04-07-01",
        ).forEach { assertNull("$it", parsePickerDate(it)) }
    }

    @Test
    fun `a date is stored as --MM-DD, zero-padded`() {
        assertEquals("--04-07", formatPickerDate(MonthDay.of(4, 7)))
        assertEquals("--12-04", formatPickerDate(MonthDay.of(12, 4)))
        assertEquals("--01-09", formatPickerDate(MonthDay.of(1, 9)))
        assertEquals("--10-31", formatPickerDate(MonthDay.of(10, 31)))
    }

    @Test
    fun `every day a page offers is stored in the rules' format and reads back as itself`() {
        for (month in 1..12) {
            for (day in 1..daysInMonth(month)) {
                val date = MonthDay.of(month, day)
                val stored = formatPickerDate(date)
                assertTrue(stored, rulesFormat.matches(stored))
                assertEquals(date, parsePickerDate(stored))
            }
        }
    }
}
