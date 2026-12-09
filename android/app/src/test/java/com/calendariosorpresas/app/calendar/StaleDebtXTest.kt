package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.ui.almanac.MarkIds
import com.calendariosorpresas.app.ui.almanac.MarkQueue
import com.calendariosorpresas.app.ui.almanac.MemoryPreferences
import com.calendariosorpresas.app.ui.almanac.PencilSeen
import com.calendariosorpresas.app.ui.almanac.countBefore
import com.calendariosorpresas.app.ui.almanac.xWaiting
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The debt card's X across two debts (T4b2's verifier, blocker 2): the seen
 * ids an earlier debt left on the phone, paid while the debtor never opened the
 * calendar, never make a new debt's X look seen. So no X shows whole and then
 * draws again (x-lapiz), and «Tú» never steps 3, 0, 3. The current debt's X
 * seen before still show whole from the first frame (T4b1's B2).
 */
class StaleDebtXTest {
    private val october = Instant.parse("2026-10-08T05:00:00Z")
    private val december = Instant.parse("2026-12-08T05:00:00Z")
    private val octoberX = listOf(3, 5, 7).map { LocalDate.of(2026, 10, it) }
    private val decemberX = listOf(3, 5, 7).map { LocalDate.of(2026, 12, it) }

    /** One frame of the debtor's page: which of the card's three places show their X whole, and «Tú». */
    private data class Frame(val whole: List<Boolean>, val mine: Long)

    /** What an earlier screen left: the card of the debt opened at [since], its [dates] seen drawn. */
    private fun PencilSeen.sawDebtCard(since: Instant, dates: List<LocalDate>) {
        val card = dates.map(MarkIds::debt).toSet()
        // The page's t = 0 with the card known, then each X written seen as it drew.
        keepDebtCard("ana", card, since)
        card.forEach { markSeen("ana", it) }
    }

    /** How many of the card's X the page shows whole while its dates load (CalendarScreen's debtSeen). */
    private fun MarkQueue.debtSeenAt(since: Instant): Int = seenDebtX(since)

    /**
     * The debtor's page for the debt opened at [since], whose card holds
     * [dates], from its first frame: while the dates load, once they are in,
     * and once the new X have landed. As CalendarScreen wires it.
     */
    private fun frames(seen: PencilSeen, since: Instant, dates: List<LocalDate>): List<Frame> = runBlocking {
        val xCount = 3L
        val queue = MarkQueue("ana", seen, animate = true)
        val debtSeen = queue.debtSeenAt(since)
        val loading = Frame(
            whole = (0 until 3).map { debtPlaceSeen(it, debtSeen) },
            mine = countBefore(xCount, xWaiting(emptyList(), "ana", debtXUnplaced(3, debtSeen))),
        )
        val planned = debtCardSlots(dates, 3, "ana").map { slot -> slot!! to queue.ink(slot) }
        fun now() = Frame(
            whole = planned.map { (_, ink) -> ink.landed },
            mine = countBefore(xCount, xWaiting(planned, "ana")),
        )
        val loaded = now()
        planned.forEach { (_, ink) -> ink.finish() }
        listOf(loading, loaded, now())
    }

    @Test
    fun `an earlier, paid debt's seen X never make the new debt's X look seen`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(october, octoberX)
        // «Ya me pagó», then the third X of a new debt, and only then the calendar on this phone.
        assertEquals(
            listOf(
                Frame(whole = listOf(false, false, false), mine = 0),
                Frame(whole = listOf(false, false, false), mine = 0),
                Frame(whole = listOf(true, true, true), mine = 3),
            ),
            frames(seen, december, decemberX),
        )
    }

    @Test
    fun `the current debt's X seen before show whole from the first frame, and «Tú» never steps back`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val whole = Frame(whole = listOf(true, true, true), mine = 3)
        assertEquals(listOf(whole, whole, whole), frames(seen, december, decemberX))
    }
}
