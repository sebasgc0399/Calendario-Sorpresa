package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.storedSurpriseType
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The type and fill state of a month's days, read from each day's surprise:
 * the album's glyphs and «Lo que guardó …», the calendar's seen days and the
 * builder's «Por llenar», «Sorteado» and «Lleno». A day whose surprise cannot
 * be read is simply left out; it never fails the month.
 */
class DayTypesTest {
    private val ignoreFailures: (String, Exception) -> Unit = { _, _ -> }

    private fun drawn(type: String): Map<String, Any?> = mapOf("type" to type)

    @Test
    fun aStoredTypeReadsAsItsType() {
        SurpriseType.entries.forEach { assertEquals(it, storedSurpriseType(it.id)) }
    }

    @Test
    fun aMissingUnknownOrNonTextTypeReadsAsNone() {
        assertNull(storedSurpriseType(null))
        assertNull(storedSurpriseType("letter"))
        assertNull(storedSurpriseType("MESSAGE"))
        assertNull(storedSurpriseType(1L))
        assertNull(storedSurpriseType(true))
    }

    @Test
    fun eachDayGetsItsStoredTypeAndWhetherItIsFilled() = runBlocking {
        val stored = mapOf(
            "01" to mapOf("type" to "message", "body" to "Te quiero"),
            "02" to drawn("photo"),
            "08" to drawn("challenge"),
        )
        val reading = readDayFills(stored.keys, maxConcurrent = 4, onFailure = ignoreFailures) { stored[it] }
        assertEquals(
            mapOf(
                "01" to DayFill(SurpriseType.MESSAGE, filled = true),
                "02" to DayFill(SurpriseType.PHOTO, filled = false),
                "08" to DayFill(SurpriseType.CHALLENGE, filled = false),
            ),
            reading.fills,
        )
        assertTrue(reading.complete)
    }

    @Test
    fun aDayWhoseReadFailsOrHoldsNoKnownTypeIsLeftOut() = runBlocking {
        val failed = mutableListOf<String>()
        val reading = readDayFills(
            listOf("01", "02", "03", "04"),
            maxConcurrent = 4,
            onFailure = { dayId, _ -> failed += dayId },
        ) { dayId ->
            when (dayId) {
                // Denied by the rules, or no connection.
                "01" -> throw IllegalStateException("PERMISSION_DENIED")
                // No surprise stored.
                "02" -> null
                "03" -> drawn("letter")
                else -> drawn("voucher")
            }
        }
        assertEquals(mapOf("04" to DayFill(SurpriseType.VOUCHER, filled = false)), reading.fills)
        assertEquals(listOf("01"), failed)
        // A day it could not read makes the reading partial; one with no surprise does not.
        assertFalse(reading.complete)
    }

    @Test
    fun aReadingWithNoFailedReadIsCompleteEvenWithDaysLeftOut() = runBlocking {
        val reading = readDayFills(listOf("01", "02"), maxConcurrent = 4, onFailure = ignoreFailures) { dayId ->
            if (dayId == "01") null else drawn("letter")
        }
        assertTrue(reading.fills.isEmpty())
        assertTrue(reading.complete)
    }

    @Test
    fun aDayAskedForTwiceIsReadOnce() = runBlocking {
        val reads = mutableListOf<String>()
        val reading = readDayFills(listOf("01", "02", "01"), maxConcurrent = 4, onFailure = ignoreFailures) { dayId ->
            reads += dayId
            drawn("audio")
        }
        assertEquals(listOf("01", "02"), reads.sorted())
        assertEquals(setOf("01", "02"), reading.fills.keys)
    }

    @Test
    fun readsRunConcurrentlyButNeverMoreThanTheLimitAtOnce() = runBlocking {
        var running = 0
        var most = 0
        val ids = (1..20).map(::dayId)
        val reading = readDayFills(ids, maxConcurrent = 4, onFailure = ignoreFailures) {
            running++
            most = maxOf(most, running)
            delay(5)
            running--
            drawn("message")
        }
        assertEquals(4, most)
        assertEquals(ids.toSet(), reading.fills.keys)
    }

    @Test
    fun noDayMeansNoRead() = runBlocking {
        var reads = 0
        val reading = readDayFills(emptyList(), maxConcurrent = 4, onFailure = ignoreFailures) { reads++; drawn("message") }
        assertTrue(reading.fills.isEmpty())
        assertTrue(reading.complete)
        assertEquals(0, reads)
    }
}
