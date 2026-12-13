package com.calendariosorpresas.app.surprises

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * One read per day, shared by everything that shows it (U1.1-U1.3; abrir-dia
 * §4, "The read"): it starts at the cell's touch-down, a cancelled tap keeps
 * its result for the next open, a revisit shows what was read before and then
 * refreshes it, and the waiting sheet hands over what it read with no second
 * read.
 */
class DayReadTest {

    private val tenth = DayReadKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val eleventh = tenth.copy(dayId = "11")

    /** A loader whose reads the test answers one by one, per key, counting them. */
    private class HeldLoader {
        val calls = mutableListOf<DayReadKey>()
        private val pending = mutableMapOf<DayReadKey, ArrayDeque<CompletableDeferred<String?>>>()

        suspend fun load(key: DayReadKey): String? {
            calls += key
            val answer = CompletableDeferred<String?>()
            pending.getOrPut(key) { ArrayDeque() }.addLast(answer)
            return answer.await()
        }

        /** Answers [key]'s oldest read still waiting with [value] (null: it failed). */
        fun answer(key: DayReadKey, value: String?) {
            val answer = pending[key]?.removeFirstOrNull() ?: error("no read of $key is waiting")
            answer.complete(value)
        }

        fun count(key: DayReadKey) = calls.count { it == key }
    }

    private fun CoroutineScope.reads(loader: HeldLoader) = DayReads<DayReadKey, String>(this, loader::load)

    /** The phone's clock, in ms, for the reads that keep a cancelled tap's result. */
    private var clock = 0L

    private fun CoroutineScope.timedReads(loader: HeldLoader) = DayReads<DayReadKey, String>(this, loader::load, now = { clock })

    /** Lets every launched read run up to its next suspension. */
    private suspend fun settle() = repeat(3) { yield() }

