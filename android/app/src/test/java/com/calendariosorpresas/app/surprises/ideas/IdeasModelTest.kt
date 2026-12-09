package com.calendariosorpresas.app.surprises.ideas

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The AI's lines as the app reads them (functions/ai.js): the day's stored
 * ideas, what each callable returns, how a failure reads, and when the app
 * asks for a day to be prepared.
 */
class IdeasModelTest {
    @Test
    fun aStoredDayReadsItsLinesByTypeAndSkipsWhatIsNotALine() {
        val ideas = dayIdeasOf(
            mapOf(
                "basis" to "abc",
                "types" to mapOf(
                    "message" to mapOf("items" to listOf("Uno", "  ", 3, "Dos"), "source" to "prepare"),
                    "voucher" to mapOf("items" to listOf("Vale por un café.")),
                    "dance" to mapOf("items" to listOf("No es un tipo.")),
                    "photo" to "no es un mapa",
                ),
            ),
        )
        assertEquals(listOf("Uno", "Dos"), ideas.linesFor(SurpriseType.MESSAGE))
        assertEquals(listOf("Vale por un café."), ideas.linesFor(SurpriseType.VOUCHER))
        assertEquals(emptyList<String>(), ideas.linesFor(SurpriseType.PHOTO))
        assertEquals(emptyList<String>(), dayIdeasOf(null).linesFor(SurpriseType.MESSAGE))
    }

    @Test
    fun aTypeShowsAtMostFiveLines() {
        val seven = (1..7).map { "Idea $it" }
        val ideas = dayIdeasOf(mapOf("types" to mapOf("challenge" to mapOf("items" to seven))))
        assertEquals(seven.take(5), ideas.linesFor(SurpriseType.CHALLENGE))
    }

    @Test
    fun prepareIdeasReturnsTheDaysItPreparedAndHowManyAreLeft() {
        assertEquals(PrepareResult(listOf("09", "10"), 3), prepareResultOf(mapOf("prepared" to listOf("09", "10"), "remaining" to 3)))
        assertEquals(PrepareResult(emptyList(), 0), prepareResultOf(null))
    }

    @Test
    fun theMonthIsPreparedAgainOnlyWhileTheLastCallPreparedSomethingAndDaysAreLeft() {
        assertTrue(shouldPrepareMore(PrepareResult(listOf("09"), 2), round = 1))
        assertFalse(shouldPrepareMore(PrepareResult(listOf("09"), 0), round = 1))
        assertFalse(shouldPrepareMore(PrepareResult(emptyList(), 5), round = 1))
        assertFalse(shouldPrepareMore(PrepareResult(listOf("09"), 2), round = PREPARE_ROUNDS_MAX))
    }

    @Test
    fun aDayIsAskedToBePreparedAtMostOncePerWindow() {
        val throttle = PrepareThrottle(windowMs = 1_000)
        assertTrue(throttle.take("cal/09", nowMs = 0))
        assertFalse(throttle.take("cal/09", nowMs = 999))
        assertTrue(throttle.take("cal/10", nowMs = 999))
        assertTrue(throttle.take("cal/09", nowMs = 1_000))
    }

    @Test
    fun quickRepliesKeepOnlyLinesReadyToSend() {
        val replies = repliesOf(mapOf("replies" to listOf("Gracias, Ana 😊", "", 5, "Te quiero, [PAREJA]", "Y yo a ti.")))
        assertEquals(listOf("Gracias, Ana 😊", "Y yo a ti."), replies)
        assertEquals(emptyList<String>(), repliesOf(null))
    }

    @Test
    fun otherIdeasReturnsHowManyIdeasItWrote() {
        assertEquals(3, otherIdeasCountOf(mapOf("count" to 3)))
        assertEquals(0, otherIdeasCountOf(mapOf("count" to "tres")))
    }

    @Test
    fun aCallableFailureReadsAsTheCapAMissingServiceAClosedDayOrAFailure() {
        assertEquals(IdeasFailure.CAP, ideasFailureOf("RESOURCE_EXHAUSTED"))
        assertEquals(IdeasFailure.MISSING, ideasFailureOf("NOT_FOUND"))
        assertEquals(IdeasFailure.MISSING, ideasFailureOf("UNIMPLEMENTED"))
        assertEquals(IdeasFailure.MISSING, ideasFailureOf("PERMISSION_DENIED"))
        assertEquals(IdeasFailure.MISSING, ideasFailureOf("UNAUTHENTICATED"))
        assertEquals(IdeasFailure.CLOSED, ideasFailureOf("FAILED_PRECONDITION"))
        assertEquals(IdeasFailure.FAILED, ideasFailureOf("UNAVAILABLE"))
        assertEquals(IdeasFailure.FAILED, ideasFailureOf("DEADLINE_EXCEEDED"))
    }

    @Test
    fun aDeniedReadOfTheIdeasMeansTheyAreNotThereYet() {
        assertEquals(IdeasFailure.MISSING, listenFailureOf("PERMISSION_DENIED"))
        assertEquals(IdeasFailure.FAILED, listenFailureOf("UNAVAILABLE"))
    }

    @Test
    fun theWrittenMessageListIsTheQuickMessagesAndTheOthersAreIdeas() {
        assertEquals("MENSAJES RÁPIDOS", ideasHeading(SurpriseType.MESSAGE))
        assertEquals("IDEAS", ideasHeading(SurpriseType.VOUCHER))
        assertEquals("IDEAS", ideasHeading(SurpriseType.PHOTO))
    }
}
