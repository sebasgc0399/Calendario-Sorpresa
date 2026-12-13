package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * What each role's day makes of the one shared read ([DayContent]): the same
 * states the recipient's and the builder's days read one after another before
 * (U1.4, U1.5), now from reads that ran together.
 */
class DayReadStatesTest {

    private val unlockAt = Instant.parse("2026-12-10T05:00:00Z")
    private val beforeMidnight = unlockAt.minusSeconds(3600)
    private val afterMidnight = unlockAt.plusSeconds(3600)
    private val message = Surprise(SurpriseType.MESSAGE, "Hola", "Un mensaje")
    private val drawn = Surprise(SurpriseType.MESSAGE, "", "")
    private val unseen = SeenState.Loaded(null)
    private val seen = SeenState.Loaded(DayOpen(seenAt = null))

    @Test
    fun `the recipient sees a filled surprise, and else the day's state`() {
        assertEquals(
            RecipientState.Ready(message),
            recipientState(DayContent(SurpriseResult.Ready(message), mark = null, seen = unseen)),
        )
        assertEquals(RecipientState.Waiting, recipientState(DayContent(SurpriseResult.Ready(drawn), null, unseen)))
        assertEquals(
            RecipientState.Locked(EmptyMark(grace = false)),
            recipientState(DayContent(SurpriseResult.Ready(drawn), EmptyMark(grace = false), unseen)),
        )
        assertEquals(RecipientState.Locked(null), recipientState(DayContent(SurpriseResult.Locked, null, unseen)))
        assertEquals(
            RecipientState.Locked(EmptyMark(grace = true)),
            recipientState(DayContent(SurpriseResult.Empty, EmptyMark(grace = true), unseen)),
        )
    }

    @Test
    fun `the builder's filled day shows as sent, closed only when unseen past its midnight`() {
        assertEquals(
            BuilderState.Typed(message, seen, closed = false),
            builderState(DayContent(SurpriseResult.Ready(message), null, seen), unlockAt, afterMidnight),
        )
        assertEquals(
            BuilderState.Typed(message, unseen, closed = true),
            builderState(DayContent(SurpriseResult.Ready(message), null, unseen), unlockAt, afterMidnight),
        )
        assertEquals(
            BuilderState.Typed(message, unseen, closed = false),
            builderState(DayContent(SurpriseResult.Ready(message), null, unseen), unlockAt, beforeMidnight),
        )
        // The server's mark wins over a phone clock running late.
        assertEquals(
            BuilderState.Typed(message, SeenState.Error, closed = true),
            builderState(DayContent(SurpriseResult.Ready(message), EmptyMark(grace = false), SeenState.Error), unlockAt, beforeMidnight),
        )
    }

    @Test
    fun `the builder's day keeps its read only while it can no longer change, and nothing changed it here`() {
        assertEquals(true, builderKeepsRead(BuilderState.Typed(message, seen), changed = false))
        assertEquals(true, builderKeepsRead(BuilderState.Typed(message, unseen, closed = true), changed = false))
        assertEquals(true, builderKeepsRead(BuilderState.EmptyForGood(null), changed = false))
        // The editor, the roulette, a failure and a redemption on this phone read afresh next time.
        assertEquals(false, builderKeepsRead(BuilderState.Typed(drawn, unseen), changed = false))
        assertEquals(false, builderKeepsRead(BuilderState.Empty, changed = false))
        assertEquals(false, builderKeepsRead(BuilderState.Error, changed = false))
        assertEquals(false, builderKeepsRead(BuilderState.Typed(message, seen), changed = true))
    }

    @Test
    fun `the builder's unfilled day is the roulette, the editor, or empty for good`() {
        assertEquals(BuilderState.Empty, builderState(DayContent(SurpriseResult.Empty, null, unseen), unlockAt, beforeMidnight))
        assertEquals(
            BuilderState.Empty,
            builderState(DayContent(SurpriseResult.Ready(Surprise(null, "", "")), null, unseen), unlockAt, beforeMidnight),
        )
        assertEquals(
            BuilderState.Typed(drawn, unseen),
            builderState(DayContent(SurpriseResult.Ready(drawn), null, unseen), unlockAt, beforeMidnight),
        )
        assertEquals(
            BuilderState.EmptyForGood(null),
            builderState(DayContent(SurpriseResult.Ready(drawn), null, unseen), unlockAt, afterMidnight),
        )
        assertEquals(
            BuilderState.EmptyForGood(EmptyMark(grace = true)),
            builderState(DayContent(SurpriseResult.Empty, EmptyMark(grace = true), unseen), unlockAt, beforeMidnight),
        )
    }

    @Test
    fun `a day whose needed empty mark couldn't be read shows its error row on either side`() {
        assertEquals(
            RecipientState.Error,
            recipientState(DayContent(SurpriseResult.Ready(drawn), null, unseen, markUnread = true)),
        )
        assertEquals(RecipientState.Error, recipientState(DayContent(SurpriseResult.Locked, null, unseen, markUnread = true)))
        assertEquals(
            BuilderState.Error,
            builderState(DayContent(SurpriseResult.Ready(drawn), null, unseen, markUnread = true), unlockAt, beforeMidnight),
        )
        assertEquals(
            BuilderState.Error,
            builderState(DayContent(SurpriseResult.Empty, null, unseen, markUnread = true), unlockAt, afterMidnight),
        )
    }
}
