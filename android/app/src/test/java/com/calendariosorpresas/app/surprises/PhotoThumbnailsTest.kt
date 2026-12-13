package com.calendariosorpresas.app.surprises

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The builder's photo grid (board Armar-Fotos): its columns, what each slot shows and the upload slot's words. */
class PhotoThumbnailsTest {
    private fun photos(count: Int) = List(count) { ThumbnailSlot.Photo(it) }

    @Test
    fun theGridFitsFourThumbnailsOnAPhone() {
        // The board's 372 dp between its margins, and a 360 dp phone's 320.
        assertEquals(4, thumbnailColumns(widthDp = 372f))
        assertEquals(4, thumbnailColumns(widthDp = 320f))
        // Narrower, three; a landscape phone takes more of them in a row.
        assertEquals(3, thumbnailColumns(widthDp = 280f))
        assertEquals(10, thumbnailColumns(widthDp = 875f))
        // Never fewer than two, however narrow.
        assertEquals(2, thumbnailColumns(widthDp = 100f))
    }

    @Test
    fun theUploadingPhotoTakesTheNextSlotAndDashedSlotsCloseTheRow() {
        // The board: four photos, the fifth going up, three dashed slots to the end of the row.
        assertEquals(
            photos(4) + ThumbnailSlot.Upload + listOf(ThumbnailSlot.Room(0), ThumbnailSlot.Room(1), ThumbnailSlot.Room(2)),
            thumbnailSlots(photos = 4, uploading = true, columns = 4, max = 15),
        )
        // Without an upload, the row of photos is closed by dashed slots.
        assertEquals(
            photos(5) + listOf(ThumbnailSlot.Room(0), ThumbnailSlot.Room(1), ThumbnailSlot.Room(2)),
            thumbnailSlots(photos = 5, uploading = false, columns = 4, max = 15),
        )
    }

    @Test
    fun aFullRowWithRoomLeftShowsARowOfDashedSlots() {
        // An empty album shows where its photos go; so does a full row while more fit.
        assertEquals(List(4) { ThumbnailSlot.Room(it) }, thumbnailSlots(photos = 0, uploading = false, columns = 4, max = 15))
        assertEquals(photos(8) + List(4) { ThumbnailSlot.Room(it) }, thumbnailSlots(photos = 8, uploading = false, columns = 4, max = 15))
    }

    @Test
    fun dashedSlotsNeverPassTheLimit() {
        // 13 photos: the row has room for three more, the limit for two.
        assertEquals(photos(13) + listOf(ThumbnailSlot.Room(0), ThumbnailSlot.Room(1)), thumbnailSlots(photos = 13, uploading = false, columns = 4, max = 15))
        // The 15th going up fills the album.
        assertEquals(photos(14) + ThumbnailSlot.Upload, thumbnailSlots(photos = 14, uploading = true, columns = 4, max = 15))
        assertEquals(photos(15), thumbnailSlots(photos = 15, uploading = false, columns = 4, max = 15))
        // No slot for an upload past the limit.
        assertEquals(photos(15), thumbnailSlots(photos = 15, uploading = true, columns = 4, max = 15))
    }

    @Test
    fun anEmptyGridIsNoListToTalkBack() {
        // With nothing in it, only the dashed slots, which are drawing: no named list to stop on.
        assertFalse(thumbnailListNamed(items = 0))
        // A photo, or the upload speaking in its slot, makes it the board's named list.
        assertTrue(thumbnailListNamed(items = 1))
        assertTrue(thumbnailListNamed(items = 15))
    }

    @Test
    fun theDashedSlotsFadeAway() {
        // The board's three: 0.45, 0.3 and 0.18; any further ones fainter still.
        assertEquals(listOf(0.45f, 0.3f, 0.18f, 0.1f, 0.1f), List(5) { roomAlpha(it) })
    }

    @Test
    fun theUploadSlotSaysWhichPhotoAndHowFar() {
        // The board's «Foto 2 de 3» and «Subiendo: 64 %», with a space that keeps «%» beside its number.
        assertEquals(listOf("Foto 2 de 3", "Subiendo: 64 %"), uploadSlotLines(PhotoUpload(number = 2, total = 3, progress = 0.64f)))
        // A single photo needs no count; before it uploads, it is being prepared.
        assertEquals(listOf("Preparando el archivo…"), uploadSlotLines(PhotoUpload(number = 1, total = 1, progress = null)))
        assertEquals(listOf("Foto 1 de 2", "Subiendo: 0 %"), uploadSlotLines(PhotoUpload(number = 1, total = 2, progress = 0f)))
    }

    /**
     * A stand-in for the text measurer: every character [char] wide, every row
     * [row] high; the count line's characters [countChar] wide.
     */
    private fun monospace(char: Int, row: Int, countChar: Int = char): (String, Boolean) -> IntSize = { text, progress ->
        val rows = text.split('\n')
        IntSize(rows.maxOf { it.length } * if (progress) char else countChar, rows.size * row)
    }

    // The owner's phone (≈384 dp, four columns): a 78 dp cell, 62 by 58 inside its frame and padding.
    private val cellWidth = 62
    private val cellHeight = 58
    private val gap = 4

