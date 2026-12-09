package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Test

/** A saved photo enters the gallery with the content type its file name carries. */
class GallerySaveTest {
    @Test
    fun aPhotoTypeComesFromItsFileName() {
        assertEquals("image/jpeg", photoContentType("calendars/c/surprises/2026-12-01/a1.jpg"))
        assertEquals("image/png", photoContentType("calendars/c/surprises/2026-12-01/test.PNG"))
        assertEquals("image/webp", photoContentType("calendars/c/surprises/2026-12-01/b.webp"))
        // A name the app did not expect still saves, as the JPEG the app uploads.
        assertEquals("image/jpeg", photoContentType("calendars/c/surprises/2026-12-01/noextension"))
    }
}
