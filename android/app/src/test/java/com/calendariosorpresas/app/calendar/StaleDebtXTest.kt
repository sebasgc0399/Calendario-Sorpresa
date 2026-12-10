package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.ui.almanac.DebtCardKeeper
import com.calendariosorpresas.app.ui.almanac.MarkIds
import com.calendariosorpresas.app.ui.almanac.MarkInk
import com.calendariosorpresas.app.ui.almanac.MarkQueue
import com.calendariosorpresas.app.ui.almanac.MemoryPreferences
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PencilSeen
import com.calendariosorpresas.app.ui.almanac.PendingMark
import com.calendariosorpresas.app.ui.almanac.countBefore
import com.calendariosorpresas.app.ui.almanac.xWaiting
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The debt card's X across two debts (T4b2's verifier and its recheck, blocker
 * 2): the seen ids an earlier debt left on the phone, paid while the debtor
 * never opened the calendar, never make a new debt's X look seen, whether the
 * ledger answers from the server or first from the phone's cache. So no X shows
 * whole and then draws again (x-lapiz), and «Tú» only goes up. The current
 * debt's X seen before still show whole from the first frame with the server's
 * ledger (T4b1's B2), and the card is recorded even when its dates come after
 * the page's motion started.
 */
class StaleDebtXTest {
    private val october = Instant.parse("2026-10-08T05:00:00Z")
    private val december = Instant.parse("2026-12-08T05:00:00Z")
    private val octoberX = listOf(3, 5, 7).map { LocalDate.of(2026, 10, it) }
    private val decemberX = listOf(3, 5, 7).map { LocalDate.of(2026, 12, it) }

    /** One frame of the debtor's page: which of the card's three places show their X whole, and «Tú». */
    private data class Frame(val whole: List<Boolean>, val mine: Long)

    private val blank = Frame(whole = listOf(false, false, false), mine = 0)
    private val whole = Frame(whole = listOf(true, true, true), mine = 3)

    /** What an earlier screen left: the card of the debt opened at [since], its [dates] seen drawn. */
    private fun PencilSeen.sawDebtCard(since: Instant, dates: List<LocalDate>) {
        val card = dates.map(MarkIds::debt).toSet()
        // The page's t = 0 with the card known, then each X written seen as it drew.
        keepDebtCard("ana", card, since)
        card.forEach { markSeen("ana", it) }
    }

    /**
     * A ledger's answer: the debt opened at [since], the days of its card's three X, whether the cache
     * gave it, and the person's X count, which «Tú» shows.
     */
    private data class Answer(val since: Instant, val dates: List<LocalDate>, val fromCache: Boolean, val xCount: Long = 3)

    /**
     * One opening of the debtor's page, as CalendarScreen wires it, its inputs
     * arriving one at a time: the ledger's answers, the end of the page's wait
     * (MOTION_WAIT_MS), the seen days, the card's dates (complete). Each step
     * adds a frame. The debt has three X and «Tú» counts the answer's X.
     * [restored] and [restoredWait]: the server's confirmation and the end of the
     * page's wait, as the page's saved state held them when it was recreated.
     * [animate]: false with "Quitar animaciones", when every mark is whole from
     * the start. [seenLoaded]: whether the seen days are in from the start.
     */
    private class Opening(
        private val seen: PencilSeen,
        restored: String? = null,
        animate: Boolean = true,
        restoredWait: String? = null,
        seenLoaded: Boolean = true,
    ) {
        private val queue = MarkQueue("ana", seen, animate)
        private val keeper = DebtCardKeeper(seen, "ana")
        private val waitingInk = MarkInk(PencilDraw.X, drawn = !animate)
        private var answer: Answer? = null

        /** The saved state's confirmation, which a recreated page restores. */
        var confirmedBy: String? = restored
            private set
        private val confirmed get() = savedInThisProcess(confirmedBy)

        /** The saved state's end of the wait, which a recreated page restores (L70, Q1). */
        var waitedBy: String? = restoredWait
            private set

        /** This page's own wait, which every composition runs again (P2-B1). */
        private var waited = false
        private var seenIn = seenLoaded
        private var datesIn = false

        /** Whether the motion's t = 0 has come. */
        var started = false
            private set
        val frames = mutableListOf<Frame>()

        /** The ledger answers; a new debt's card dates are read again (DebtKey). */
        fun ledger(next: Answer) = apply {
            if (next.since != answer?.since) datesIn = false
            answer = next
            if (!next.fromCache) confirmedBy = ThisProcess.token
            frame()
        }

        /** The page's wait ends: this page's, saved as this process's token too. */
        fun waitEnds() = apply {
            waited = true
            waitedBy = ThisProcess.token
            frame()
        }

        /** Whether a debt the cache gives still waits for the page's wait ([debtWaited]). */
        fun debtWaits(): Boolean = !debtWaited(waited, waitedBy)

        fun seenLoad() = apply {
            seenIn = true
            frame()
        }

        fun datesLoad() = apply {
            datesIn = true
            frame()
        }

        /** The new X the queue holds draw: each is written seen at its first stroke, then lands. */
        fun xDraw() = apply {
            planned(view()).filter { (_, ink) -> !ink.startedDrawn }.forEach { (mark, ink) ->
                seen.markSeen("ana", mark.id)
                runBlocking { ink.finish() }
            }
            frame()
        }

        /** How many of the card's X the queue would draw now. */
        fun toDraw(): Int = planned(view()).count { (_, ink) -> !ink.startedDrawn }

        /** Whether the ledger's debt is still the cache's guess. */
        fun provisional() =
            debtProvisional(owesDebt = true, fromCache = answer!!.fromCache, confirmed = confirmed, waited = debtWaited(waited, waitedBy))

        /** Whether the page's motion may start now: it waits for this page's own wait, not the process's. */
        fun ready(): Boolean = motionReady(
            hasCalendar = true,
            ledgerAnswered = answer != null && !provisional(),
            owesDebt = true,
            seenKnown = seenIn,
            debtDatesKnown = datesIn,
            waited = waited,
        )

        private fun view(): DebtCardView =
            debtCardView(queue, answer!!.since, 3, answer!!.dates.takeIf { datesIn }, "ana", provisional(), xCount = answer!!.xCount)

        private fun planned(view: DebtCardView): List<Pair<PendingMark, MarkInk>> =
            view.slots.orEmpty().filterNotNull().map { it to queue.ink(it) }

        private fun frame() {
            // The motion's t = 0, and from then on the card as it becomes known.
            val ready = ready()
            if (answer == null) {
                started = started || ready
                return
            }
            val view = view()
            if (started || ready) {
                started = true
                keeper.keep(debtCardKnown(answered = true, owesDebt = true, view = view, complete = datesIn), answer!!.since.takeIf { datesIn })
            }
            val slots = view.slots
            frames += Frame(
                whole = (0 until 3).map { place ->
                    when {
                        slots != null -> slots[place]?.let { queue.ink(it).landed } ?: true
                        debtPlaceSeen(place, view.seen) -> true
                        else -> waitingInk.landed
                    }
                },
                mine = countBefore(answer!!.xCount, xWaiting(planned(view), "ana", view.unplaced)),
            )
        }
    }

    @Test
    fun `an earlier, paid debt's seen X never make the new debt's X look seen`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(october, octoberX)
        // «Ya me pagó», then the third X of a new debt, and only then the calendar on this phone.
        val opening = Opening(seen).ledger(Answer(december, decemberX, fromCache = false)).datesLoad().xDraw()
        assertEquals(listOf(blank, blank, whole), opening.frames)
    }

    @Test
    fun `the current debt's X seen before show whole from the first frame, and «Tú» never steps back`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val opening = Opening(seen).ledger(Answer(december, decemberX, fromCache = false)).datesLoad().xDraw()
        assertEquals(listOf(whole, whole, whole), opening.frames)
    }

    @Test
    fun `a paid debt the cache still holds never shows whole before the server's new debt draws, and «Tú» only goes up`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(october, octoberX)
        // The phone's cache still holds October's debt, and its card's dates load from it.
        val opening = Opening(seen)
            .ledger(Answer(october, octoberX, fromCache = true))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false))
            .datesLoad()
            .xDraw()
        assertEquals(listOf(blank, blank, blank, blank, whole), opening.frames)
        // The new debt's card is the one recorded.
        assertEquals(december, seen.debtOfSeenX("ana"))
    }

    @Test
    fun `a cached debt the server confirms shows its seen X whole once confirmed, without drawing them`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val opening = Opening(seen)
            .ledger(Answer(december, decemberX, fromCache = true))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false))
        assertEquals(listOf(blank, blank, whole), opening.frames)
        assertEquals(0, opening.toDraw())
    }

    @Test
    fun `while the debt is provisional «Las X» waits for the cache's larger count too, so «Tú» never steps down (L60, R2)`() {
        val seen = PencilSeen(MemoryPreferences())
        // The phone's cache counts a fourth X; the server's answer holds three.
        val opening = Opening(seen)
            .ledger(Answer(december, decemberX, fromCache = true, xCount = 4))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false))
            .datesLoad()
            .xDraw()
        // «Tú»: 0, 0, 0, 0, 3; never 1 before the 0.
        assertEquals(listOf(blank, blank, blank, blank, whole), opening.frames)
    }

    @Test
    fun `with five X, the cache's count and then the server's same count, «Tú» goes 0, 2, 5 and never down (L67)`() {
        val seen = PencilSeen(MemoryPreferences())
        val opening = Opening(seen)
            .ledger(Answer(december, decemberX, fromCache = true, xCount = 5))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false, xCount = 5))
            .xDraw()
        // While provisional «Las X» waits for all five; then for the card's three as they draw.
        assertEquals(listOf(blank, blank, blank.copy(mine = 2), whole.copy(mine = 5)), opening.frames)
        assertEquals(opening.frames.map { it.mine }.sorted(), opening.frames.map { it.mine })
    }

    @Test
    fun `with animations off «Tú» shows the ledger's own count from the first frame and the card is whole (L67)`() {
        val seen = PencilSeen(MemoryPreferences())
        val opening = Opening(seen, animate = false)
            .ledger(Answer(december, decemberX, fromCache = true, xCount = 5))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false, xCount = 5))
        assertEquals(List(3) { whole.copy(mine = 5) }, opening.frames)
        assertEquals(0, opening.toDraw())
    }

    @Test
    fun `after a configuration change the server's confirmation holds, so the cache's first answer shows the seen X whole (L60, N1)`() {
        val seen = PencilSeen(MemoryPreferences())
        val first = Opening(seen).ledger(Answer(december, decemberX, fromCache = false)).datesLoad().xDraw()
        // The page is recreated in the same process: the listener re-attaches and the cache answers first.
        val recreated = Opening(seen, restored = first.confirmedBy)
            .ledger(Answer(december, decemberX, fromCache = true))
            .datesLoad()
        assertEquals(listOf(whole, whole), recreated.frames)
        assertEquals(0, recreated.toDraw())
    }

    @Test
    fun `after a process death a restored confirmation does not count, so the cache's answer waits for the server's (L60, N1)`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val restarted = Opening(seen, restored = "an earlier process's token")
            .ledger(Answer(december, decemberX, fromCache = true))
            .datesLoad()
            .ledger(Answer(december, decemberX, fromCache = false))
        assertEquals(listOf(blank, blank, whole), restarted.frames)
        assertEquals(0, restarted.toDraw())
    }

    @Test
    fun `offline, once the page's wait ends, the cached debt is trusted - its seen X whole, without drawing them`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val opening = Opening(seen)
            .ledger(Answer(december, decemberX, fromCache = true))
            .waitEnds()
            .datesLoad()
        assertEquals(listOf(blank, whole, whole), opening.frames)
        assertEquals(0, opening.toDraw())
    }

    @Test
    fun `offline, after a configuration change the cached debt does not wait again, so its seen X stay whole and «Tú» at 3 (L70, Q1)`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val first = Opening(seen).ledger(Answer(december, decemberX, fromCache = true)).waitEnds().datesLoad()
        assertEquals(listOf(blank, whole, whole), first.frames)
        // Recreated in the same process (a rotation, dark mode), still offline: the cache answers again.
        val recreated = Opening(seen, restoredWait = first.waitedBy)
        assertFalse(recreated.debtWaits())
        recreated.ledger(Answer(december, decemberX, fromCache = true)).datesLoad()
        // «Tú» 3, 3; never 3 → 0 → 3.
        assertEquals(listOf(whole, whole), recreated.frames)
        assertEquals(0, recreated.toDraw())
    }

    @Test
    fun `after a configuration change the motion still waits for the ledger, the seen days and the debt's dates, or the page's own wait (P2-B1)`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val first = Opening(seen).ledger(Answer(december, decemberX, fromCache = true)).waitEnds().datesLoad()
        // Recreated in the same process: the calendar shows before anything else is in.
        val recreated = Opening(seen, restoredWait = first.waitedBy, seenLoaded = false)
        assertFalse(recreated.ready())
        recreated.ledger(Answer(december, decemberX, fromCache = true))
        // The cached debt is trusted at once (L70, Q1), but the seen days and the dates are still out.
        assertFalse(recreated.provisional())
        assertFalse(recreated.ready())
        recreated.seenLoad()
        assertFalse(recreated.ready())
        recreated.datesLoad()
        assertTrue(recreated.ready())
        assertEquals(listOf(whole, whole, whole), recreated.frames)
        assertEquals(0, recreated.toDraw())
        // With none of it in, only the recreated page's own wait starts the motion.
        val waiting = Opening(seen, restoredWait = first.waitedBy, seenLoaded = false)
        assertFalse(waiting.ready())
        assertTrue(waiting.waitEnds().ready())
        assertTrue(waiting.started)
    }

    @Test
    fun `after a process death a restored end of the wait does not count, so the cached debt waits again (L70, Q1)`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.sawDebtCard(december, decemberX)
        val restarted = Opening(seen, restoredWait = "an earlier process's token")
        assertTrue(restarted.debtWaits())
        restarted.ledger(Answer(december, decemberX, fromCache = true)).waitEnds().datesLoad()
        assertEquals(listOf(blank, whole, whole), restarted.frames)
        assertEquals(0, restarted.toDraw())
    }

    @Test
    fun `a card whose dates come after the motion started is recorded, so the next opening shows its X whole from the first frame`() {
        val seen = PencilSeen(MemoryPreferences())
        // The debtor's first opening: the page's wait ends before the card's dates are in, then its X draw.
        val first = Opening(seen)
            .ledger(Answer(december, decemberX, fromCache = false))
            .waitEnds()
            .datesLoad()
            .xDraw()
        assertEquals(listOf(blank, blank, blank, whole), first.frames)
        // The next opening, the server answering first: whole from the first frame, «Tú» at 3.
        val next = Opening(seen).ledger(Answer(december, decemberX, fromCache = false)).datesLoad()
        assertEquals(listOf(whole, whole), next.frames)
    }
}
