package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The buttons that get photos and videos: which ones show, their words, and
 * how they sit side by side (boards Armar-Fotos and Abrir-Reto).
 */
class MediaSourcesTest {
    @Test
    fun eachDayGetsItsButtonsInTheBoardsOrder() {
        assertEquals(listOf(VisualSource.Gallery, VisualSource.Photo), visualSources(setOf(MediaKind.PHOTO)))
        assertEquals(listOf(VisualSource.Gallery, VisualSource.Video), visualSources(setOf(MediaKind.VIDEO)))
        // The proof: the gallery, a photo or a video (board Abrir-Reto).
        assertEquals(
            listOf(VisualSource.Gallery, VisualSource.Photo, VisualSource.Video),
            visualSources(setOf(MediaKind.VIDEO, MediaKind.PHOTO)),
        )
        // The audio day has its own recorder and file button.
        assertEquals(emptyList<VisualSource>(), visualSources(setOf(MediaKind.AUDIO)))
    }

    @Test
    fun theGalleryPicksSeveralPhotosOnlyForPhotosWithRoomForMore() {
        assertTrue(galleryPicksMany(setOf(MediaKind.PHOTO), maxPhotos = 15))
        assertTrue(galleryPicksMany(setOf(MediaKind.PHOTO), maxPhotos = 2))
        // Room for one photo: the single picker.
        assertFalse(galleryPicksMany(setOf(MediaKind.PHOTO), maxPhotos = 1))
        // A video, or a proof that is a photo or a video, is one file.
        assertFalse(galleryPicksMany(setOf(MediaKind.VIDEO), maxPhotos = 15))
        assertFalse(galleryPicksMany(setOf(MediaKind.PHOTO, MediaKind.VIDEO), maxPhotos = 15))
    }

    @Test
    fun theButtonsKeepTheirWords() {
        assertEquals("Elegir fotos de la galería", visualSourceLabel(VisualSource.Gallery, manyPhotos = true))
        assertEquals("Elegir de la galería", visualSourceLabel(VisualSource.Gallery, manyPhotos = false))
        assertEquals("Tomar una foto", visualSourceLabel(VisualSource.Photo, manyPhotos = false))
        assertEquals("Grabar un vídeo", visualSourceLabel(VisualSource.Video, manyPhotos = false))
    }

    @Test
    fun theBoardsButtonsSitSideBySideOnAPhone() {
        // The boards' 372 dp between their margins, and a 360 dp phone's 320.
        for (width in listOf(372f, 320f)) {
            assertEquals(SourceLayout(columns = 2, tiles = false), sourceLayout(SourceStyle.Inline, count = 2, widthDp = width, fontScale = 1f))
            assertEquals(SourceLayout(columns = 3, tiles = true), sourceLayout(SourceStyle.Tiles, count = 3, widthDp = width, fontScale = 1f))
        }
    }

    @Test
    fun atTwiceTheFontTheButtonsStackWithTheIconBesideTheLabel() {
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Inline, count = 2, widthDp = 372f, fontScale = 2f))
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Tiles, count = 3, widthDp = 372f, fontScale = 2f))
    }

    @Test
    fun aLargerFontStacksTheButtonsOnANarrowPhoneFirst() {
        // At 130 %, the board's width still holds them side by side; a 360 dp phone does not.
        assertEquals(2, sourceLayout(SourceStyle.Inline, count = 2, widthDp = 372f, fontScale = 1.3f).columns)
        assertEquals(1, sourceLayout(SourceStyle.Inline, count = 2, widthDp = 320f, fontScale = 1.3f).columns)
        assertEquals(3, sourceLayout(SourceStyle.Tiles, count = 3, widthDp = 372f, fontScale = 1.3f).columns)
        assertEquals(1, sourceLayout(SourceStyle.Tiles, count = 3, widthDp = 320f, fontScale = 1.3f).columns)
        // At 115 % the tiles still fit a 360 dp phone; the side-by-side buttons no longer do.
        assertEquals(3, sourceLayout(SourceStyle.Tiles, count = 3, widthDp = 320f, fontScale = 1.15f).columns)
        assertEquals(1, sourceLayout(SourceStyle.Inline, count = 2, widthDp = 320f, fontScale = 1.15f).columns)
    }

    @Test
    fun aWideScreenNeverMakesMoreColumnsThanButtons() {
        assertEquals(SourceLayout(columns = 2, tiles = false), sourceLayout(SourceStyle.Inline, count = 2, widthDp = 800f, fontScale = 1f))
        assertEquals(SourceLayout(columns = 3, tiles = true), sourceLayout(SourceStyle.Tiles, count = 3, widthDp = 800f, fontScale = 1f))
    }

    @Test
    fun aSingleButtonOrNoneTakesTheWholeWidth() {
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Tiles, count = 1, widthDp = 372f, fontScale = 1f))
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Inline, count = 0, widthDp = 372f, fontScale = 1f))
    }
}
