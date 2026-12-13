package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The album's month flip about the top binding (Video Studio, album/SPEC.md,
 * approved: «Sí, apruébalo así»): where the lifted sheet's bottom edge shows,
 * the shadow under it, and how far a predictive back lifts it. The figures are
 * the spec's, for its 915 dp screen and its camera 3.33 screen heights away.
 */
class AlbumFlipTest {
    private val height = 915f
    private val camera = height * FLIP_CAMERA_FACTOR

    @Test
    fun theBottomEdgeShowsWhereTheSpecProjectsIt() {
        assertEquals(915f, flipEdgeY(0f, height, camera), 0.05f)
        assertEquals(821.4f, flipEdgeY(45f, height, camera), 0.05f)
        assertEquals(618.3f, flipEdgeY(60f, height, camera), 0.05f)
        assertEquals(436.0f, flipEdgeY(70f, height, camera), 0.05f)
        assertEquals(0f, flipEdgeY(90f, height, camera), 0.05f)
    }

    @Test
    fun theShadowIsNoneFlatAndEdgeOnAndPeaksAt45Degrees() {
        assertEquals(0f, flipShadowAlpha(0f), 1e-6f)
        assertEquals(0.12f, flipShadowAlpha(45f), 1e-6f)
        assertEquals(0.077f, flipShadowAlpha(70f), 0.0005f)
        assertEquals(0f, flipShadowAlpha(90f), 1e-6f)
        assertEquals(8f, flipShadowHeightDp(0f), 1e-6f)
        assertEquals(25f, flipShadowHeightDp(45f), 0.05f)
        assertEquals(32f, flipShadowHeightDp(90f), 1e-6f)
    }

    @Test
    fun aPredictiveBackLiftsTheSheetUpTo70DegreesAndNoFurther() {
        assertEquals(0f, backGestureAngle(start = 0f, progress = 0f), 1e-4f)
        assertEquals(35.0f, backGestureAngle(start = 0f, progress = 0.2f), 0.1f)
        assertEquals(61.5f, backGestureAngle(start = 0f, progress = 0.5f), 0.1f)
        assertEquals(70f, backGestureAngle(start = 0f, progress = 1f), 1e-4f)
    }

    @Test
    fun aBackDuringTheOpenStartsFromTheCurrentAngleAndHoldsAbove70() {
        // The open had brought the month down to 40°: the gesture lifts it from there.
        assertEquals(40f, backGestureAngle(start = 40f, progress = 0f), 1e-4f)
        assertEquals(70f, backGestureAngle(start = 40f, progress = 1f), 1e-4f)
        // Above the gesture's range, the sheet holds until the lift.
        assertEquals(80f, backGestureAngle(start = 80f, progress = 0.6f), 1e-4f)
    }

    @Test
    fun theLeaveAimsJustPastEdgeOn() {
        assertEquals(96f, FLIP_LEAVE_TARGET)
        assertEquals(70f, FLIP_BACK_RANGE)
    }
}
