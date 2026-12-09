package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.calendar.Calendar
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.couple.Debt
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.ui.almanac.MarkSurface
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PendingMark
import com.calendariosorpresas.app.ui.almanac.queueSchedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The X boxes of board Cuenta-Monto: one per X up to the third, each by the
 * day it was earned, the way the calendar dates its X (a grace month's empty
 * day costs none), each its own pencil mark (x-lapiz: `casilla/<who>/<date>`).
 */
class LedgerBoxesTest {
    private val bogota = ZoneId.of("America/Bogota")

    private fun calendar(id: String, builder: String, month: Int) = Calendar(
        id = id,
        title = "Calendario $id",
        occasion = "christmas",
        builderUid = builder,
        recipientUid = if (builder == "ana") "luis" else "ana",
        targetDate = LocalDate.of(2026, month, 15).atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
    )

    /** When the server left [day] empty: its next midnight. */
    private fun emptyAt(month: Int, day: Int): Instant = LocalDate.of(2026, month, day).plusDays(1).atStartOfDay(bogota).toInstant()

    /** A month's days: [empty] left empty (each cost an X), [grace] left empty in a grace month. */
    private fun days(month: Int, empty: List<Int>, grace: List<Int> = emptyList()): List<CalendarDay> =
        (1..28).map { n ->
            val date = LocalDate.of(2026, month, n)
            CalendarDay(
                id = "%02d".format(n),
                number = n,
                date = date,
                unlockAt = date.atStartOfDay(bogota).toInstant(),
                emptyAt = if (n in empty || n in grace) emptyAt(month, n) else null,
                grace = n in grace,
            )
        }

    private fun date(month: Int, day: Int) = LocalDate.of(2026, month, day)

    private fun ledger(xCounts: Map<String, Long>, debts: Map<String, Debt> = emptyMap()) = Ledger(
        coupleId = "c1",
        memberUids = listOf("ana", "luis"),
        payAccounts = emptyMap(),
        debtAmount = 50_000,
        xCounts = xCounts,
        debts = debts,
    )

    private fun boxMark(owner: String, date: LocalDate) =
        PendingMark("casilla/$owner/$date", date, MarkSurface.CARD, PencilDraw.X, owner)

    @Test
    fun `each person's boxes hold their X up to the third, and the debt's opening while they owe`() {
        val since = emptyAt(12, 7)
        val ledger = ledger(mapOf("ana" to 1, "luis" to 5), mapOf("luis" to Debt(50_000, since)))
        assertEquals(BoxOwner("ana", marks = 1, since = null), boxOwner(ledger, "ana"))
        assertEquals(BoxOwner("luis", marks = 3, since = since), boxOwner(ledger, "luis"))
        assertEquals(BoxOwner("nadie", marks = 0, since = null), boxOwner(ledger, "nadie"))
    }

    @Test
    fun `the boxes' X are the latest days that cost one, oldest first, and a grace day costs none`() = runBlocking {
        val dec = calendar("dec", builder = "ana", month = 12)
        val found = findXDates(BoxOwner("ana", marks = 2, since = null), listOf(dec)) {
            days(12, empty = listOf(2, 5), grace = listOf(8))
        }
        assertEquals(XDates(listOf(date(12, 2), date(12, 5)), complete = true), found)
    }

    @Test
    fun `while owing, the boxes hold the three X that opened the debt`() = runBlocking {
        val dec = calendar("dec", builder = "luis", month = 12)
        val found = findXDates(BoxOwner("luis", marks = 3, since = emptyAt(12, 7)), listOf(dec)) {
            days(12, empty = listOf(5, 6, 7, 8))
        }
        assertEquals(listOf(date(12, 5), date(12, 6), date(12, 7)), found.dates)
    }

    @Test
    fun `only the calendars the person builds hold their X, newest month first, read until enough are found`() = runBlocking {
        val nov = calendar("nov", builder = "ana", month = 11)
        val dec = calendar("dec", builder = "ana", month = 12)
        val partners = calendar("partner-dec", builder = "luis", month = 12)
        val read = mutableListOf<String>()
        val loader: suspend (Calendar) -> List<CalendarDay> = { calendar ->
            read += calendar.id
            when (calendar.id) {
                "nov" -> days(11, empty = listOf(20, 21))
                "dec" -> days(12, empty = listOf(3))
                else -> days(12, empty = listOf(1, 2, 4))
            }
        }
        assertEquals(listOf(date(12, 3)), findXDates(BoxOwner("ana", 1, null), listOf(nov, partners, dec), loader).dates)
        assertEquals(listOf("dec"), read)
        read.clear()
        assertEquals(
            listOf(date(11, 20), date(11, 21), date(12, 3)),
            findXDates(BoxOwner("ana", 3, null), listOf(nov, partners, dec), loader).dates,
        )
        assertEquals(listOf("dec", "nov"), read)
    }

