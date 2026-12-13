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

    @Test
    fun anAudiosTitleGoesOnTheCassetteLabel() {
        assertEquals("Nuestra canción", playerTitle(SurpriseType.AUDIO, "Nuestra canción"))
        assertNull(wordsTitle(SurpriseType.AUDIO, "Nuestra canción"))
    }

    @Test
    fun aVideosAndAPhotosTitleStayInTheirWords() {
        assertEquals("", playerTitle(SurpriseType.VIDEO, "La playa"))
        assertEquals("La playa", wordsTitle(SurpriseType.VIDEO, "La playa"))
        assertEquals("La playa", wordsTitle(SurpriseType.PHOTO, "La playa"))
    }

    @Test
    fun aBlankTitleShowsNoLine() {
        assertNull(wordsTitle(SurpriseType.VIDEO, "  "))
    }
}
