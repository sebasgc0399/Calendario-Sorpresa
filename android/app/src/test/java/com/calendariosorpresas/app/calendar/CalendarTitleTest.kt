package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import java.time.ZoneId

/**
 * A calendar for one of the couple's own dates is titled «{name} {year}», the
 * name as typed; with no name, «Aniversario {year}» (answer 108). Its title
 * follows a rename until its month ends, then stays, as the album's record:
 * each builder rewrites only their own calendars ([calendarRetitles]).
 */
class CalendarTitleTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val jul9 = MonthDay.of(7, 9)
    private val dec4 = MonthDay.of(12, 4)
    private val dates = CoupleDates(
        anniversaries = listOf(jul9, dec4),
        anniversaryNames = mapOf(jul9 to "El día que nos conocimos"),
    )

    @Test
    fun `a new calendar for a named date is titled with its name as typed and its year`() {
        assertEquals("El día que nos conocimos 2027", calendarTitle(PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 7, 9)), dates))
    }

    @Test
    fun `a new calendar for an unnamed date keeps Aniversario and its year, and the others their occasion`() {
        assertEquals("Aniversario 2026", calendarTitle(PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2026, 12, 4)), dates))
        assertEquals("Aniversario 2027", calendarTitle(PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 7, 9)), CoupleDates.NONE))
        assertEquals("Navidad 2026", calendarTitle(PlannedCalendar(Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24)), dates))
        assertEquals("San Valentín 2027", calendarTitle(PlannedCalendar(Occasion.VALENTINES, LocalDate.of(2027, 2, 14)), dates))
        assertEquals("Cumpleaños 2027", calendarTitle(PlannedCalendar(Occasion.BIRTHDAY, LocalDate.of(2027, 4, 7)), dates))
    }

    @Test
    fun `a 29 February date names its calendar on the 28th of a year without one`() {
        val feb29 = MonthDay.of(2, 29)
        val wedding = CoupleDates(anniversaries = listOf(feb29), anniversaryNames = mapOf(feb29 to "Nuestra boda"))
        assertEquals("Nuestra boda 2027", calendarTitle(PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 2, 28)), wedding))
    }

    private fun calendar(
        target: LocalDate,
        title: String,
        occasion: Occasion = Occasion.ANNIVERSARY,
        builder: String = "luis",
    ) = Calendar(
        id = "${target.year}-${target.monthValue}-$builder",
        title = title,
        occasion = occasion.id,
        builderUid = builder,
        recipientUid = if (builder == "luis") "ana" else "luis",
        targetDate = target.atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
    )

    private fun inBogota(year: Int, month: Int, day: Int, hour: Int = 12): Instant =
        LocalDateTime.of(year, month, day, hour, 0).atZone(bogota).toInstant()

    private val july = calendar(LocalDate.of(2027, 7, 9), "Aniversario 2027")

    @Test
    fun `the builder's calendar for a renamed date takes the new name until its month ends`() {
        val expected = listOf(CalendarRetitle(july.id, "El día que nos conocimos 2027"))
        assertEquals(expected, calendarRetitles("luis", listOf(july), dates, inBogota(2027, 6, 20)))
        assertEquals(expected, calendarRetitles("luis", listOf(july), dates, inBogota(2027, 7, 20)))
        // The month ends in the calendar's zone: 22:00 on the 31st in Bogotá is already August in UTC.
        assertEquals(expected, calendarRetitles("luis", listOf(july), dates, inBogota(2027, 7, 31, hour = 22)))
        // A name taken back reads «Aniversario» again.
        val named = calendar(LocalDate.of(2026, 12, 4), "Nuestra boda 2026")
        assertEquals(listOf(CalendarRetitle(named.id, "Aniversario 2026")), calendarRetitles("luis", listOf(named), dates, inBogota(2026, 12, 1)))
    }

    @Test
    fun `a past month, another builder's calendar, another occasion, a date no longer the couple's and a matching title are left alone`() {
        val now = inBogota(2027, 7, 1)
        // The month has ended: the title stays as the album's record.
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(july), dates, inBogota(2027, 8, 1, hour = 0)))
        // The partner's calendar is theirs to rewrite.
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(calendar(LocalDate.of(2027, 7, 9), "Aniversario 2027", builder = "ana")), dates, now))
        // A month whose occasion is not one of the couple's dates keeps its title.
        val valentines = CoupleDates(anniversaries = listOf(MonthDay.of(2, 14)), anniversaryNames = mapOf(MonthDay.of(2, 14) to "La primera cita"))
        assertEquals(
            emptyList<CalendarRetitle>(),
            calendarRetitles("luis", listOf(calendar(LocalDate.of(2027, 2, 14), "San Valentín 2027", Occasion.VALENTINES)), valentines, inBogota(2027, 2, 1)),
        )
        // The date moved: the calendar keeps its target day, and its title.
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(calendar(LocalDate.of(2027, 7, 15), "Aniversario 2027")), dates, now))
        // Already titled so: nothing to write.
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(july.copy(title = "El día que nos conocimos 2027")), dates, now))
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(calendar(LocalDate.of(2026, 12, 4), "Aniversario 2026")), dates, inBogota(2026, 12, 1)))
    }

    @Test
    fun `Amor y Amistad and a personal day keep their title even on a named date of the couple`() {
        val sep19 = MonthDay.of(9, 19)
        val mar8 = MonthDay.of(3, 8)
        val named = CoupleDates(anniversaries = listOf(sep19, mar8), anniversaryNames = mapOf(sep19 to "Nuestra boda", mar8 to "La primera cita"))
        val friendship = calendar(LocalDate.of(2026, 9, 19), "Amor y Amistad 2026", Occasion.FRIENDSHIP)
        val womensDay = calendar(LocalDate.of(2027, 3, 8), "Día de la Mujer 2027", Occasion.WOMENS_DAY)
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(friendship), named, inBogota(2026, 9, 1)))
        assertEquals(emptyList<CalendarRetitle>(), calendarRetitles("luis", listOf(womensDay), named, inBogota(2027, 3, 1)))
    }

    @Test
    fun `a title once sent is not sent again until another title for that calendar comes between`() {
        val lastSent = mutableMapOf<String, String>()
        val toName = CalendarRetitle("2027-7-luis", "Nuestra boda 2027")
        assertEquals(listOf(toName), unsentRetitles(listOf(toName), lastSent))
        // Turned down, the calendar reads its old title again and asks for the same: nothing goes out.
        assertEquals(emptyList<CalendarRetitle>(), unsentRetitles(listOf(toName), lastSent))
        // The name taken back, then given again: both go out.
        val back = CalendarRetitle("2027-7-luis", "Aniversario 2027")
        assertEquals(listOf(back), unsentRetitles(listOf(back), lastSent))
        assertEquals(listOf(toName), unsentRetitles(listOf(toName), lastSent))
        // Another calendar with the same title is its own.
        val other = CalendarRetitle("2027-12-luis", "Nuestra boda 2027")
        assertEquals(listOf(other), unsentRetitles(listOf(toName, other), lastSent))
    }
}
