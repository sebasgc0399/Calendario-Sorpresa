package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The day fills the calendar page shows, kept per source (L55, F1): a calendar
 * read as its builder or as its recipient. Switching calendars or roles shows
 * the source's last reading at once while it is read again; the neutral look
 * is only for a source's first reading.
 */
class ShownFillsTest {
    private val building = FillSource("cal-a", isBuilder = true)
    private val opening = FillSource("cal-b", isBuilder = false)

    private fun reading(type: SurpriseType, complete: Boolean = true) =
        DayFillReading(mapOf("08" to DayFill(type, filled = true)), complete)

    @Test
    fun `before a source's first reading nothing shows, so the grid keeps the neutral look`() {
        assertNull(ShownFills().of(building))
        assertNull(ShownFills().of(null))
    }

    @Test
    fun `a reading shows for its source`() {
        val message = reading(SurpriseType.MESSAGE)
        assertEquals(message, ShownFills().with(building, message).of(building))
    }

    @Test
    fun `switching back to a source shows its last reading at once, while the new one loads`() {
        val message = reading(SurpriseType.MESSAGE)
        // «El que armo», then «El que abro», whose reading comes in; then back to «El que armo».
        val shown = ShownFills().with(building, message).with(opening, reading(SurpriseType.PHOTO))
        assertEquals(message, shown.of(building))
    }

    @Test
    fun `another source's reading never stands in for one not read yet`() {
        val shown = ShownFills().with(building, reading(SurpriseType.MESSAGE))
        assertNull(shown.of(opening))
        // The same calendar in the other role is another source: the recipient reads only the days they opened.
        assertNull(shown.of(FillSource("cal-a", isBuilder = false)))
        assertNull(shown.of(null))
    }

    @Test
    fun `a new reading of a source replaces its last one, and the others stay`() {
        val partial = reading(SurpriseType.MESSAGE, complete = false)
        val complete = reading(SurpriseType.MESSAGE)
        val photo = reading(SurpriseType.PHOTO)
        val shown = ShownFills().with(building, partial).with(opening, photo).with(building, complete)
        assertEquals(complete, shown.of(building))
        assertEquals(photo, shown.of(opening))
    }
}
