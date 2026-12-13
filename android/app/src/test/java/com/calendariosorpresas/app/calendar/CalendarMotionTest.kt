package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.couple.debtXDates
import com.calendariosorpresas.app.ui.almanac.MarkSurface
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PendingMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** What the calendar page hands its motion: the pencil marks, the debt card's X, when to start and today's unlock. */
class CalendarMotionTest {
    private val zone = ZoneId.of("America/Bogota")
    private val emptied = Instant.parse("2026-12-08T05:00:00Z")

    private fun calendar(id: String, month: YearMonth) = Calendar(
        id = id,
        title = "Navidad",
        occasion = "navidad",
        builderUid = "ana",
        recipientUid = "beto",
        targetDate = month.atDay(24).atStartOfDay(zone).toInstant(),
        timeZone = zone,
        palette = null,
    )

    private val december = calendar("cal-dic", YearMonth.of(2026, 12))

    private fun day(number: Int, emptyAt: Instant? = null, grace: Boolean = false): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        return CalendarDay(dayId(number), number, date, opensAt(date, zone), emptyAt, grace)
    }

    private fun loaded(vararg days: CalendarDay) = LoadedCalendar(december, days.toList())

    private val morning = Instant.parse("2026-12-09T15:00:00Z")

    @Test
    fun `each empty day's X on the grid is a mark of its builder`() {
        val marks = gridXMarks(loaded(day(7, emptyAt = emptied), day(8), day(9)))
        assertEquals(
            listOf(
                PendingMark(
                    id = "cuadricula/cal-dic/2026-12-07",
                    date = LocalDate.of(2026, 12, 7),
                    surface = MarkSurface.GRID,
                    draw = PencilDraw.X,
                    owner = "ana",
                ),
            ),
            marks,
        )
    }

    @Test
    fun `a grace month's empty day gets no X on the grid`() {
        val marks = gridXMarks(loaded(day(6, emptyAt = emptied, grace = true), day(7, emptyAt = emptied), day(8)))
        assertEquals(listOf("cuadricula/cal-dic/2026-12-07"), marks.map { it.id })
        assertEquals(emptyList<PendingMark>(), gridXMarks(loaded(day(7, emptyAt = emptied, grace = true))))
    }

    @Test
    fun `the days that cost an X are the empty ones outside a grace month, with when they were emptied`() {
        val fifth = Instant.parse("2026-12-06T05:00:00Z")
        val days = listOf(day(5, emptyAt = fifth), day(6), day(7, emptyAt = emptied, grace = true))
        assertEquals(listOf(LocalDate.of(2026, 12, 5) to fifth), xDays(days))
    }

    @Test
    fun `a grace month's empty day gives the debt card no date`() {
        val fifth = Instant.parse("2026-12-06T05:00:00Z")
        val days = listOf(day(5, emptyAt = fifth), day(7, emptyAt = emptied, grace = true))
        val dates = debtXDates(xDays(days), since = null, count = 2)
        assertEquals(listOf(LocalDate.of(2026, 12, 5)), dates)
        assertEquals(listOf(null, "deuda/2026-12-05"), debtCardSlots(dates, marks = 2, owner = "ana").map { it?.id })
    }

    @Test
    fun `the debt card's X take its dates from the right, oldest to newest`() {
        val dates = listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 7))
        val slots = debtCardSlots(dates, marks = 3, owner = "ana")
        assertEquals(3, slots.size)
        assertNull(slots[0])
        assertEquals(
            PendingMark("deuda/2026-12-05", LocalDate.of(2026, 12, 5), MarkSurface.CARD, PencilDraw.X, "ana"),
            slots[1],
        )
        assertEquals("deuda/2026-12-07", slots[2]?.id)
    }

    @Test
    fun `with more dates than X the card keeps the newest, and without X it has no marks`() {
        val dates = listOf(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 7))
        assertEquals(listOf("deuda/2026-12-05", "deuda/2026-12-07"), debtCardSlots(dates, 2, "ana").map { it?.id })
        assertEquals(emptyList<PendingMark?>(), debtCardSlots(dates, 0, "ana"))
    }

    @Test
    fun `while the debt card's dates load, the X seen before show whole, the oldest first, and the rest wait`() {
        // Two of the card's three X were seen before: the two on the left.
        assertEquals(listOf(true, true, false), (0 until 3).map { debtPlaceSeen(it, seen = 2) })
        assertEquals(1, debtXUnplaced(marks = 3, seen = 2))
        // None seen: all three wait; more seen ids than X (an older card's): none waits.
        assertEquals(listOf(false, false, false), (0 until 3).map { debtPlaceSeen(it, seen = 0) })
        assertEquals(3, debtXUnplaced(marks = 3, seen = 0))
        assertEquals(0, debtXUnplaced(marks = 2, seen = 3))
    }

    @Test
    fun `the debt's X are looked for in the months that started by its opening, newest first`() {
        val october = calendar("cal-oct", YearMonth.of(2026, 10))
        val november = calendar("cal-nov", YearMonth.of(2026, 11))
        val building = listOf(october, december, november)
        assertEquals(listOf(november, october), debtMonths(building, Instant.parse("2026-11-20T05:00:00Z")))
        assertEquals(listOf(december, november, october), debtMonths(building, null))
    }

    @Test
    fun `the motion starts once the page's data is in, or after the wait`() {
        assertFalse(motionReady(hasCalendar = false, ledgerAnswered = true, owesDebt = false, seenKnown = true, debtDatesKnown = true, waited = true))
        assertFalse(motionReady(hasCalendar = true, ledgerAnswered = false, owesDebt = false, seenKnown = false, debtDatesKnown = false, waited = false))
        assertTrue(motionReady(hasCalendar = true, ledgerAnswered = true, owesDebt = false, seenKnown = false, debtDatesKnown = false, waited = false))
        assertFalse(motionReady(hasCalendar = true, ledgerAnswered = true, owesDebt = true, seenKnown = false, debtDatesKnown = true, waited = false))
        assertFalse(motionReady(hasCalendar = true, ledgerAnswered = true, owesDebt = true, seenKnown = true, debtDatesKnown = false, waited = false))
        assertTrue(motionReady(hasCalendar = true, ledgerAnswered = true, owesDebt = true, seenKnown = true, debtDatesKnown = true, waited = false))
        assertTrue(motionReady(hasCalendar = true, ledgerAnswered = false, owesDebt = false, seenKnown = false, debtDatesKnown = false, waited = true))
    }

    @Test
    fun `the motion waits while P5 holds the pairing screen over the calendars, so today's ritual isn't spent unseen`() {
        assertFalse(
            motionReady(
                hasCalendar = true, ledgerAnswered = true, owesDebt = false, seenKnown = true, debtDatesKnown = true, waited = true,
                pairingHeld = true,
            ),
        )
        assertTrue(
            motionReady(
                hasCalendar = true, ledgerAnswered = true, owesDebt = false, seenKnown = true, debtDatesKnown = true, waited = true,
                pairingHeld = false,
            ),
        )
    }

    @Test
    fun `today unlocks when it shows its circle`() {
        val page = loaded(day(8), day(9), day(10))
        assertEquals(day(9), unlockingToday(page, isBuilder = false, now = morning) { false })
        assertEquals(day(9), unlockingToday(page, isBuilder = true, now = morning) { false })
    }

    @Test
    fun `today left empty, kept by the debt or in another month does not unlock`() {
        assertNull(unlockingToday(loaded(day(9, emptyAt = emptied)), isBuilder = false, now = morning) { false })
        assertNull(unlockingToday(loaded(day(9)), isBuilder = false, now = morning) { true })
        assertNull(unlockingToday(loaded(day(9)), isBuilder = false, now = Instant.parse("2027-01-02T15:00:00Z")) { false })
    }

    @Test
    fun `before it opens today is locked and outlined for the recipient, and for the builder faint until its fill is read`() {
        assertEquals(DayLook(DayTone.MUTED, outlined = true, lock = true), lookBeforeOpening(day(9), isBuilder = false, special = false))
        assertEquals(DayLook(DayTone.ACCENT, outlined = true, lock = true), lookBeforeOpening(day(9), isBuilder = false, special = true))
        assertEquals(DayLook(DayTone.FAINT), lookBeforeOpening(day(9), isBuilder = true, special = false))
        // With its fill read: to fill before its midnight, and empty after it when nothing came (L41).
        val nothing = emptyMap<String, DayFill>()
        assertEquals(
            DayLook(DayTone.MUTED, outlined = true, fill = FillState.TO_FILL),
            lookBeforeOpening(day(9), isBuilder = true, special = false, fills = nothing),
        )
        assertEquals(
            DayLook(DayTone.MUTED, overlay = DayOverlay.TODAY_CIRCLE, empty = true),
            dayLook(day(9), isBuilder = true, now = morning, today = LocalDate.of(2026, 12, 9), special = false, fills = nothing),
        )
    }
}
