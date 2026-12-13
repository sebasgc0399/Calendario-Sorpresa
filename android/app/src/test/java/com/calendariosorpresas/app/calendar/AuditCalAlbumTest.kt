package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.DayOpen
import com.calendariosorpresas.app.surprises.EmptyMark
import com.calendariosorpresas.app.surprises.StateTile
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The album's day (UX batch S4): the day's own empty sheet and state lines
 * ([com.calendariosorpresas.app.surprises.EmptyDay],
 * [com.calendariosorpresas.app.surprises.StateLine]) instead of bare text.
 */
class AuditCalAlbumTest {

    private val seventh = CalendarDay(
        id = "7",
        number = 7,
        date = LocalDate.of(2026, 12, 7),
        unlockAt = Instant.parse("2026-12-07T05:00:00Z"),
    )
    private val leftEmpty = seventh.copy(emptyAt = Instant.parse("2026-12-08T05:00:00Z"))

    private fun loaded(result: SurpriseResult, open: DayOpen? = null) = AlbumDayState.Loaded(result, open)

    @Test
    fun `a day left empty shows the day's empty sheet, with whose X it was`() {
        assertEquals(AlbumDayShows.Empty(EmptyMark(grace = false)), albumEmptyDay(leftEmpty))
        assertEquals(AlbumDayShows.Empty(EmptyMark(grace = true)), albumEmptyDay(leftEmpty.copy(grace = true)))
        assertNull(albumEmptyDay(seventh))
        // Its words, the day's own, are pinned in AlbumDayTextTest.
    }

    @Test
    fun `a day with nothing stored shows the empty sheet with no X named`() {
        assertEquals(AlbumDayShows.Empty(mark = null), albumDayShows(loaded(SurpriseResult.Empty), isBuilder = true, owesDebt = false))
        // The rules deny the recipient a day with nothing stored: the same sheet.
        assertEquals(AlbumDayShows.Empty(mark = null), albumDayShows(loaded(SurpriseResult.Locked), isBuilder = false, owesDebt = false))
    }

    @Test
    fun `a drawn day never filled is a state line with the drawn tile`() {
        val drawn = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, title = "", body = ""))
        assertEquals(
            AlbumDayShows.Line(StateTile.PREPARING, "Se sorteó, pero quedó sin llenar."),
            albumDayShows(loaded(drawn), isBuilder = true, owesDebt = false),
        )
    }

    @Test
    fun `a debtor's day never opened is a locked state line`() {
        assertEquals(
            AlbumDayShows.Line(StateTile.LOCKED, "Bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó»."),
            albumDayShows(loaded(SurpriseResult.Locked), isBuilder = false, owesDebt = true),
        )
        // A day they opened before the debt is not the debt's: the rules left it empty.
        assertEquals(
            AlbumDayShows.Empty(mark = null),
            albumDayShows(loaded(SurpriseResult.Locked, DayOpen(seenAt = null)), isBuilder = false, owesDebt = true),
        )
    }

    @Test
    fun `a filled day shows its surprise as before`() {
        val message = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, "Hola", "Un mensaje"))
        assertEquals(AlbumDayShows.Filled, albumDayShows(loaded(message), isBuilder = false, owesDebt = true))
    }
}
