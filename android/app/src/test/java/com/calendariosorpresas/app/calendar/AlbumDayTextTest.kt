package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.emptyDayNote
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * What the album says of a day the midnight job left empty: whose X it was
 * (answer 57), or, in a grace month, that it cost none, in the words the user
 * approved («Déjalo así»). Since UX's batch (S4) it says them as the day does:
 * «Este día quedó vacío.» on the empty sheet, the X's line under it.
 */
class AlbumDayTextTest {

    private val leftEmpty = CalendarDay(
        id = "7",
        number = 7,
        date = LocalDate.of(2026, 12, 7),
        unlockAt = Instant.parse("2026-12-07T05:00:00Z"),
        emptyAt = Instant.parse("2026-12-08T05:00:00Z"),
    )

    private fun noteFor(day: CalendarDay, isBuilder: Boolean): String? = emptyDayNote(albumEmptyDay(day)?.mark, isBuilder)

    @Test
    fun aGraceDaySaysItCostNoXAndNamesNoOne() {
        val grace = leftEmpty.copy(grace = true)
        assertEquals("Este día quedó vacío.", ALBUM_EMPTY_HEADLINE)
        assertEquals("Era el mes de gracia: no costó X.", noteFor(grace, isBuilder = true))
        assertEquals("Era el mes de gracia: no costó X.", noteFor(grace, isBuilder = false))
    }

    @Test
    fun anEmptyDayOutsideAGraceMonthStillSaysWhoseXItWas() {
        assertEquals("Te costó una X.", noteFor(leftEmpty, isBuilder = true))
        assertEquals("A tu pareja le costó una X.", noteFor(leftEmpty, isBuilder = false))
    }
}
