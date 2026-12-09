package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Test

/** The type's name as the day screen writes it, shared by the builder's day and the opened day. */
class SurpriseTypeGlyphTest {
    @Test
    fun eachTypeKeepsItsDayName() {
        assertEquals(
            mapOf(
                SurpriseType.MESSAGE to "Un mensaje",
                SurpriseType.PHOTO to "Fotos",
                SurpriseType.VIDEO to "Un vídeo",
                SurpriseType.VOUCHER to "Un vale",
                SurpriseType.AUDIO to "Un audio",
                SurpriseType.CHALLENGE to "Un reto",
            ),
            SurpriseType.entries.associateWith { it.dayName },
        )
    }
}
