package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * How far in from each side today's pencil circle ([PencilAsset.TODAY_CIRCLE])
 * reaches at mid-height, as a share of its box's width: its core and graphite
 * ink, read from the asset (TodayCircleFitTest), rounded up.
 */
const val TODAY_CIRCLE_INSET = 0.153f

/** The paper, in dp, a numeral keeps on each side inside today's circle (UX 1.1.0, items d and g). */
const val TODAY_CIRCLE_CLEARANCE = 6f

/**
 * The width, in dp, of today's circle around a numeral [numeral] dp wide:
 * wide enough that [TODAY_CIRCLE_CLEARANCE] of paper stays between the glyph
 * and the ink on each side, so «10» never crosses it; never under [least],
 * the circle's own width. A two-digit numeral turns it into a wider ellipse.
 */
fun todayCircleWidth(numeral: Float, least: Float = 0f): Float =
    maxOf(least, (numeral + 2f * TODAY_CIRCLE_CLEARANCE) / (1f - 2f * TODAY_CIRCLE_INSET))

/** Today's circle as drawn: an ellipse. */
const val TODAY_ROUND = 2f

/** Today's circle squared into a superellipse, for a numeral the ellipse can't hold (UX 1.1.0, item g). */
const val TODAY_SQUARE = 2.5f

/** The paper, in dp, between today's oval and a row's rule, or the glyph row under its number. */
const val TODAY_RULE_GAP = 1.5f

/** The paper, in dp, between today's oval and a neighbour day's numeral. */
const val TODAY_NEIGHBOUR_GAP = 2f

/** The paper, in dp, between today's oval and the corners of its numeral's ink. */
const val TODAY_CORNER_GAP = 1.5f

/** The directions [CircleInk] reads its inner edge in: 5° each. */
private const val INNER_SECTORS = 72

/** How finely, in dp, [todayOval] looks for its oval. */
private const val OVAL_STEP = 0.25f

/**
 * Today's circle's ink, read from its asset, in shares of its box's half
 * width and half height from the box's centre, as the pen stretches the
 * viewBox over the box on each axis: how far the outer edge reaches up, down,
 * left and right, the overlap flick at the top included, and how far the
 * inner edge comes in toward each direction.
 */
class CircleInk(shape: PencilShape) {
    val top: Float
    val bottom: Float
    val left: Float
    val right: Float
    private val inner = FloatArray(INNER_SECTORS) { Float.MAX_VALUE }

    init {
        val centre = shape.viewBox.center
        val halfWidth = shape.viewBox.width / 2f
        val halfHeight = shape.viewBox.height / 2f
        var up = 0f
        var down = 0f
        var west = 0f
        var east = 0f
        fun take(points: List<Offset>, width: Float) {
            val ex = width / 2f / halfWidth
            val ey = width / 2f / halfHeight
            points.forEach { point ->
                val u = (point.x - centre.x) / halfWidth
                val v = (point.y - centre.y) / halfHeight
                up = max(up, -v + ey)
                down = max(down, v + ey)
                west = max(west, -u + ex)
                east = max(east, u + ex)
                val sector = sector(u, v)
                inner[sector] = min(inner[sector], hypot(u, v) - max(ex, ey))
            }
        }
        shape.strokes.forEach { stroke ->
            take(stroke.main, shape.coreWidth)
            stroke.graphite.forEach { take(it, shape.graphiteWidth) }
        }
        top = up
        bottom = down
        left = west
        right = east
    }

    /** How far in the inner edge comes toward ([u], [v]), y down: the least over its direction and the two beside it. */
    fun innerAt(u: Float, v: Float): Float {
        val sector = sector(u, v)
        return min(inner[sector], min(inner[(sector + 1) % INNER_SECTORS], inner[(sector + INNER_SECTORS - 1) % INNER_SECTORS]))
    }

    /** Whether a box [a] by [b] dp from its centre keeps [corner] dp of paper around a numeral [w] by [h] from its centre, [side] at mid-height. */
    internal fun holds(a: Float, b: Float, w: Float, h: Float, corner: Float, side: Float): Boolean {
        if (a <= 0f || b <= 0f) return false
        val across = w + corner
        val down = h + corner
        val points = floatArrayOf(
            across, down, -across, down, across, -down, -across, -down,
            w + side, 0f, -(w + side), 0f, 0f, down, 0f, -down,
        )
        for (i in points.indices step 2) {
            val u = points[i] / a
            val v = points[i + 1] / b
            if (hypot(u, v) > innerAt(u, v)) return false
        }
        return true
    }