    @Test
    fun `the read starts at the touch-down and the open joins it instead of reading again`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.prefetch(tenth)
        settle()
        assertEquals(1, loader.count(tenth))
        val read = reads.open(tenth)
        assertEquals(DayReadState.Waiting, read.state)
        settle()
        assertEquals(1, loader.count(tenth))
        loader.answer(tenth, "surprise")
        settle()
        assertEquals(DayReadState.Ready("surprise"), read.state)
        assertEquals(1, loader.count(tenth))
    }

    @Test
    fun `a second touch-down while the read is in flight starts nothing new`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.prefetch(tenth)
        settle()
        reads.prefetch(tenth)
        settle()
        assertEquals(1, loader.count(tenth))
        loader.answer(tenth, "surprise")
        settle()
    }

    @Test
    fun `a cancelled tap keeps its result for the next open, with no second read`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        // The press is cancelled (O1c): nobody opens, and the read runs on.
        reads.prefetch(tenth)
        settle()
        loader.answer(tenth, "surprise")
        settle()
        // Another touch-down before the open keeps it as well.
        reads.prefetch(tenth)
        settle()
        val read = reads.open(tenth)
        assertEquals(DayReadState.Ready("surprise"), read.state)
        settle()
        assertEquals(1, loader.count(tenth))
    }

    @Test
    fun `a cancelled tap's result is kept for 30 s from the end of its read`() {
        assertTrue(keepsUnclaimed(readAt = 5_000, now = 5_000))
        assertTrue(keepsUnclaimed(readAt = 5_000, now = 34_999))
        assertFalse(keepsUnclaimed(readAt = 5_000, now = 35_000))
        assertEquals(30_000L, UNCLAIMED_KEEP_MS)
    }

    @Test
    fun `within 30 s the next open takes a cancelled tap's result with no read`() = runBlocking {
        val loader = HeldLoader()
        val reads = timedReads(loader)
        clock = 1_000
        reads.prefetch(tenth)
        settle()
        clock = 1_400
        loader.answer(tenth, "read at the touch-down")
        settle()
        clock = 31_399
        reads.prefetch(tenth)
        val read = reads.open(tenth)
        settle()
        assertEquals(DayReadState.Ready("read at the touch-down"), read.state)
        assertEquals(1, loader.count(tenth))
    }

    @Test
    fun `past 30 s a cancelled tap's result is dropped and the touch-down reads fresh behind the skeleton`() = runBlocking {
        val loader = HeldLoader()
        val reads = timedReads(loader)
        // 08:00, a scroll that starts on the cell: drawn, not filled yet.
        clock = 0
        reads.prefetch(tenth)
        settle()
        loader.answer(tenth, "08:00 drawn, not filled")
        settle()
        // 13:00: the builder filled it. The touch-down reads it again, with no old value to show.
        clock = 5 * 60 * 60 * 1_000L
        reads.prefetch(tenth)
        val read = reads.open(tenth)
        assertEquals(DayReadState.Waiting, read.state)
        settle()
        assertEquals(2, loader.count(tenth))
        loader.answer(tenth, "13:00 filled")
        settle()
        assertEquals(DayReadState.Ready("13:00 filled"), read.state)
    }

    @Test
    fun `past 30 s an open with no touch-down reads fresh too, never showing the old result`() = runBlocking {
        val loader = HeldLoader()
        val reads = timedReads(loader)
        reads.prefetch(tenth)
        settle()
        loader.answer(tenth, "unseen")
        settle()
        clock = 30_000
        val read = reads.open(tenth)
        assertEquals(DayReadState.Waiting, read.state)
        settle()
        assertEquals(2, loader.count(tenth))
        loader.answer(tenth, "seen")
        settle()
        assertEquals(DayReadState.Ready("seen"), read.state)
    }

    @Test
    fun `an answer missing a part the day needs shows only when nothing whole was read, and never replaces one`() = runBlocking {
        val loader = HeldLoader()
        // "?" marks an answer whose empty mark couldn't be read.
        val reads = DayReads<DayReadKey, String>(this, loader::load, complete = { !it.endsWith("?") })
        val read = reads.open(tenth)
        settle()
        loader.answer(tenth, "first?")
        settle()
        assertEquals(DayReadState.Ready("first?"), read.state)
        reads.open(tenth)
        settle()
        loader.answer(tenth, "whole")
        settle()
        assertEquals(DayReadState.Ready("whole"), read.state)
        reads.open(tenth)
        settle()
        loader.answer(tenth, "later?")
        settle()
        assertEquals(DayReadState.Ready("whole"), read.state)
    }

    @Test
    fun `«Reintentar» reads from nothing, so the day waits on its skeleton`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        val read = reads.open(tenth)
        settle()
        loader.answer(tenth, "a day the screen showed as failed")
        settle()
        read.restart()
        assertEquals(DayReadState.Waiting, read.state)
        settle()
        loader.answer(tenth, "read again")
        settle()
        assertEquals(DayReadState.Ready("read again"), read.state)
    }

    @Test
    fun `a revisit shows the surprise read before at once, then the server's`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        val first = reads.open(tenth)
        settle()
        loader.answer(tenth, "as first read")
        settle()
        assertEquals(DayReadState.Ready("as first read"), first.state)

        // The revisit, from a touch-down or from the open itself: the kept surprise first.
        reads.prefetch(tenth)
        val again = reads.open(tenth)
        assertEquals(DayReadState.Ready("as first read"), again.state)
        settle()
        assertEquals(2, loader.count(tenth))
        loader.answer(tenth, "refreshed")
        settle()
        assertEquals(DayReadState.Ready("refreshed"), again.state)
    }

    @Test
    fun `a revisit with no touch-down refreshes too`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.open(tenth)
        settle()
        loader.answer(tenth, "as first read")
        settle()
        val again = reads.open(tenth)
        assertEquals(DayReadState.Ready("as first read"), again.state)
        settle()
        assertEquals(2, loader.count(tenth))
        loader.answer(tenth, "refreshed")
        settle()
        assertEquals(DayReadState.Ready("refreshed"), again.state)
    }

    @Test
    fun `a refresh that fails keeps the surprise read before`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.open(tenth)
        settle()
        loader.answer(tenth, "as first read")
        settle()
        val again = reads.open(tenth)
        settle()
        loader.answer(tenth, null)
        settle()
        assertEquals(DayReadState.Ready("as first read"), again.state)
    }

    @Test
    fun `the waiting sheet hands over its surprise and the day reads nothing`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.handOver(tenth, "the sheet's surprise")
        val read = reads.open(tenth)
        assertEquals(DayReadState.Ready("the sheet's surprise"), read.state)
        settle()
        assertTrue(loader.calls.isEmpty())
    }

    @Test
    fun `a hand-over replaces a read still in flight, which then changes nothing`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.prefetch(tenth)
        settle()
        reads.handOver(tenth, "the sheet's surprise")
        val read = reads.open(tenth)
        assertEquals(DayReadState.Ready("the sheet's surprise"), read.state)
        assertEquals(1, loader.count(tenth))
    }

    @Test
    fun `a failed read shows as failed, and the next open or touch-down reads again`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        val read = reads.open(tenth)
        settle()
        loader.answer(tenth, null)
        settle()
        assertEquals(DayReadState.Failed, read.state)

        // A failure is never kept: the next touch-down reads again.
        reads.prefetch(tenth)
        settle()
        assertEquals(2, loader.count(tenth))
        assertEquals(DayReadState.Waiting, read.state)
        loader.answer(tenth, "surprise")
        settle()
        assertEquals(DayReadState.Ready("surprise"), reads.open(tenth).state)
        assertEquals(2, loader.count(tenth))
    }

    @Test
    fun `«Reintentar» restarts the read, and an answer to the read it replaced is dropped`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        val read = reads.open(tenth)
        settle()
        read.restart()
        assertEquals(DayReadState.Waiting, read.state)
        settle()
        assertEquals(2, loader.count(tenth))
        // The first read was cancelled: its late answer, if any, changes nothing.
        loader.answer(tenth, "stale")
        loader.answer(tenth, "fresh")
        settle()
        assertEquals(DayReadState.Ready("fresh"), read.state)
    }

    @Test
    fun `two days never mix, nor the same day for its builder and its recipient`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        val built = tenth.copy(isBuilder = true)
        reads.prefetch(tenth)
        reads.prefetch(eleventh)
        reads.prefetch(built)
        settle()
        loader.answer(eleventh, "the 11th")
        settle()
        val recipients = reads.open(tenth)
        val builders = reads.open(built)
        assertEquals(DayReadState.Waiting, recipients.state)
        assertEquals(DayReadState.Ready("the 11th"), reads.open(eleventh).state)
        assertEquals(DayReadState.Waiting, builders.state)
        loader.answer(built, "the builder's 10th")
        loader.answer(tenth, "the recipient's 10th")
        settle()
        assertEquals(DayReadState.Ready("the recipient's 10th"), recipients.state)
        assertEquals(DayReadState.Ready("the builder's 10th"), builders.state)
        assertEquals(listOf(1, 1, 1), listOf(tenth, eleventh, built).map(loader::count))
    }

    @Test
    fun `a forgotten day reads again from nothing on its next open`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.open(tenth)
        settle()
        loader.answer(tenth, "before the builder's change")
        settle()
        reads.forget(tenth)
        val again = reads.open(tenth)
        assertEquals(DayReadState.Waiting, again.state)
        settle()
        assertEquals(2, loader.count(tenth))
        loader.answer(tenth, "after it")
        settle()
    }

    @Test
    fun `clearing forgets every day`() = runBlocking {
        val loader = HeldLoader()
        val reads = reads(loader)
        reads.handOver(tenth, "the sheet's surprise")
        reads.clear()
        assertEquals(DayReadState.Waiting, reads.open(tenth).state)
        settle()
        assertEquals(1, loader.count(tenth))
        loader.answer(tenth, "surprise")
        settle()
    }

    @Test
    fun `a send waits for the seen mark in flight, which runs once`() = runBlocking {
        var marks = 0
        val mark = CompletableDeferred<Unit>()
        val gate = SeenGate {
            marks++
            mark.await()
        }
        val open = launch(start = CoroutineStart.UNDISPATCHED) { gate.pass() }
        val sent = async(start = CoroutineStart.UNDISPATCHED) {
            gate.pass()
            "sent"
        }
        settle()
        assertFalse(sent.isCompleted)
        mark.complete(Unit)
        assertEquals("sent", sent.await())
        open.join()
        gate.pass()
        assertEquals(1, marks)
    }

    @Test
    fun `a seen mark that failed is tried again by the send`() = runBlocking {
        var marks = 0
        val gate = SeenGate {
            marks++
            if (marks == 1) throw IllegalStateException("offline")
        }
        try {
            gate.pass()
            fail("the first mark fails")
        } catch (expected: IllegalStateException) {
            assertEquals("offline", expected.message)
        }
        gate.pass()
        gate.pass()
        assertEquals(2, marks)
    }

    @Test
    fun `the recipient's filled day needs no empty mark, an unfilled one does`() {
        val filled = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, "Hola", "Un mensaje"))
        val drawn = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, "", ""))
        val failed = Result.failure<EmptyMark?>(IllegalStateException("offline"))
        val unseen = Result.success<DayOpen?>(null)
        assertEquals(
            DayContent(filled, mark = null, seen = SeenState.Loaded(null)),
            dayContentOf(isBuilder = false, filled, failed, unseen),
        )
        // The surprise was read: the day keeps it, with the mark it needs unread.
        assertEquals(
            DayContent(drawn, mark = null, seen = SeenState.Loaded(null), markUnread = true),
            dayContentOf(isBuilder = false, drawn, failed, unseen),
        )
        assertEquals(
            DayContent(SurpriseResult.Locked, mark = null, seen = SeenState.Loaded(null), markUnread = true),
            dayContentOf(isBuilder = false, SurpriseResult.Locked, failed, unseen),
        )
        assertEquals(
            DayContent(SurpriseResult.Locked, EmptyMark(grace = true), SeenState.Loaded(null)),
            dayContentOf(isBuilder = false, SurpriseResult.Locked, Result.success(EmptyMark(grace = true)), unseen),
        )
    }

    @Test
    fun `the builder's day needs the empty mark unless it is filled and seen, and a denial is a failure`() {
        val filled = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, "Hola", "Un mensaje"))
        val failedMark = Result.failure<EmptyMark?>(IllegalStateException("offline"))
        val seenAt = DayOpen(seenAt = null)
        assertEquals(
            DayContent(filled, mark = null, seen = SeenState.Loaded(seenAt)),
            dayContentOf(isBuilder = true, filled, failedMark, Result.success(seenAt)),
        )
        // Not seen, or the seen mark unread: whether its midnight closed it needs the empty mark.
        assertEquals(
            DayContent(filled, mark = null, seen = SeenState.Loaded(null), markUnread = true),
            dayContentOf(isBuilder = true, filled, failedMark, Result.success(null)),
        )
        assertEquals(
            DayContent(filled, mark = null, seen = SeenState.Error, markUnread = true),
            dayContentOf(isBuilder = true, filled, failedMark, Result.failure(IllegalStateException("offline"))),
        )
        assertEquals(
            DayContent(filled, mark = null, seen = SeenState.Error),
            dayContentOf(isBuilder = true, filled, Result.success(null), Result.failure(IllegalStateException("offline"))),
        )
        assertEquals(
            DayContent(SurpriseResult.Empty, mark = null, seen = SeenState.Loaded(null), markUnread = true),
            dayContentOf(isBuilder = true, SurpriseResult.Empty, failedMark, Result.success(null)),
        )
        // The rules always let the builder read: a denial is a failure.
        assertNull(dayContentOf(isBuilder = true, SurpriseResult.Locked, Result.success(null), Result.success(null)))
    }

    @Test
    fun `the waiting sheet's surprise is the whole day for its recipient`() {
        val surprise = Surprise(SurpriseType.PHOTO, "", "", photos = listOf("a.jpg"))
        assertEquals(
            DayContent(SurpriseResult.Ready(surprise), mark = null, seen = SeenState.Loaded(null)),
            sheetContent(surprise),
        )
    }
}
