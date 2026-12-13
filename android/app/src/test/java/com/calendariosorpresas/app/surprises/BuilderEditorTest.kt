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
        assertEquals("Sin mensaje no se puede guardar.", saveHint(SurpriseType.MESSAGE, body = " ", hasDeadline = false, dayNumber = 13, stored = false))
        assertEquals("Sin mensaje no se puede guardar.", saveHint(SurpriseType.MESSAGE, body = "", hasDeadline = false, dayNumber = 13, stored = true))
    }

    @Test
    fun aVoucherOrAChallengeSaysWhatItLacksTheTextFirstThenTheDate() {
        // The user's wording («Sí, hazlo con esas frases»), one line, in the form's order.
        val voucherText = "Sin decir para qué es el vale no se puede guardar."
        assertEquals(voucherText, saveHint(SurpriseType.VOUCHER, body = " ", hasDeadline = false, dayNumber = 13, stored = false))
        assertEquals(voucherText, saveHint(SurpriseType.VOUCHER, body = "", hasDeadline = true, dayNumber = 13, stored = true))
        assertEquals(
            "Sin fecha de vencimiento no se puede guardar.",
            saveHint(SurpriseType.VOUCHER, body = "Una cena", hasDeadline = false, dayNumber = 13, stored = false),
        )
        val challengeText = "Sin decir cuál es el reto no se puede guardar."
        assertEquals(challengeText, saveHint(SurpriseType.CHALLENGE, body = "", hasDeadline = false, dayNumber = 13, stored = false))
        assertEquals(challengeText, saveHint(SurpriseType.CHALLENGE, body = "", hasDeadline = true, dayNumber = 13, stored = true))
        assertEquals(
            "Sin plazo no se puede guardar.",
            saveHint(SurpriseType.CHALLENGE, body = "Correr 5 km", hasDeadline = false, dayNumber = 13, stored = true),
        )
    }

    @Test
    fun whenGuardarIsOffForWhatIsWrittenTheLineSaysWhy() {
        for (type in listOf(SurpriseType.MESSAGE, SurpriseType.VOUCHER, SurpriseType.CHALLENGE)) {
            for (body in listOf("", "Algo")) {
                for (hasDeadline in listOf(false, true)) {
                    val hint = saveHint(type, body, hasDeadline, dayNumber = 13, stored = true)
                    val saysWhy = hint?.endsWith("no se puede guardar.") == true
                    assertEquals("$type, «$body», $hasDeadline", !canSaveSurprise(type, body, hasDeadline), saysWhy)
                }
            }
        }
    }

    @Test
    fun aDayThatStillHoldsNothingSaysItWillBeLeftEmpty() {
        // The board's «…y te suma una X.» is left out: a grace month costs none (the user: «Sí, déjala así»).
        val empty = "Si el 13 llega sin sorpresa, el día queda vacío."
        assertEquals(empty, saveHint(SurpriseType.MESSAGE, body = "Hola", hasDeadline = false, dayNumber = 13, stored = false))
        assertEquals(empty, saveHint(SurpriseType.PHOTO, body = "", hasDeadline = false, dayNumber = 13, stored = false))
        assertEquals(empty, saveHint(SurpriseType.VOUCHER, body = "Una cena", hasDeadline = true, dayNumber = 13, stored = false))
        assertEquals(empty, saveHint(SurpriseType.CHALLENGE, body = "Correr 5 km", hasDeadline = true, dayNumber = 13, stored = false))
        assertEquals(
            "Si el 1 llega sin sorpresa, el día queda vacío.",
            saveHint(SurpriseType.AUDIO, body = "", hasDeadline = false, dayNumber = 1, stored = false),
        )
    }

    @Test
    fun aDayAlreadyFilledSaysNothingUnderGuardar() {
        assertNull(saveHint(SurpriseType.MESSAGE, body = "Hola", hasDeadline = false, dayNumber = 13, stored = true))
        assertNull(saveHint(SurpriseType.PHOTO, body = "", hasDeadline = false, dayNumber = 13, stored = true))
        assertNull(saveHint(SurpriseType.VOUCHER, body = "Una cena", hasDeadline = true, dayNumber = 13, stored = true))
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

    @Test
    fun takingAPhotoOutKeepsTheBuilderBusyAsAnUploadDoes() {
        // The other ✕ and the upload buttons wait until the list is back (removeEnabled and enabled are !isBusy).
        assertTrue(MediaWork.Removing.isBusy)
        assertTrue(MediaWork.Preparing(null).isBusy)
        assertTrue(MediaWork.Uploading(0.5f).isBusy)
        assertFalse(MediaWork.Idle.isBusy)
        assertFalse(MediaWork.Done.isBusy)
        assertFalse(MediaWork.Failed("No se pudo quitar la foto. Inténtalo de nuevo.").isBusy)
    }

    @Test
    fun onlyAPhotoGoingUpHasItsSlotAndARemovalShowsNone() {
        assertEquals(PhotoUpload(2, 3, null), photoUploadSlot(2 to 3, MediaWork.Preparing(null)))
        // A photo's preparation has no upload progress to show yet.
        assertEquals(PhotoUpload(2, 3, null), photoUploadSlot(2 to 3, MediaWork.Preparing(0.5f)))
        assertEquals(PhotoUpload(2, 3, 0.64f), photoUploadSlot(2 to 3, MediaWork.Uploading(0.64f)))
        // A removal adds no words: no slot, so no «No cierres esta ventana…» either, which comes with it.
        assertNull(photoUploadSlot(null, MediaWork.Removing))
        assertNull(photoUploadSlot(2 to 3, MediaWork.Removing))
        // Nothing going up, nothing in the slot.
        assertNull(photoUploadSlot(null, MediaWork.Uploading(0.5f)))
        assertNull(photoUploadSlot(1 to 1, MediaWork.Idle))
        assertNull(photoUploadSlot(1 to 1, MediaWork.Done))
        assertNull(photoUploadSlot(1 to 1, MediaWork.Failed("No se aceptó la foto. Prueba con otra.")))
    }
}
