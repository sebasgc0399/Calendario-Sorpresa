package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * The album (requirement 11, "Queda como álbum de recuerdos"): a calendar joins
 * it once its month has ended in its own zone, for both of its members, and
 * each day keeps whether the midnight job left it empty.
 */
class AlbumTest {
    private val bogota = ZoneId.of("America/Bogota")

    private fun calendar(id: String, year: Int, month: Int, day: Int = 1): Calendar = Calendar(
        id = id,
        title = id,
        occasion = "test",
        builderUid = "builder",
        recipientUid = "recipient",
        targetDate = LocalDate.of(year, month, day).atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
    )

    private val christmas = SpecialDay(CHRISTMAS_DATE.atYear(2026), Occasion.CHRISTMAS)

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0): Instant =
        LocalDate.of(year, month, day).atTime(hour, 0).atZone(bogota).toInstant()

    @Test
    fun aMonthIsOverOnlyAfterItsLastDayInTheCalendarsZone() {
        val december = calendar("dec", 2026, 12, 24)
        assertFalse(december.isMonthOver(at(2026, 12, 8)))
        assertFalse(december.isMonthOver(at(2026, 12, 31, hour = 23)))
        assertTrue(december.isMonthOver(at(2027, 1, 1)))
    }

    @Test
    fun theAlbumHoldsTheEndedMonthsOfBothRolesNewestFirst() {
        val calendars = UserCalendars(
            building = listOf(calendar("built-nov", 2026, 11, 3), calendar("built-dec", 2026, 12, 4)),
            opening = listOf(calendar("opened-nov", 2026, 11, 3), calendar("opened-feb", 2027, 2, 14)),
        )
        val entries = albumEntries(calendars, at(2027, 1, 10))
        assertEquals(
            listOf(
                "built-dec" to Role.BUILDER,
                "opened-nov" to Role.RECIPIENT,
                "built-nov" to Role.BUILDER,
            ),
            entries.map { it.calendar.id to it.role },
        )
    }

    @Test
    fun theAlbumIsEmptyWhileNoMonthHasEnded() {
        val calendars = UserCalendars(building = listOf(calendar("dec", 2026, 12)), opening = emptyList())
        assertEquals(emptyList<AlbumEntry>(), albumEntries(calendars, at(2026, 12, 31, hour = 23)))
    }

    @Test
    fun theAlbumsMonthsGroupItsEntriesInTheirOrder() {
        val calendars = UserCalendars(
            building = listOf(calendar("built-nov", 2026, 11, 3), calendar("built-dec", 2026, 12, 4)),
            opening = listOf(calendar("opened-nov", 2026, 11, 3)),
        )
        val months = albumMonths(albumEntries(calendars, at(2027, 1, 10)))
        assertEquals(
            listOf(
                YearMonth.of(2026, 12) to listOf("built-dec"),
                YearMonth.of(2026, 11) to listOf("opened-nov", "built-nov"),
            ),
            months.map { (month, entries) -> month to entries.map { it.calendar.id } },
        )
    }

    @Test
    fun aDayIsSpokenByItsDateAndAnEmptyOneSaysSo() {
        val day = CalendarDay(id = "07", number = 7, date = LocalDate.of(2026, 12, 7), unlockAt = at(2026, 12, 7))
        assertEquals("7 de diciembre", albumDayDescription(day, special = null, locked = false))
        assertEquals(
            "7 de diciembre: quedó vacío",
            albumDayDescription(day.copy(emptyAt = at(2026, 12, 8)), special = null, locked = false),
        )
        assertEquals("7 de diciembre, Navidad, cerrado", albumDayDescription(day, special = christmas, locked = true))
    }

    @Test
    fun aDayWithATypeSaysItWasOpenAndWhatItHeldInTheBoardsWords() {
        val day = CalendarDay(id = "01", number = 1, date = LocalDate.of(2026, 12, 1), unlockAt = at(2026, 12, 1))
        assertEquals(
            listOf(
                "1 de diciembre, abierto: un mensaje",
                "1 de diciembre, abierto: una foto",
                "1 de diciembre, abierto: un vídeo",
                "1 de diciembre, abierto: un vale",
                "1 de diciembre, abierto: un audio",
                "1 de diciembre, abierto: un reto",
            ),
            SurpriseType.entries.map { albumDayDescription(day, special = null, locked = false, type = it) },
        )
        val christmasEve = day.copy(id = "24", number = 24, date = LocalDate.of(2026, 12, 24))
        assertEquals(
            "24 de diciembre, Nochebuena, abierto: un audio",
            albumDayDescription(christmasEve, special = christmas.copy(name = "Nochebuena"), locked = false, type = SurpriseType.AUDIO),
        )
    }

    @Test
    fun aDayWithoutATypeAnEmptyOneAndAClosedOneAreSpokenAsBefore() {
        val day = CalendarDay(id = "07", number = 7, date = LocalDate.of(2026, 12, 7), unlockAt = at(2026, 12, 7))
        val empty = day.copy(emptyAt = at(2026, 12, 8))
        assertEquals("7 de diciembre", albumDayDescription(day, special = null, locked = false, type = null))
        // An empty day held nothing, whatever type was drawn for it, in a grace month too.
        assertEquals(
            "7 de diciembre: quedó vacío",
            albumDayDescription(empty, special = null, locked = false, type = SurpriseType.MESSAGE),
        )
        assertEquals(
            "7 de diciembre: quedó vacío",
            albumDayDescription(empty.copy(grace = true), special = null, locked = false, type = null),
        )
        assertEquals(
            "7 de diciembre, Navidad, cerrado",
            albumDayDescription(day, special = christmas, locked = true, type = SurpriseType.PHOTO),
        )
    }

    @Test
    fun aDayLeftEmptyKeepsItsMarkAndTheOthersHaveNone() {
        val december = calendar("dec", 2026, 12)
        val judged = at(2026, 12, 6, hour = 0).plusSeconds(60)
        val stored = mapOf(
            5 to StoredDay(id = "05", unlockAt = at(2026, 12, 5), emptyAt = judged),
            6 to StoredDay(id = "06", unlockAt = at(2026, 12, 6), emptyAt = null),
        )
        val days = monthDays(december, stored)
        assertEquals(judged, days.single { it.number == 5 }.emptyAt)
        assertNull(days.single { it.number == 6 }.emptyAt)
        assertNull(days.single { it.number == 7 }.emptyAt)
    }
}
