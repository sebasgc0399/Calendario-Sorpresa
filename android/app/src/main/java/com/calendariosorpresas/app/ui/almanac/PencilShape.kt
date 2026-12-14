package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow

/**
 * A pencil mark baked by Video Studio's kit (`AK.pencil.exportShape`): each
 * stroke's points already carry the pencil's wobble, so drawing them on is
 * the whole effect ("Pencil is geometry", the motion index). Everything is in
 * [viewBox] units; [clip] is the board's filter region.
 */
data class PencilShape(
    val viewBox: Rect,
    val clip: Rect,
    val coreWidth: Float,
    val graphiteWidth: Float,
    val graphiteAlpha: Float,
    val strokes: List<PencilStroke>,
)

/** One stroke: its core line and the two graphite edges beside it, drawn on together. */
data class PencilStroke(
    /** The core line's length as the kit measured it. */
    val length: Float,
    val main: List<Offset>,
    val graphite: List<List<Offset>>,
)

/** The marks bundled in `assets/pencil`, exported by `scripts/export-pencil.mjs`. */
enum class PencilAsset(val file: String) {
    /** x-lapiz: the X on a day of the grid (board Main). */
    GRID_X("grid_x"),

    /** x-lapiz: the debt card's three X (board Cal-Deuda), left to right as oldest to newest. */
    DEBT_X1("debt_x1"),
    DEBT_X2("debt_x2"),
    DEBT_X3("debt_x3"),

    /** x-lapiz: the X in an account box (board Cuenta-Monto). */
    BOX_X("box_x"),

    /** ritual: today's circle in the grid. */
    TODAY_CIRCLE("circle"),

    /** sorpresa: the special day's circle on the pad (board Abrir-Aviso), in the accent. */
    SPECIAL_CIRCLE("circle11"),

    /** The active tab's underline. */
    TAB_UNDERLINE("underline"),
}

/**
 * How far a superellipse of exponent [n] reaches toward the direction
 * ([cos], [sin]), as a share of the circle's reach there: 1 on the axes, and
 * on the diagonals 2^(1/2 − 1/n), more than 1 once [n] passes 2.
 */
fun superellipseReach(cos: Float, sin: Float, n: Float): Float =
    (abs(cos).pow(n) + abs(sin).pow(n)).pow(-1f / n)

/**
 * The mark pushed out from its viewBox's centre into a superellipse of
 * exponent [n] (UX 1.1.0, item g): each point moves along its own direction by
 * [superellipseReach], so the strokes keep their wobble while the corners
 * square. At 2 the mark is unchanged.
 */
fun PencilShape.squared(n: Float): PencilShape {
    if (n == 2f) return this
    val centre = viewBox.center
    val halfWidth = viewBox.width / 2f
    val halfHeight = viewBox.height / 2f
    fun push(point: Offset): Offset {
        val u = (point.x - centre.x) / halfWidth
        val v = (point.y - centre.y) / halfHeight
        val reach = hypot(u, v)
        if (reach == 0f) return point
        val k = superellipseReach(u / reach, v / reach, n)
        return Offset(centre.x + u * k * halfWidth, centre.y + v * k * halfHeight)
    }
    return copy(strokes = strokes.map { stroke -> stroke.copy(main = stroke.main.map(::push), graphite = stroke.graphite.map { it.map(::push) }) })
}

/** Reads [asset] from the app's assets; call it off the main thread or once, and keep the shape. */
fun loadPencilShape(context: Context, asset: PencilAsset): PencilShape =
    context.assets.open("pencil/${asset.file}.txt").bufferedReader().use { parsePencilShape(it.readText()) }

/**
 * Reads the line format `scripts/export-pencil.mjs` writes: `viewBox x y w h`,
 * `clip x y w h`, `width core graphite alpha`, then per stroke `stroke length`,
 * `main x,y x,y …` and its `graphite x,y …` edges. Blank lines and `#`
 * comments are skipped.
 */
fun parsePencilShape(text: String): PencilShape {
    var viewBox: Rect? = null
    var clip: Rect? = null
    var widths: List<Float>? = null
    val strokes = mutableListOf<PencilStroke>()
    text.lineSequence().forEachIndexed { index, raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
        fun fail(why: String): Nothing = throw IllegalArgumentException("Pencil shape, line ${index + 1}: $why")
        val key = line.substringBefore(' ')
        val rest = line.substringAfter(' ', "").trim()
        fun numbers(count: Int): List<Float> {
            val values = rest.split(' ').filter { it.isNotEmpty() }.map { it.toFloatOrNull() ?: fail("\"$it\" is not a number") }
            if (values.size != count) fail("\"$key\" needs $count numbers")
            return values
        }
        fun points(): List<Offset> = rest.split(' ').filter { it.isNotEmpty() }.map { point ->
            val xy = point.split(',')
            val x = xy.getOrNull(0)?.toFloatOrNull()
            val y = xy.getOrNull(1)?.toFloatOrNull()
            if (xy.size != 2 || x == null || y == null) fail("\"$point\" is not a point")
            Offset(x, y)
        }
        fun box(): Rect = numbers(4).let { (x, y, w, h) -> Rect(x, y, x + w, y + h) }
        when (key) {
            "viewBox" -> viewBox = box()
            "clip" -> clip = box()
            "width" -> widths = numbers(3)
            "stroke" -> strokes += PencilStroke(numbers(1)[0], emptyList(), emptyList())
            "main" -> {
                val last = strokes.lastOrNull() ?: fail("\"main\" comes before any stroke")
                strokes[strokes.lastIndex] = last.copy(main = points())
            }
            "graphite" -> {
                val last = strokes.lastOrNull() ?: fail("\"graphite\" comes before any stroke")
                strokes[strokes.lastIndex] = last.copy(graphite = last.graphite + listOf(points()))
            }
            else -> fail("unknown \"$key\"")
        }
    }
    val (core, graphite, alpha) = widths ?: throw IllegalArgumentException("Pencil shape: no \"width\" line")
    return PencilShape(
        viewBox = viewBox ?: throw IllegalArgumentException("Pencil shape: no \"viewBox\" line"),
        clip = clip ?: throw IllegalArgumentException("Pencil shape: no \"clip\" line"),
        coreWidth = core,
        graphiteWidth = graphite,
        graphiteAlpha = alpha,
        strokes = strokes,
    )
}
