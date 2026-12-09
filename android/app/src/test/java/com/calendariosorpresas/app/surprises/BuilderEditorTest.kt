package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * The builder's editor (boards Armar-Especial, Armar-Mensaje, Armar-Fotos,
 * Armar-Vale and Armar-Visto): when a surprise can be saved, the lines it
 * writes, and the photo album's fill bar.
 */
class BuilderEditorTest {
    private val bogota = ZoneId.of("America/Bogota")

    @Test
    fun aWrittenSurpriseNeedsItsTextAndAFileSurpriseDoesNot() {
        assertFalse(canSaveSurprise(SurpriseType.MESSAGE, body = "  ", hasDeadline = false))
        assertTrue(canSaveSurprise(SurpriseType.MESSAGE, body = "Hola", hasDeadline = false))
        assertTrue(canSaveSurprise(SurpriseType.PHOTO, body = "", hasDeadline = false))
        assertTrue(canSaveSurprise(SurpriseType.AUDIO, body = "", hasDeadline = false))
    }

    @Test
    fun aVoucherAndAChallengeNeedTheirDateAndTheirText() {
        assertFalse(canSaveSurprise(SurpriseType.VOUCHER, body = "Una cena", hasDeadline = false))
        assertFalse(canSaveSurprise(SurpriseType.CHALLENGE, body = "", hasDeadline = true))
        assertTrue(canSaveSurprise(SurpriseType.VOUCHER, body = "Una cena", hasDeadline = true))
        assertTrue(canSaveSurprise(SurpriseType.CHALLENGE, body = "Correr 5 km", hasDeadline = true))
    }

    @Test
    fun anEmptyMessageSaysWhyItCannotBeSaved() {
        assertEquals("Sin mensaje no se puede guardar.", saveHint(SurpriseType.MESSAGE, body = " "))
        assertNull(saveHint(SurpriseType.MESSAGE, body = "Hola"))
        assertNull(saveHint(SurpriseType.PHOTO, body = ""))
    }

    @Test
    fun theSpecialDayNamesItsDay() {
        assertEquals("El 24 es un día especial: tú eliges el tipo de sorpresa.", specialDayPrompt(24))
    }

    @Test
    fun theSeenLineKeepsItsThreeWordings() {
        assertEquals("Todavía no lo ha visto.", seenLine(null, bogota))
        assertEquals("Ya lo vio.", seenLine(DayOpen(seenAt = null), bogota))
        assertEquals(
            "Lo vio el 3 de diciembre a las 07:48.",
            seenLine(DayOpen(seenAt = Instant.parse("2026-12-03T12:48:00Z")), bogota),
        )
    }

    @Test
    fun theFillBarHasASlotPerPhotoAndTheOneGoingUpFillsWithItsProgress() {
        val fills = photoSlotFills(count = 4, max = 15, uploading = 0.64f)
        assertEquals(15, fills.size)
        assertEquals(listOf(1f, 1f, 1f, 1f, 0.64f), fills.take(5))
        assertTrue(fills.drop(5).all { it == 0f })
    }

    @Test
    fun theFillBarIsFullWithEveryPhotoAndIgnoresAnUploadWithoutRoom() {
        assertEquals(List(15) { 1f }, photoSlotFills(count = 15, max = 15, uploading = 0.5f))
        assertEquals(List(3) { 0f }, photoSlotFills(count = 0, max = 3, uploading = null))
    }
}
