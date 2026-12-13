package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The builder's photo album in the UX audit batch (K1–K12, unit A4): the ✕ asks before it removes (S5). */
class AuditDayPhotoTest {
    @Test
    fun `a photo's cross asks before it removes, unless a change to the list is under way`() {
        assertEquals("fotos/1.jpg", photoToConfirm("fotos/1.jpg", busy = false))
        assertNull(photoToConfirm("fotos/1.jpg", busy = true))
        assertEquals("¿Quitar esta foto?", REMOVE_PHOTO_TITLE)
        assertEquals("Quitar", REMOVE_PHOTO_CONFIRM)
    }
}
