package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseMedia
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.storedSurprise
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * A day's fill state from its stored surprise, as the builder's grid shows it:
 * no entry is «Por llenar», a type with no content «Sorteado», a type with its
 * content «Lleno». "Filled" is the app's own rule ([com.calendariosorpresas.app.surprises.Surprise.isFilled]),
 * the one the builder's day uses to trade the editor for the surprise as sent.
 */
class DayTypeFillTest {
    private val file = mapOf("path" to "calendars/c1/surprises/01/a", "contentType" to "video/mp4")

    @Test
    fun eachTypeWithItsContentIsFilled() {
        val stored = mapOf(
            SurpriseType.MESSAGE to mapOf("type" to "message", "body" to "Te quiero"),
            SurpriseType.PHOTO to mapOf("type" to "photo", "photos" to listOf("calendars/c1/surprises/02/a.jpg")),
            SurpriseType.VIDEO to mapOf("type" to "video", "media" to file),
            SurpriseType.VOUCHER to mapOf("type" to "voucher", "body" to "Una cena"),
            SurpriseType.AUDIO to mapOf("type" to "audio", "media" to file + ("contentType" to "audio/mp4")),
            SurpriseType.CHALLENGE to mapOf("type" to "challenge", "body" to "Bailar en la cocina"),
        )
        stored.forEach { (type, data) -> assertEquals(DayFill(type, filled = true), dayFill(data)) }
    }

    @Test
    fun aTypeWithNoContentIsDrawnButNotFilled() {
        SurpriseType.entries.forEach { type ->
            assertEquals(DayFill(type, filled = false), dayFill(mapOf("type" to type.id, "unlockAt" to Timestamp(1_796_000_000, 0))))
        }
        // A blank body, a file without its content type, and no photo are no content either.
        assertEquals(DayFill(SurpriseType.MESSAGE, filled = false), dayFill(mapOf("type" to "message", "body" to "  ")))
        assertEquals(DayFill(SurpriseType.VIDEO, filled = false), dayFill(mapOf("type" to "video", "media" to mapOf("path" to "a"))))
        assertEquals(DayFill(SurpriseType.PHOTO, filled = false), dayFill(mapOf("type" to "photo", "photos" to emptyList<String>())))
    }

    @Test
    fun noEntryOrAnUnknownTypeHasNoFillState() {
        assertNull(dayFill(null))
        assertNull(dayFill(mapOf("body" to "Te quiero")))
        assertNull(dayFill(mapOf("type" to "letter", "body" to "Te quiero")))
    }

    @Test
    fun aSurpriseReadsAsBeforeTheExtraction() {
        val due = Timestamp(1_798_000_000, 500)
        val surprise = storedSurprise(
            mapOf(
                "type" to "challenge",
                "title" to "Reto",
                "body" to "Bailar",
                "redeemedAt" to Timestamp(1_797_000_000, 0),
                "expiresAt" to Timestamp(1_797_500_000, 0),
                "dueAt" to due,
            ),
        )
        assertEquals(SurpriseType.CHALLENGE, surprise.type)
        assertEquals("Reto", surprise.title)
        assertEquals("Bailar", surprise.body)
        assertEquals(Instant.ofEpochSecond(1_797_000_000), surprise.redeemedAt)
        assertEquals(Instant.ofEpochSecond(1_797_500_000), surprise.expiresAt)
        assertEquals(Instant.ofEpochSecond(1_798_000_000, 500), surprise.dueAt)

        // A video keeps its file; a photo surprise saved before `photos` existed names its one photo in `media`.
        assertEquals(SurpriseMedia(file["path"]!!, "video/mp4"), storedSurprise(mapOf("type" to "video", "media" to file)).media)
        val legacyPhoto = storedSurprise(mapOf("type" to "photo", "media" to file))
        assertNull(legacyPhoto.media)
        assertEquals(listOf(file["path"]), legacyPhoto.photos)
    }

    @Test
    fun aStrayFieldReadsAsAbsentInsteadOfThrowing() {
        val surprise = storedSurprise(mapOf("type" to 3L, "title" to 1L, "body" to true, "dueAt" to "mañana"))
        assertNull(surprise.type)
        assertEquals("", surprise.title)
        assertEquals("", surprise.body)
        assertNull(surprise.dueAt)
    }
}
