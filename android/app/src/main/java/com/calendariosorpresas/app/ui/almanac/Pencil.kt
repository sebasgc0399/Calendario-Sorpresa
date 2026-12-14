package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import java.util.concurrent.ConcurrentHashMap

/** A [PencilShape]'s lines as paths, in viewBox units: the core and its two graphite edges per stroke. */
class PencilPaths internal constructor(val shape: PencilShape) {
    internal val strokes: List<Pair<Path, List<Path>>> =
        shape.strokes.map { stroke -> pathOf(stroke.main) to stroke.graphite.map(::pathOf) }
}

private fun pathOf(points: List<Offset>) = Path().apply {
    points.firstOrNull()?.let { moveTo(it.x, it.y) }
    points.drop(1).forEach { lineTo(it.x, it.y) }
}

/** Each mark is read and built once per process: a grid of 31 days shares its X. */
private val library = ConcurrentHashMap<PencilAsset, PencilPaths>()

/** [asset]'s paths, read from the assets the first time. */
fun pencilPaths(context: Context, asset: PencilAsset): PencilPaths =
    library.getOrPut(asset) { PencilPaths(loadPencilShape(context.applicationContext, asset)) }

/** Squared marks ([PencilShape.squared]), built once per process as [library] builds the marks themselves. */
private val squaredLibrary = ConcurrentHashMap<Pair<PencilAsset, Float>, PencilPaths>()

/** [asset]'s paths squared into a superellipse of exponent [squareness]; at 2 the mark itself. */
fun pencilPaths(context: Context, asset: PencilAsset, squareness: Float): PencilPaths =
    if (squareness == 2f) {
        pencilPaths(context, asset)
    } else {
        squaredLibrary.getOrPut(asset to squareness) { PencilPaths(pencilPaths(context, asset).shape.squared(squareness)) }
    }

@Composable
fun rememberPencilPaths(asset: PencilAsset, squareness: Float = 2f): PencilPaths {
    val context = LocalContext.current
    return remember(asset, squareness) { pencilPaths(context, asset, squareness) }
}

/**
 * Draws pencil marks drawn on to a point: `PathMeasure.getSegment(0, p ·
 * length)` on each line, the same p for a stroke's core and its graphite
 * edges (x-lapiz, "Compose mapping"). Keep one per mark on screen: it reuses
 * its measure and its segment path.
 */
class PencilPen {
    private val measure = PathMeasure()
    private val segment = Path()

    /**
     * Draws [paths] stretched over the scope's size, the viewBox scaled on each
     * axis as the boards stretch it, clipped to the shape's clip. Stroke i shows
     * [progress] (i) of its length: 1 or more is the whole mark, 0 or less none.
     */
    fun draw(scope: DrawScope, paths: PencilPaths, color: Color, alpha: Float = 1f, progress: (stroke: Int) -> Float) {
        val shape = paths.shape
        with(scope) {
            withTransform({
                scale(size.width / shape.viewBox.width, size.height / shape.viewBox.height, pivot = Offset.Zero)
                translate(-shape.viewBox.left, -shape.viewBox.top)
                clipRect(shape.clip.left, shape.clip.top, shape.clip.right, shape.clip.bottom)
            }) {
                paths.strokes.forEachIndexed { i, (core, edges) ->
                    val p = progress(i)
                    if (p <= 0f) return@forEachIndexed
                    line(core, p, shape.coreWidth, color, alpha)
                    edges.forEach { line(it, p, shape.graphiteWidth, color, alpha * shape.graphiteAlpha) }
                }
            }
        }
    }

    private fun DrawScope.line(path: Path, p: Float, width: Float, color: Color, alpha: Float) {
        val drawn = if (p >= 1f) {
            path
        } else {
            measure.setPath(path, false)
            segment.reset()
            measure.getSegment(0f, p * measure.length, segment, true)
            segment
        }
        drawPath(drawn, color, alpha, Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * A pencil mark filling [modifier]'s bounds, in [color]. [progress] is read
 * while drawing, so an animation driving it redraws without recomposing; it
 * defaults to the whole mark, as a mark already seen stays still. A
 * [squareness] over 2 squares the mark's corners ([PencilShape.squared]).
 */
@Composable
fun PencilMark(
    asset: PencilAsset,
    color: Color,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    progress: (stroke: Int) -> Float = { 1f },
    squareness: Float = 2f,
) {
    val paths = rememberPencilPaths(asset, squareness)
    val pen = remember { PencilPen() }
    Canvas(modifier) { pen.draw(this, paths, color, alpha, progress) }
}
