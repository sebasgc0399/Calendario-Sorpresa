package com.calendariosorpresas.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The days the evening reminder counts as already filled: only those whose
 * surprise is complete, by the app's rule (Surprise.isFilled). A day the
 * roulette only drew still needs its builder.
 */
class FilledDaysTest {
    @Test
    fun onlyADayWhoseSurpriseIsCompleteCountsAsFilled() {
        val stored = mapOf(
            "01" to mapOf("type" to "message", "body" to "Te quiero"),
            // Drawn by the roulette, nothing inside yet.
            "02" to mapOf("type" to "photo"),
            "03" to mapOf("type" to "message", "body" to "  "),
            "04" to mapOf("type" to "photo", "photos" to listOf("calendars/c/surprises/04/1.jpg")),
            "05" to mapOf("type" to "audio"),
            // No type the app knows.
            "06" to mapOf("body" to "Sin tipo"),
            "07" to null,
        )
        assertEquals(setOf("01", "04"), filledDayIds(stored))
    }
}
