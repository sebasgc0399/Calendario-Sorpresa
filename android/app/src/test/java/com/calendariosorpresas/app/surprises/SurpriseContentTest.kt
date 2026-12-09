package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The type line at the top of a filled surprise: the album keeps it, as it
 * did before; the full-screen day shows the type in its header instead.
 */
class SurpriseContentTest {
    @Test
    fun theAlbumKeepsItsTypeLine() {
        assertEquals("Vale", contentTypeLabel(SurpriseType.VOUCHER, showsType = true))
        assertEquals("Foto", contentTypeLabel(SurpriseType.PHOTO, showsType = true))
        assertNull(contentTypeLabel(null, showsType = true))
    }

    @Test
    fun theDayViewLeavesTheTypeToItsHeader() {
        assertNull(contentTypeLabel(SurpriseType.VOUCHER, showsType = false))
    }
}
