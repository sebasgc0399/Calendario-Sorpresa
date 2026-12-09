package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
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
}