    private fun sector(u: Float, v: Float): Int {
        val turn = (atan2(v, u) / (2.0 * PI)).let { if (it < 0) it + 1.0 else it }
        return (turn * INNER_SECTORS).toInt().coerceIn(0, INNER_SECTORS - 1)
    }
}

/** Today's circle read both ways: as drawn and squared. */
class TodayCircle(shape: PencilShape) {
    private val round = CircleInk(shape)
    private val square = CircleInk(shape.squared(TODAY_SQUARE))

    /** The ink at [squareness]: [TODAY_ROUND] or [TODAY_SQUARE]. */
    fun ink(squareness: Float): CircleInk = if (squareness == TODAY_SQUARE) square else round

    /** Whether [oval] keeps [clearance] dp of paper around [numeral]'s ink, its corners and its sides. */
    fun holds(oval: TodayOval, numeral: Rect, clearance: Float): Boolean =
        ink(oval.squareness).holds(oval.box.width / 2f, oval.box.height / 2f, numeral.width / 2f, numeral.height / 2f, clearance, clearance)
}

/** Today's pencil oval in its day's cell: the box the mark stretches over, in dp from the cell's top-left, and its [squareness]. */
data class TodayOval(val box: Rect, val squareness: Float)

/**
 * Today's pencil oval around a date number in a grid cell (UX 1.1.0, item g,
 * answer A): it circles the number as a pencil does on paper, centred on its
 * [numeral] ink, as wide as it is tall or wider. Whatever it does, it keeps
 * [TODAY_NEIGHBOUR_GAP] from the numerals of the cells beside it, [neighbour]
 * dp wide at most and centred in their [cellWidth] dp cells, and
 * [TODAY_RULE_GAP] from what's [above] (the row's rule) and [below] (the glyph
 * row under the number, or the next rule). Within that, the smallest oval that
 * keeps [TODAY_CORNER_GAP] around the numeral's ink, [TODAY_CIRCLE_CLEARANCE]
 * at its sides if it can. When no ellipse can, a superellipse
 * ([TODAY_SQUARE]); when not even that, the biggest squared oval the guards allow.
 */
fun todayOval(cellWidth: Float, numeral: Rect, neighbour: Float, above: Float, below: Float, circle: TodayCircle): TodayOval {
    val centre = numeral.center
    val w = numeral.width / 2f
    val h = numeral.height / 2f
    fun limits(ink: CircleInk): Pair<Float, Float> {
        val leftRoom = centre.x - (-cellWidth / 2f + neighbour / 2f + TODAY_NEIGHBOUR_GAP)
        val rightRoom = (cellWidth * 1.5f - neighbour / 2f - TODAY_NEIGHBOUR_GAP) - centre.x
        val a = min(leftRoom / ink.left, rightRoom / ink.right)
        val b = min((centre.y - above - TODAY_RULE_GAP) / ink.top, (below - TODAY_RULE_GAP - centre.y) / ink.bottom)
        return a to b
    }
    fun oval(a: Float, b: Float, squareness: Float) =
        TodayOval(Rect(centre.x - a, centre.y - b, centre.x + a, centre.y + b), squareness)
    val tries = listOf(
        TODAY_ROUND to TODAY_CIRCLE_CLEARANCE,
        TODAY_ROUND to TODAY_CORNER_GAP,
        TODAY_SQUARE to TODAY_CORNER_GAP,
    )
    for ((squareness, side) in tries) {
        val ink = circle.ink(squareness)
        val (aMax, bMax) = limits(ink)
        ink.smallest(aMax, bMax, w, h, side)?.let { (a, b) -> return oval(a, b, squareness) }
    }
    val ink = circle.ink(TODAY_SQUARE)
    val (aMax, bMax) = limits(ink)
    val a = max(aMax, 0f)
    return oval(a, max(min(bMax, a * ink.aspect()), 0f), TODAY_SQUARE)
}

/** How tall a box may be for its width so its ink is no taller than wide. */
private fun CircleInk.aspect(): Float = (left + right) / (top + bottom)

/** The least-area box, up to [aMax] by [bMax] and no taller than wide as drawn, that holds a numeral [w] by [h] from its centre. */
private fun CircleInk.smallest(aMax: Float, bMax: Float, w: Float, h: Float, side: Float): Pair<Float, Float>? {
    var best: Pair<Float, Float>? = null
    var area = Float.MAX_VALUE
    var a = w
    while (a <= aMax) {
        val tallest = min(bMax, a * aspect())
        var b = h
        while (b <= tallest && a * b < area) {
            if (holds(a, b, w, h, TODAY_CORNER_GAP, side)) {
                area = a * b
                best = a to b
                break
            }
            b += OVAL_STEP
        }
        a += OVAL_STEP
    }
    return best
}
