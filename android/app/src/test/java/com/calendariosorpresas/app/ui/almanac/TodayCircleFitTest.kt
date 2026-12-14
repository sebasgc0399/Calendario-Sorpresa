package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * UX 1.1.0, items d and g: «10» crossed today's pencil circle. A circle holds
 * its numeral with at least 6 dp of paper between the glyph and the ink's
 * inner edge at mid-height, on each side.
 */
class TodayCircleFitTest {

    /**
     * How far in from each side the circle's ink reaches around mid-height,
     * as a share of its box's width, read from the asset it is drawn from:
     * the innermost core or graphite point less its half width, as the pen
     * stretches the viewBox over the box.
     */
    private val insets: Pair<Float, Float> = run {
        // Unit tests run from the module's directory (android/app).
        val shape = parsePencilShape(File("src/main/assets/pencil/${PencilAsset.TODAY_CIRCLE.file}.txt").readText())
        val box = shape.viewBox
        val middle = box.center
        fun near(points: List<androidx.compose.ui.geometry.Offset>) =
            points.filter { kotlin.math.abs(it.y - middle.y) <= box.height * 0.12f }
        val core = shape.strokes.flatMap { near(it.main) }
        val edges = shape.strokes.flatMap { stroke -> stroke.graphite.flatMap { near(it) } }
        val left = maxOf(
            core.filter { it.x < middle.x }.maxOf { it.x } + shape.coreWidth / 2f,
            edges.filter { it.x < middle.x }.maxOfOrNull { it.x + shape.graphiteWidth / 2f } ?: 0f,
        )
        val right = minOf(
            core.filter { it.x > middle.x }.minOf { it.x } - shape.coreWidth / 2f,
            edges.filter { it.x > middle.x }.minOfOrNull { it.x - shape.graphiteWidth / 2f } ?: box.right,
        )
        (left - box.left) / box.width to (box.right - right) / box.width
    }

    @Test
    fun `the inset covers the circle's ink at mid-height on both sides`() {
        assertTrue("left ${insets.first} over $TODAY_CIRCLE_INSET", insets.first <= TODAY_CIRCLE_INSET)
        assertTrue("right ${insets.second} over $TODAY_CIRCLE_INSET", insets.second <= TODAY_CIRCLE_INSET)
    }

    @Test
    fun `a two-digit numeral widens the circle so 6 dp of paper stay on each side`() {
        // «10» at the hero's 80 dp is about 103 dp wide: the 127 dp circle left it no paper.
        val width = todayCircleWidth(numeral = 103f, least = 127f)
        val inner = width * (1f - 2f * TODAY_CIRCLE_INSET)
        assertEquals(103f + 2f * TODAY_CIRCLE_CLEARANCE, inner, 0.01f)
        assertEquals(6f, TODAY_CIRCLE_CLEARANCE)
        assertTrue(width > 127f)
    }

    @Test
    fun `a numeral that already fits keeps the circle's own width`() {
        assertEquals(127f, todayCircleWidth(numeral = 52f, least = 127f), 0f)
        assertEquals(92f, todayCircleWidth(numeral = 40f, least = 92f), 0f)
    }
}
