package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.ideas.DayIdeas
import com.calendariosorpresas.app.surprises.ideas.IdeasCallFailed
import com.calendariosorpresas.app.surprises.ideas.IdeasFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * The evening reminder's delivery when its alarm goes off ([deliverFillReminder]),
 * with the rescue's read ([rescueWithin], [readRescueIdea]): the count and the
 * idea's read start together, a slow, denied or failed read never holds the
 * reminder past the limit or changes it, a full calendar drops its reminders
 * without waiting, and the ideas listener is always removed. The verifier's
 * probe cases (front C T5), with the 7 s limit scaled down to [LIMIT_MS].
 */
class FillDeliveryTest {
    private class StandInFirestoreFailure : Exception("stands in for FirebaseFirestoreException")

    /** Counts the listeners a fake [ideasFlow] adds and removes. */
    private class Listener {
        val added = AtomicInteger()
        val removed = AtomicInteger()
    }

    private enum class Ideas { DENY, HANG }

    /**
     * Shaped like IdeasRepository.dayIdeas: a callbackFlow whose callback comes
     * from another thread, and whose awaitClose removes the listener.
     */
    private fun ideasFlow(listener: Listener, behavior: Ideas): Flow<DayIdeas> = callbackFlow {
        listener.added.incrementAndGet()
        val callbacks = thread {
            try {
                Thread.sleep(CALLBACK_DELAY_MS)
                if (behavior == Ideas.DENY) close(IdeasCallFailed(IdeasFailure.MISSING, null))
            } catch (_: InterruptedException) {
            }
        }
        awaitClose {
            listener.removed.incrementAndGet()
            callbacks.interrupt()
        }
    }

    private class Run {
        val posted = mutableListOf<Pair<Int?, RescueIdea?>>()
        var dropped = 0
        val failures = mutableListOf<Exception>()
        val readsCancelled = AtomicInteger()
    }

    /** A surprise read that never answers, counting its cancellation. */
    private suspend fun hang(run: Run): Nothing = try {
        awaitCancellation()
    } finally {
        run.readsCancelled.incrementAndGet()
    }

    /** The receiver's fill branch for a reminder whose day 5 opens at midnight, each read within [LIMIT_MS]. */
    private suspend fun deliver(
        run: Run,
        count: suspend () -> Int?,
        fetch: suspend () -> SurpriseResult,
        ideas: () -> Flow<DayIdeas>,
    ) = deliverFillReminder(
        count = { withTimeoutOrNull(LIMIT_MS) { count() } },
        rescue = { rescueWithin(LIMIT_MS, onFailure = { run.failures += it }) { readRescueIdea(5, fetch, ideas) } },
        post = { emptyDays, idea -> run.posted += emptyDays to idea },
        drop = { run.dropped++ },
    )

    private fun elapsedMs(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000
    }

    @Test
    fun aHungIdeaReadPostsTheCountWithoutAnIdeaAtTheLimit() {
        val run = Run()
        val listener = Listener()

        val ms = elapsedMs {
            runBlocking { deliver(run, count = { 3 }, fetch = { SurpriseResult.Empty }, ideas = { ideasFlow(listener, Ideas.HANG) }) }
        }

        assertEquals(listOf<Pair<Int?, RescueIdea?>>(3 to null), run.posted)
        assertTrue("took $ms ms", ms >= LIMIT_MS && ms < LIMIT_MS + SLACK_MS)
        assertTrue(run.failures.isEmpty())
        assertEquals(1, listener.added.get())
        assertEquals(1, listener.removed.get())
    }

    @Test
    fun noEmptyDayCancelsTheReadAndDropsWithoutWaiting() {
        val run = Run()
        val listener = Listener()

        val ms = elapsedMs {
            runBlocking {
                deliver(run, count = { delay(50); 0 }, fetch = { hang(run) }, ideas = { ideasFlow(listener, Ideas.HANG) })
            }
        }

        assertEquals(1, run.dropped)
        assertTrue(run.posted.isEmpty())
        assertTrue("took $ms ms", ms < LIMIT_MS)
        assertEquals(1, run.readsCancelled.get())
        assertEquals(1, listener.added.get())
        assertEquals(1, listener.removed.get())
    }

    @Test
    fun aDeniedIdeaReadPostsTheCountWithoutAnIdeaAtOnce() {
        val run = Run()
        val listener = Listener()

        val ms = elapsedMs {
            runBlocking { deliver(run, count = { 3 }, fetch = { SurpriseResult.Empty }, ideas = { ideasFlow(listener, Ideas.DENY) }) }
        }

        assertEquals(listOf<Pair<Int?, RescueIdea?>>(3 to null), run.posted)
        assertTrue(run.failures.single() is IdeasCallFailed)
        assertTrue("took $ms ms", ms < LIMIT_MS)
        assertEquals(1, listener.removed.get())
    }

    @Test
    fun aFailedSurpriseReadPostsTheCountWithoutAnIdeaAndRemovesTheListener() {
        val run = Run()
        val listener = Listener()

        runBlocking {
            deliver(
                run,
                count = { 3 },
                fetch = { delay(10); throw StandInFirestoreFailure() },
                ideas = { ideasFlow(listener, Ideas.HANG) },
            )
        }

        assertEquals(listOf<Pair<Int?, RescueIdea?>>(3 to null), run.posted)
        assertTrue(run.failures.single() is StandInFirestoreFailure)
        assertEquals(1, listener.removed.get())
    }

    @Test
    fun aCancelledReceiverPostsNothingAndRemovesTheListener() {
        val run = Run()
        val listener = Listener()
        val thrown = AtomicReference<Throwable?>()

        runBlocking {
            val job = launch {
                try {
                    deliver(run, count = { awaitCancellation() }, fetch = { hang(run) }, ideas = { ideasFlow(listener, Ideas.HANG) })
                } catch (e: Throwable) {
                    thrown.set(e)
                    throw e
                }
            }
            delay(50)
            job.cancel()
            job.join()
        }

        assertTrue(thrown.get() is CancellationException)
        assertTrue(run.posted.isEmpty())
        assertEquals(0, run.dropped)
        assertTrue(run.failures.isEmpty())
        assertEquals(1, run.readsCancelled.get())
        assertEquals(1, listener.added.get())
        assertEquals(1, listener.removed.get())
    }

    private companion object {
        /** The receiver's CHECK_TIMEOUT_MS, scaled down. */
        const val LIMIT_MS = 500L

        /** Room for a busy machine above the limit; the point is that the reminder does not wait for another limit. */
        const val SLACK_MS = 1_500L

        const val CALLBACK_DELAY_MS = 30L
    }
}