    // Roboto 11 sp on 13 sp lines, roughly, at 100 %, 120 % and 200 % (Android 14's nonlinear table).
    private val at100 = monospace(char = 5, row = 13)
    private val at120 = monospace(char = 6, row = 16)
    private val at200 = monospace(char = 10, row = 25)

    private val batchLines = listOf("Foto 2 de 3", "Subiendo: 64 %")

    @Test
    fun atTheUsualFontTheWordsSitInTheCellWrappedOnlyAtTheirSpaces() {
        // «Subiendo: 64 %» is wider than the cell: it wraps at its space; the no-break space keeps «64 %» whole.
        assertEquals(listOf("Foto 2 de 3", "Subiendo:\n64 %"), uploadSlotRows(batchLines, cellWidth, cellHeight, gap, at100))
        assertEquals(listOf("Foto 2 de 3", "Subiendo:\n64 %"), uploadWordsInCell(PhotoUpload(2, 3, 0.64f), cellWidth, cellHeight, gap, at100))
        // The count is measured in its own, heavier weight.
        val heavierCount = monospace(char = 5, row = 13, countChar = 6)
        assertEquals(listOf("Foto 2 de\n3", "Subiendo:\n64 %"), uploadSlotRows(batchLines, cellWidth, cellHeight, gap, heavierCount))
    }

    @Test
    fun aWordThatWouldBreakSendsTheWordsUnderTheGrid() {
        // At 200 % «Subiendo:» alone is wider than the cell.
        assertNull(uploadSlotRows(batchLines, cellWidth, cellHeight, gap, at200))
        assertNull(uploadWordsInCell(PhotoUpload(2, 3, 0.64f), cellWidth, cellHeight, gap, at200))
        // So is «Preparando».
        assertNull(uploadSlotRows(listOf("Foto 2 de 3", "Preparando el archivo…"), cellWidth, cellHeight, gap, at200))
    }

    @Test
    fun aSecondLineThatWouldBeCutSendsTheWordsUnderTheGrid() {
        // At 120 % every word fits, but four rows (16 + 16, 4, 16 + 16) run past the cell's 58.
        assertNull(uploadSlotRows(batchLines, cellWidth, cellHeight, gap, at120))
        assertNull(uploadWordsInCell(PhotoUpload(2, 3, 0.64f), cellWidth, cellHeight, gap, at120))
        // At 100 %, a cell 42 high cuts the second line's last row (13, 4, 13 + 13); 43 holds it.
        assertNull(uploadSlotRows(batchLines, cellWidth, 42, gap, at100))
        assertEquals(listOf("Foto 2 de 3", "Subiendo:\n64 %"), uploadSlotRows(batchLines, cellWidth, 43, gap, at100))
    }

    @Test
    fun aSinglePhotoSaysHowFarOrThatItIsBeingPrepared() {
        assertEquals(listOf("Subiendo:\n64 %"), uploadSlotRows(listOf("Subiendo: 64 %"), cellWidth, cellHeight, gap, at100))
        assertEquals(listOf("Preparando\nel archivo…"), uploadSlotRows(listOf("Preparando el archivo…"), cellWidth, cellHeight, gap, at100))
        assertEquals(listOf("Subiendo:\n64 %"), uploadWordsInCell(PhotoUpload(1, 1, 0.64f), cellWidth, cellHeight, gap, at100))
        assertEquals(listOf("Preparando\nel archivo…"), uploadWordsInCell(PhotoUpload(1, 1, null), cellWidth, cellHeight, gap, at100))
        // At 200 % neither fits: «Subiendo:» and «Preparando» would break.
        assertNull(uploadWordsInCell(PhotoUpload(1, 1, 0.64f), cellWidth, cellHeight, gap, at200))
        assertNull(uploadWordsInCell(PhotoUpload(1, 1, null), cellWidth, cellHeight, gap, at200))
    }

    @Test
    fun aBatchDecidesOnceByTheWidestWordsItCanShow() {
        // «Foto 2 de 12» takes one row, but «Foto 12 de 12» takes two and runs past a cell 50 high:
        // the whole batch says it under the grid, so the words don't jump there at its 10th photo.
        val twelve = listOf("Foto 2 de 12", "Subiendo: 64 %")
        assertEquals(listOf("Foto 2 de 12", "Subiendo:\n64 %"), uploadSlotRows(twelve, cellWidth, 50, gap, at100))
        assertNull(uploadWordsInCell(PhotoUpload(2, 12, 0.64f), cellWidth, 50, gap, at100))
        // In a cell 48 wide «Subiendo:» fits and «Preparando» doesn't: rather than move back and forth
        // as each photo is prepared and then uploaded, the words stay under the grid.
        assertEquals(listOf("Subiendo:\n64 %"), uploadSlotRows(listOf("Subiendo: 64 %"), 48, cellHeight, gap, at100))
        assertNull(uploadWordsInCell(PhotoUpload(1, 1, 0.64f), 48, cellHeight, gap, at100))
    }
}
