package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import kotlin.math.ceil

class PencilShapeTest {

    @Test
    fun `a shape file reads into its viewBox, clip, widths and strokes`() {
        val shape = parsePencilShape(
            """
            # x, seed 4, width 6: exported by scripts/export-pencil.mjs
            viewBox 0 0 100 50
            clip 6.8 2 86.4 40

            width 5.1 1.92 0.55
            stroke 5
            main 0,0 3,4
            graphite 0,1 3,5
            graphite 0,-1 3,3
            """.trimIndent(),
        )
        assertEquals(
            PencilShape(
                viewBox = Rect(0f, 0f, 100f, 50f),
                // x, y, width and height become left, top, right and bottom.
                clip = Rect(6.8f, 2f, 6.8f + 86.4f, 2f + 40f),
                coreWidth = 5.1f,
                graphiteWidth = 1.92f,
                graphiteAlpha = 0.55f,
                strokes = listOf(
                    PencilStroke(
                        length = 5f,
                        main = listOf(Offset(0f, 0f), Offset(3f, 4f)),
                        graphite = listOf(
                            listOf(Offset(0f, 1f), Offset(3f, 5f)),
                            listOf(Offset(0f, -1f), Offset(3f, 3f)),
                        ),
                    ),
                ),
            ),
            shape,
        )
    }

    @Test
    fun `a broken line names its line number`() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            parsePencilShape("viewBox 0 0 100 100\nclip 0 0 100 100\nwidth 1 1 1\nstroke 3\nmain 0,0 3")
        }
        assertEquals("Pencil shape, line 5: \"3\" is not a point", error.message)
    }

    @Test
    fun `a graphite edge before any stroke is refused`() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            parsePencilShape("viewBox 0 0 100 100\nclip 0 0 100 100\nwidth 1 1 1\ngraphite 0,0 1,1")
        }
        assertEquals("Pencil shape, line 4: \"graphite\" comes before any stroke", error.message)
    }

    @Test
    fun `squaring a mark keeps its axes and its wobble, and pushes its diagonals out`() {
        val diagonal = Offset(50f + 30f, 50f + 30f)
        val shape = PencilShape(
            viewBox = Rect(0f, 0f, 100f, 100f),
            clip = Rect(0f, 0f, 100f, 100f),
            coreWidth = 3f,
            graphiteWidth = 1f,
            graphiteAlpha = 0.5f,
            strokes = listOf(
                PencilStroke(
                    length = 10f,
                    main = listOf(Offset(92f, 50f), Offset(50f, 9f), diagonal, Offset(50f, 50f)),
                    graphite = listOf(listOf(Offset(50f, 91f)), listOf(diagonal)),
                ),
            ),
        )
        assertEquals(shape, shape.squared(2f))
        val squared = shape.squared(2.5f)
        val stroke = squared.strokes.single()
        // On the axes, and at the centre, nothing moves.
        assertEquals(Offset(92f, 50f), stroke.main[0])
        assertEquals(Offset(50f, 9f), stroke.main[1])
        assertEquals(Offset(50f, 50f), stroke.main[3])
        assertEquals(Offset(50f, 91f), stroke.graphite[0][0])
        // On the diagonal a superellipse of 2.5 reaches 2^(1/2 − 1/2.5) as far: about 1.072.
        val reach = 1.0718f
        assertEquals(50f + 30f * reach, stroke.main[2].x, 0.01f)
        assertEquals(50f + 30f * reach, stroke.main[2].y, 0.01f)
        assertEquals(stroke.main[2], stroke.graphite[1][0])
        assertEquals(reach, superellipseReach(0.7071068f, 0.7071068f, 2.5f), 0.0001f)
        assertEquals(1f, superellipseReach(1f, 0f, 2.5f), 0f)
    }

    @Test
    fun `every bundled mark reads whole, as the kit exported it`() {
        val strokes = mapOf(
            PencilAsset.GRID_X to 2,
            PencilAsset.DEBT_X1 to 2,
            PencilAsset.DEBT_X2 to 2,
            PencilAsset.DEBT_X3 to 2,
            PencilAsset.BOX_X to 2,
            PencilAsset.TODAY_CIRCLE to 1,
            PencilAsset.SPECIAL_CIRCLE to 1,
            PencilAsset.TAB_UNDERLINE to 1,
        )
        assertEquals(PencilAsset.entries.toSet(), strokes.keys)
        strokes.forEach { (asset, count) ->
            val shape = parsePencilShape(File("src/main/assets/pencil/${asset.file}.txt").readText())
            assertEquals("${asset.file}: strokes", count, shape.strokes.size)
            shape.strokes.forEachIndexed { i, stroke ->
                assertEquals("${asset.file} stroke $i: graphite edges", 2, stroke.graphite.size)
                // Every point survived the export: the kit resamples the smooth path every 0.35
                // units (pencil.js, `resample`), then moves each point by the pencil's noise.
                val points = ceil(stroke.length.toDouble() / 0.35).toInt() + 1
                assertEquals("${asset.file} stroke $i: main points", points, stroke.main.size)
                stroke.graphite.forEach { assertEquals("${asset.file} stroke $i: edge points", points, it.size) }
            }
        }
    }
}
