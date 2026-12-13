package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The opened day's photo and video looks (boards Abrir-Fotos, Abrir-Video). */
class MediaViewsTest {
    @Test
    fun thePrintSaysWhichPhotoItIs() {
        // The board's «Foto 2 de 6», on the second of six.
        assertEquals("Foto 2 de 6", photoCounter(page = 1, count = 6))
        assertEquals("Foto 1 de 15", photoCounter(page = 0, count = 15))
        // A single photo needs no counter.
        assertNull(photoCounter(page = 0, count = 1))
    }

    @Test
    fun theSwipeHintShowsWhileAnotherPhotoFollows() {
        assertEquals("desliza →", swipeHint(page = 1, count = 6))
        assertEquals("desliza →", swipeHint(page = 0, count = 2))
        // On the last photo, or the only one, there is nothing more to the right.
        assertNull(swipeHint(page = 5, count = 6))
        assertNull(swipeHint(page = 0, count = 1))
    }

    @Test
    fun theVideoChipShowsTheLengthUntilItPlaysThenThePosition() {
        // The board's «1:24» before playing.
        assertEquals("1:24", videoChip(positionMs = 0, durationMs = 84_000, started = false))
        assertEquals("0:12 / 1:24", videoChip(positionMs = 12_000, durationMs = 84_000, started = true))
        // Until the file says how long it is, only the position once it plays, and nothing before.
        assertNull(videoChip(positionMs = 0, durationMs = -9_223_372_036_854_775_807L, started = false))
        assertEquals("0:03", videoChip(positionMs = 3_000, durationMs = 0, started = true))
    }

    @Test
    fun theFilmControlsStayWhileTheyAreNeeded() {
        // Paused, or with the slider held, the controls show.
        assertTrue(filmControlsShown(showsPlay = true, tapped = false, dragging = false, touchExploring = false))
        assertTrue(filmControlsShown(showsPlay = false, tapped = false, dragging = true, touchExploring = false))
        // While it plays, only after a tap; with TalkBack exploring by touch, always.
        assertFalse(filmControlsShown(showsPlay = false, tapped = false, dragging = false, touchExploring = false))
        assertTrue(filmControlsShown(showsPlay = false, tapped = true, dragging = false, touchExploring = false))
        assertTrue(filmControlsShown(showsPlay = false, tapped = false, dragging = false, touchExploring = true))
    }

    @Test
    fun aTapOnThePictureIsOfferedOnlyWhenItChangesWhatShows() {
        assertEquals("Mostrar los controles", filmTapLabel(showsPlay = false, tapped = false, dragging = false, touchExploring = false))
        assertEquals("Ocultar los controles", filmTapLabel(showsPlay = false, tapped = true, dragging = false, touchExploring = false))
        // Paused, with the slider held or with TalkBack, the controls stay whatever a tap does: no tap is offered.
        assertNull(filmTapLabel(showsPlay = true, tapped = true, dragging = false, touchExploring = false))
        assertNull(filmTapLabel(showsPlay = true, tapped = false, dragging = false, touchExploring = false))
        assertNull(filmTapLabel(showsPlay = false, tapped = true, dragging = true, touchExploring = false))
        assertNull(filmTapLabel(showsPlay = false, tapped = false, dragging = false, touchExploring = true))
    }
}
