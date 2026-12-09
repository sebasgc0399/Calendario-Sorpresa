package com.calendariosorpresas.app.notifications

import androidx.core.app.NotificationCompat
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.ideas.IdeasCallFailed
import com.calendariosorpresas.app.surprises.ideas.IdeasFailure
import com.calendariosorpresas.app.surprises.ideas.dayIdeasOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * The rescue before midnight (CLAUDE.md, "AI", point 2): the 18-19 h reminder
 * shows one idea the server already stored for the empty day that opens at the
 * coming midnight, and goes out as before when there is none.
 */
class RescueIdeaTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val december = YearMonth.of(2026, 12)

    private val ideas = dayIdeasOf(
        mapOf(
            "types" to mapOf(
                "message" to mapOf("items" to listOf("Hoy también te escogería a ti", "Gracias por este año")),
                "photo" to mapOf("items" to listOf("Una foto de la taza en la que te sirvo el café")),
            ),
        ),
    )

    private fun reminder(kind: NoticeKind = NoticeKind.FILL_REMINDER, title: String = "Navidad 2026") =
        Notice(kind, "c1", title, null, Instant.parse("2026-12-04T23:00:00Z"))

    @Test
    fun theDayIsTheOneThatOpensAtTheComingMidnightInTheCalendarsZone() {
        // 18:30 in Bogotá on 4 December: day 5 opens at midnight.
        assertEquals(5, rescueDayNumber(december, bogota, Instant.parse("2026-12-04T23:30:00Z")))
        // The eve of the month opens day 1, the eve of the last day opens day 31.
        assertEquals(1, rescueDayNumber(december, bogota, Instant.parse("2026-11-30T23:30:00Z")))
        assertEquals(31, rescueDayNumber(december, bogota, Instant.parse("2026-12-30T23:30:00Z")))
    }

    @Test
    fun noDayWhenTheComingMidnightOpensNoDayOfTheMonth() {
        // The reminders start 15 days before the month: those midnights open nothing yet.
        assertNull(rescueDayNumber(december, bogota, Instant.parse("2026-11-16T23:30:00Z")))
    }

    @Test
    fun aDrawnDayGetsTheFirstIdeaOfTheTypeItDrew() {
        val drawn = SurpriseResult.Ready(Surprise(type = SurpriseType.PHOTO, title = "", body = ""))

        assertEquals(RescueIdea(5, "Una foto de la taza en la que te sirvo el café"), rescueIdea(5, drawn, ideas))
    }

    @Test
    fun aDayNotDrawnYetGetsItsFirstQuickMessage() {
        assertEquals(RescueIdea(5, "Hoy también te escogería a ti"), rescueIdea(5, SurpriseResult.Empty, ideas))
    }

    @Test
    fun noIdeaForAFilledDayOrAMissingLine() {
        val filled = SurpriseResult.Ready(Surprise(type = SurpriseType.MESSAGE, title = "", body = "Te quiero"))
        val drawnVoucher = SurpriseResult.Ready(Surprise(type = SurpriseType.VOUCHER, title = "", body = ""))
        val unknownType = SurpriseResult.Ready(Surprise(type = null, title = "", body = ""))

        assertNull(rescueIdea(5, filled, ideas))
        // "Lo que sale es ley": another type's idea would not help.
        assertNull(rescueIdea(5, drawnVoucher, ideas))
        assertNull(rescueIdea(5, unknownType, ideas))
        assertNull(rescueIdea(5, SurpriseResult.Locked, ideas))
        assertNull(rescueIdea(5, SurpriseResult.Empty, dayIdeasOf(null)))
    }

    @Test
    fun theReminderShowsTheIdeaAfterItsCount() {
        val text = fillReminderText(reminder(), 3, RescueIdea(5, "Hoy también te escogería a ti"))

        assertEquals(
            "Llena tu calendario" to "A «Navidad 2026» le faltan 3 días por llenar. " +
                "El día 5 se abre a medianoche y aún está por llenar. Una idea: «Hoy también te escogería a ti»",
            text,
        )
    }

    @Test
    fun withoutAnIdeaTheRemindersKeepTodaysText() {
        assertEquals("Llena tu calendario" to "A «Navidad 2026» le faltan 3 días por llenar.", fillReminderText(reminder(), 3, null))
        assertEquals("Llena tu calendario" to "A «Navidad 2026» le falta 1 día por llenar.", fillReminderText(reminder(), 1, null))
        assertEquals(
            "Llena tu calendario" to "Revisa si a «tu calendario» le faltan días por llenar.",
            fillReminderText(reminder(title = " "), null, null),
        )
        assertEquals(
            "Ya se acerca «Navidad 2026»" to "Le faltan 4 días por llenar. Ve armándolo sin afán.",
            fillReminderText(reminder(NoticeKind.FILL_HEADS_UP), 4, null),
        )
    }

    @Test
    fun aDeniedOrFailedReadGivesNoIdea() {
        val failures = mutableListOf<Exception>()

        val idea = runBlocking {
            rescueWithin(1_000, onFailure = { failures += it }) { throw IdeasCallFailed(IdeasFailure.MISSING, null) }
        }

        assertNull(idea)
        assertEquals(1, failures.size)
    }

    @Test
    fun aReadThatDoesNotAnswerInTimeGivesNoIdea() {
        // The outer limit only keeps a broken implementation from hanging the test.
        val idea = runBlocking { withTimeout(5_000) { rescueWithin(50, onFailure = {}) { awaitCancellation() } } }

        assertNull(idea)
    }

    @Test
    fun aReadCancelledOnItsOwnGivesNoIdea() {
        // A cancelled Play Services task throws CancellationException while the receiver is still running.
        val failures = mutableListOf<Exception>()

        val idea = runBlocking {
            rescueWithin(1_000, onFailure = { failures += it }) { throw CancellationException("task cancelled") }
        }

        assertNull(idea)
        assertEquals(1, failures.size)
    }

    @Test
    fun aCancelledCallerIsNotSwallowed() {
        val thrown = AtomicReference<Throwable?>()
        val returned = AtomicBoolean(false)
        val failures = mutableListOf<Exception>()

        runBlocking {
            val job = launch {
                try {
                    rescueWithin(5_000, onFailure = { failures += it }) { awaitCancellation() }
                    returned.set(true)
                } catch (e: Throwable) {
                    thrown.set(e)
                    throw e
                }
            }
            delay(50)
            job.cancelAndJoin()
        }

        assertTrue(thrown.get() is CancellationException)
        assertFalse(returned.get())
        assertTrue(failures.isEmpty())
    }

    @Test
    fun aReminderWithAnIdeaStaysOffTheLockScreen() {
        assertEquals(NotificationCompat.VISIBILITY_SECRET, fillReminderVisibility(RescueIdea(5, "Hoy también te escogería a ti")))
    }

    @Test
    fun aReminderWithoutAnIdeaKeepsTodaysVisibility() {
        // Null: the notification sets no visibility, as every notice did before.
        assertNull(fillReminderVisibility(null))
    }
}
