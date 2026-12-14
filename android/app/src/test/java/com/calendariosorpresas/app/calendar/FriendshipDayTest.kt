package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay

/**
 * Colombia's Día del Amor y la Amistad (special-day-names S8): the third
 * Saturday of September, a special day for every couple like Christmas and
 * Valentine's Day, whose month gets a calendar (U2.6's month rule).
 */
class FriendshipDayTest {
    private val nov3 = MonthDay.of(11, 3)
    private val apr7 = MonthDay.of(4, 7)
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `Amor y Amistad is the third Saturday of September, computed for each year`() {
        assertEquals(LocalDate.of(2026, 9, 19), FRIENDSHIP_DATE.inYear(2026))
        assertEquals(LocalDate.of(2027, 9, 18), FRIENDSHIP_DATE.inYear(2027))
        assertEquals(LocalDate.of(2028, 9, 16), FRIENDSHIP_DATE.inYear(2028))
    }

    @Test
    fun `its occasion is friendship, titled and counted down as UX wrote it`() {
        assertEquals(Occasion.FRIENDSHIP, Occasion.fromId("friendship"))
        assertEquals("Amor y Amistad", Occasion.FRIENDSHIP.title)
        // No article, like Navidad (answers 109-111).
        assertEquals("Faltan 17 días para Amor y Amistad", countdownText(17, Occasion.FRIENDSHIP.countdownName))
        assertEquals("¡Hoy es Amor y Amistad!", countdownText(0, Occasion.FRIENDSHIP.countdownName))
    }

    @Test
    fun `it is a special day of every couple, on that year's date only`() {
        assertEquals(
            SpecialDay(LocalDate.of(2027, 9, 18), Occasion.FRIENDSHIP, "Amor y Amistad"),
            specialDayOn(LocalDate.of(2027, 9, 18), CoupleDates.NONE),
        )
        assertEquals(Occasion.FRIENDSHIP, specialDayOn(LocalDate.of(2026, 9, 19), CoupleDates.NONE)?.occasion)
        assertEquals(Occasion.FRIENDSHIP, specialDayOn(LocalDate.of(2028, 9, 16), CoupleDates.NONE)?.occasion)
        // The date moves: the 19th was Amor y Amistad in 2026, not in 2027.
        assertNull(specialDayOn(LocalDate.of(2027, 9, 19), CoupleDates.NONE))
    }

    @Test
    fun `a day that is several special days is named Birthday, then Amor y Amistad, then Anniversary`() {
        val sep18 = MonthDay.of(9, 18)
        val day = LocalDate.of(2027, 9, 18)
        assertEquals(Occasion.BIRTHDAY, specialDayOn(day, CoupleDates(mapOf("a" to sep18)))?.occasion)
        assertEquals(Occasion.FRIENDSHIP, specialDayOn(day, CoupleDates(anniversaries = listOf(sep18)))?.occasion)
        // The anniversary is still special when it falls on another day of September.
        assertEquals(
            Occasion.ANNIVERSARY,
            specialDayOn(LocalDate.of(2028, 9, 18), CoupleDates(anniversaries = listOf(sep18)))?.occasion,
        )
    }

    @Test
    fun `September gets an Amor y Amistad calendar that counts down to its Saturday`() {
        assertEquals(
            PlannedCalendar(Occasion.FRIENDSHIP, LocalDate.of(2027, 9, 18)),
            plannedCalendars(nov3, apr7, emptyList(), today).single { it.date.monthValue == 9 },
        )
        // Its month has not ended on the 25th: still this month's calendar, on the 19th.
        assertEquals(
            PlannedCalendar(Occasion.FRIENDSHIP, LocalDate.of(2026, 9, 19)),
            plannedCalendars(nov3, apr7, emptyList(), LocalDate.of(2026, 9, 25)).first(),
        )
    }

    @Test
    fun `the partner's birthday in September is that month's occasion, with Amor y Amistad inside`() {
        val sep2 = MonthDay.of(9, 2)
        assertEquals(
            PlannedCalendar(Occasion.BIRTHDAY, LocalDate.of(2027, 9, 2)),
            plannedCalendars(ownBirthday = nov3, partnerBirthday = sep2, anniversaries = emptyList(), today = today)
                .single { it.date.monthValue == 9 },
        )
        // The one born in September builds no September (answer 21), Amor y Amistad or not.
        assertTrue(
            plannedCalendars(ownBirthday = sep2, partnerBirthday = nov3, anniversaries = emptyList(), today = today)
                .none { it.date.monthValue == 9 },
        )
        assertEquals(Occasion.FRIENDSHIP, specialDayOn(LocalDate.of(2027, 9, 18), CoupleDates(mapOf("a" to sep2)))?.occasion)
    }

    @Test
    fun `Amor y Amistad comes before an anniversary in September, even an earlier one`() {
        val sep5 = MonthDay.of(9, 5)
        assertEquals(
            listOf(PlannedCalendar(Occasion.FRIENDSHIP, LocalDate.of(2027, 9, 18))),
            plannedCalendars(nov3, apr7, listOf(sep5), today).filter { it.date.monthValue == 9 },
        )
        assertEquals(
            Occasion.ANNIVERSARY,
            specialDayOn(LocalDate.of(2027, 9, 5), CoupleDates(anniversaries = listOf(sep5)))?.occasion,
        )
    }
}
