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

    // Inline, a button needs its label on one line plus 60 dp: 1 dp lines, 16 dp padding, the 18 dp icon and its 8 dp gap.
    // Two buttons on 372 dp share (372 - 10) / 2 = 181 dp each.

    @Test
    fun inlineButtonsSitSideBySideWhenEveryLabelFitsOnOneLine() {
        assertEquals(SourceLayout(columns = 2, tiles = false), sourceLayout(SourceStyle.Inline, listOf(121f, 100f), widthDp = 372f))
    }

    @Test
    fun inlineButtonsStackWhenOneLabelWouldWrap() {
        // 122 + 60 = 182 is one more than the 181 each button gets: its label would wrap, so both stack (UX rule 6).
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Inline, listOf(122f, 40f), widthDp = 372f))
    }

    // A tile needs its longest word plus 14 dp (1 dp lines, 6 dp padding); three on 372 dp share (372 - 20) / 3 = 117.3 dp.

    @Test
    fun tilesSitSideBySideWhenEveryLongestWordFits() {
        assertEquals(SourceLayout(columns = 3, tiles = true), sourceLayout(SourceStyle.Tiles, listOf(103f, 60f, 70f), widthDp = 372f))
    }

    @Test
    fun tilesStackAsInlineButtonsWhenAWordWouldBreak() {
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Tiles, listOf(104f, 60f, 70f), widthDp = 372f))
    }

    @Test
    fun aTilesLabelGetsItsShareLessTheTilesFixedParts() {
        assertEquals(103.33f, tileLabelWidthDp(count = 3, widthDp = 372f), 0.01f)
    }

    @Test
    fun tilesStayWhileEveryLabelTakesAtMostTwoLines() {
        val layout = sourceLayout(SourceStyle.Tiles, listOf(60f, 60f, 60f), widthDp = 372f, tileLineCounts = listOf(2, 2, 1))
        assertEquals(SourceLayout(columns = 3, tiles = true), layout)
    }

    @Test
    fun tilesStackAsInlineButtonsWhenALabelNeedsThreeLines() {
        val layout = sourceLayout(SourceStyle.Tiles, listOf(60f, 60f, 60f), widthDp = 372f, tileLineCounts = listOf(2, 3, 1))
        assertEquals(SourceLayout(columns = 1, tiles = false), layout)
    }

    @Test
    fun aWideScreenNeverMakesMoreColumnsThanButtons() {
        assertEquals(SourceLayout(columns = 2, tiles = false), sourceLayout(SourceStyle.Inline, listOf(150f, 150f), widthDp = 800f))
        assertEquals(SourceLayout(columns = 3, tiles = true), sourceLayout(SourceStyle.Tiles, listOf(90f, 90f, 90f), widthDp = 800f))
    }

    @Test
    fun aSingleButtonOrNoneTakesTheWholeWidth() {
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Tiles, listOf(50f), widthDp = 372f))
        assertEquals(SourceLayout(columns = 1, tiles = false), sourceLayout(SourceStyle.Inline, emptyList(), widthDp = 372f))
    }

    @Test
    fun aTilesLabelIsMeasuredByItsLongestWordAndAnInlineLabelWhole() {
        assertEquals(listOf("Elegir", "de", "la", "galería"), sourceLabelPieces(SourceStyle.Tiles, "Elegir de la galería"))
        assertEquals(listOf("Elegir de la galería"), sourceLabelPieces(SourceStyle.Inline, "Elegir de la galería"))
    }
}