    @Test
    fun `no X, no read`() = runBlocking {
        var reads = 0
        val found = findXDates(BoxOwner("ana", 0, null), listOf(calendar("dec", "ana", 12))) {
            reads++
            days(12, empty = listOf(1))
        }
        assertEquals(XDates(emptyList(), complete = true), found)
        assertEquals(0, reads)
    }

    @Test
    fun `a month that cannot be read ends the search, and the X without a day show whole`() = runBlocking {
        val nov = calendar("nov", builder = "ana", month = 11)
        val dec = calendar("dec", builder = "ana", month = 12)
        val owner = BoxOwner("ana", marks = 2, since = null)
        val found = findXDates(owner, listOf(nov, dec)) { if (it.id == "dec") days(12, empty = listOf(9)) else null }
        assertEquals(XDates(listOf(date(12, 9)), complete = false), found)
        // The day found is the newest X, so it fills the right box; the older one shows still.
        assertEquals(
            listOf(XBox.Still, XBox.Marked(boxMark("ana", date(12, 9))), XBox.Empty),
            xBoxes(owner, found),
        )
    }

    @Test
    fun `the boxes wait blank while the days load, so an X never shows whole before it draws`() {
        assertEquals(listOf(XBox.Waiting, XBox.Waiting, XBox.Empty), xBoxes(BoxOwner("luis", 2, null), dates = null))
        assertEquals(listOf(XBox.Empty, XBox.Empty, XBox.Empty), xBoxes(BoxOwner("luis", 0, null), dates = null))
    }

    @Test
    fun `each box's X is its own mark, by person and day, theirs for the count`() {
        val boxes = xBoxes(BoxOwner("luis", 1, null), XDates(listOf(date(12, 7)), complete = true))
        val mark = (boxes.first() as XBox.Marked).mark
        assertEquals("casilla/luis/2026-12-07", mark.id)
        assertEquals(date(12, 7), mark.date)
        assertEquals(MarkSurface.CARD, mark.surface)
        assertEquals(PencilDraw.X, mark.draw)
        assertEquals("luis", mark.owner)
        assertTrue(mark.stored)
    }

    @Test
    fun `both people's X draw in one queue by date, 120 ms apart`() {
        val mine = xBoxes(BoxOwner("ana", 2, null), XDates(listOf(date(12, 3), date(12, 9)), complete = true))
        val theirs = xBoxes(BoxOwner("luis", 1, null), XDates(listOf(date(12, 5)), complete = true))
        val schedule = queueSchedule(boxMarks(mine + theirs), first = 300)
        assertEquals(
            listOf(
                "casilla/ana/2026-12-03" to 300L,
                "casilla/luis/2026-12-05" to 420L,
                "casilla/ana/2026-12-09" to 540L,
            ),
            schedule.map { (mark, start) -> mark.id to start },
        )
    }

    @Test
    fun `a screen reader hears both counts and the rule`() {
        assertEquals("Tienes 0 X y tu pareja 1. Cada tres X se debe el monto a la pareja.", xBoxesDescription(0, 1))
    }

    @Test
    fun `a box X no longer in a fully read owner's boxes is forgotten`() {
        // x-lapiz: "Prune ids whose X no longer exist (erased after «Ya me pagó»)".
        val shown = setOf("casilla/ana/2026-12-09")
        assertEquals(false, keepsBoxMark("casilla/ana/2026-12-03", complete = setOf("ana"), shown = shown))
        assertEquals(true, keepsBoxMark("casilla/ana/2026-12-09", complete = setOf("ana"), shown = shown))
    }

    @Test
    fun `a box X of an owner still loading or partly read stays`() {
        assertEquals(true, keepsBoxMark("casilla/luis/2026-12-05", complete = setOf("ana"), shown = emptySet()))
    }

    @Test
    fun `the grid's and the debt card's seen marks are never the boxes' to forget`() {
        assertEquals(true, keepsBoxMark("cuadricula/cal/2026-12-03", complete = setOf("ana"), shown = emptySet()))
        assertEquals(true, keepsBoxMark("deuda/2026-12-03", complete = setOf("ana"), shown = emptySet()))
    }
}
