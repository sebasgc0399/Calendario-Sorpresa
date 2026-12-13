package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.ArcMode
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.keyframes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import kotlin.math.roundToInt
import androidx.compose.animation.core.spring as springOf
import androidx.compose.animation.core.tween as tweenOf

/*
 * Opening a day and coming back (abrir-dia), and the sheet's hand-off to the
 * day (sorpresa §2): the keys of what flies, the number's legs on each path
 * and each path's timings, as data the day's host and screens consume. The
 * motion specs live in Video Studio's `storyboards/almanaque/`; every value
 * below names its row. With "Quitar animaciones" the host uses no
 * transitions and no shared bounds (abrir-dia, "Quitar animaciones"), so none
 * of this runs; a wait outside a tween goes through [scaledDelay].
 */

/** STD (abrir-dia, "Conventions"): the ritual's [FillEasing]. */
val StandardEasing = FillEasing

/** DEC (abrir-dia, "Conventions"): the ritual's [LiftEasing]. */
val DecelerateEasing = LiftEasing

/** ACC (abrir-dia, "Conventions"): the ritual's [FallEasing]. */
val AccelerateEasing = FallEasing

/** What flies between the grid's cell, the sheet's pad and the day's header. */
enum class DayFlier {
    /** The day's number: 25 dp in the cell, 72 on the pad, 80 in the header (abrir-dia O3, sorpresa H4). */
    NUMBER,

    /** The type glyph: a seen day's 12 dp, the pad's 26 dp, the header's 18 dp (abrir-dia §1 "A seen day", sorpresa H4). */
    GLYPH,
}

/**
 * The shared-element key of one [flier] of one day. Both calendars of a month
 * share their dates, so it carries [calendarId] as well. One element holds a
 * key at a time: while the sheet is up, its pad holds the day's keys and the
 * grid's cell holds none (sorpresa SPEC.md:179-182). The day's content does
 * not fly, it rises as one surface (abrir-dia O5, sorpresa H5), so it has no
 * key.
 */
data class DayFlightKey(val flier: DayFlier, val calendarId: String, val date: LocalDate) {
    companion object {
        fun number(calendarId: String, date: LocalDate) = DayFlightKey(DayFlier.NUMBER, calendarId, date)

        fun glyph(calendarId: String, date: LocalDate) = DayFlightKey(DayFlier.GLYPH, calendarId, date)
    }
}

/**
 * LAND, the back gesture's landing (abrir-dia, "The landing"): linear in play
 * time to 75 % of the path at f 0.6 (τ 450), following the finger at 1.25 p,
 * then a constant deceleration to rest, `1 − (1 − f)² / 0.64`. Decided for the
 * video, open to testing in the app against [GentlerTail].
 */
val Land = Easing { f -> if (f <= 0.6f) 1.25f * f else 1f - (1f - f) * (1f - f) / 0.64f }

private const val GENTLER_JOINT = 2f / 3f

private val GentlerTailCurve = CubicBezierEasing(1f / 3f, 0.5f, 2f / 3f, 1f)

/**
 * The gentler tail to try on the phone against [Land] (abrir-dia, the
 * author's last answer): 1.125 p to f 2/3 (τ 500), then
 * `CubicBezierEasing(1f/3f, 0.5f, 2f/3f, 1f)` over the last 25 % of the path,
 * with no jump in deceleration at the joint.
 */
val GentlerTail = Easing { f ->
    if (f <= GENTLER_JOINT) {
        1.125f * f
    } else {
        0.75f + 0.25f * GentlerTailCurve.transform(((f - GENTLER_JOINT) * 3f).coerceIn(0f, 1f))
    }
}

/** The two landings the back gesture's number can take. */
enum class BackLandingCurve { LAND, GENTLER_TAIL }

/**
 * The one switch for the back gesture's landing. LAND until the person tries
 * both on the phone (the doc's L47: it waits for C2's phone check).
 */
val BACK_LANDING_CURVE = BackLandingCurve.LAND

fun backLandingFor(curve: BackLandingCurve): Easing = when (curve) {
    BackLandingCurve.LAND -> Land
    BackLandingCurve.GENTLER_TAIL -> GentlerTail
}

/** The back gesture's landing, as [BACK_LANDING_CURVE] picks it. */
val BackLanding: Easing = backLandingFor(BACK_LANDING_CURVE)

/** A tween's numbers: [durationMs], after [delayMs], on [easing]. */
data class Timing(val durationMs: Int, val delayMs: Int = 0, val easing: Easing) {
    fun <T> tween(): TweenSpec<T> = tweenOf(durationMs, delayMs, easing)
}

/** A spring's numbers (mass 1, ω = √[stiffness]). */
data class SpringMotion(val dampingRatio: Float, val stiffness: Float) {
    fun <T> spring(visibilityThreshold: T? = null): SpringSpec<T> = springOf(dampingRatio, stiffness, visibilityThreshold)
}

/** How the number and the glyph fly on one path: the spec a `BoundsTransform` returns for their bounds. */
sealed interface NumberFlight {
    fun spec(initial: Rect, target: Rect): FiniteAnimationSpec<Rect>

    /**
     * One `keyframes` leg on `ArcMode.ArcAbove` (abrir-dia, "The arc", answer
     * 7): a quarter ellipse whose radii are the travel's own, up out of the
     * cell and level into the header, and back the same way. One leg only: a
     * keyframe in between would bend it into two arcs meeting at a corner.
     * [easing] times the leg and leaves the path alone.
     */
    data class Arc(val durationMs: Int, val easing: Easing) : NumberFlight {
        override fun spec(initial: Rect, target: Rect): FiniteAnimationSpec<Rect> = keyframes<Rect> {
            durationMillis = durationMs
            initial at 0 using ArcMode.ArcAbove using easing
            target at durationMs
        }
    }

    /** A spring on the straight path (sorpresa H4). */
    data class Spring(val motion: SpringMotion) : NumberFlight {
        override fun spec(initial: Rect, target: Rect): FiniteAnimationSpec<Rect> = motion.spring()
    }
}

/** The four ways the number travels between the grid, the sheet and the day. */
enum class DayPath {
    /** Grid → day: [GridOpen]. */
    OPEN,

    /** The predictive back gesture, day → grid: [GestureBack]. */
    GESTURE,

    /** The top bar's arrow, a 3-button or a keyboard back, day → grid: [ArrowBack]. */
    ARROW,

    /** The sheet's «Abrir la sorpresa», pad → day: [SheetHandOff]. */
    SHEET,
    ;

    /** The number's and the glyph's flight on this path. */
    val numberFlight: NumberFlight
        get() = when (this) {
            OPEN -> GridOpen.number
            GESTURE -> GestureBack.number
            ARROW -> ArrowBack.number
            SHEET -> SheetHandOff.number
        }
}

/** Grid → day (abrir-dia §1). Times from the lift R, the commit point, unless a row says the touch-down. */
object GridOpen {
    /** O1: the cell's content scales to this from the touch-down, and holds while the finger stays. */
    const val PRESS_SCALE = 0.95f

    /** O1: the press, from the touch-down. */
    val press = Timing(100, 0, StandardEasing)

    /** O1c: the pointer left the cell or the grid scrolled. */
    val pressCancel = SpringMotion(1f, 400f)

    /** O2: the lift inside (hidden by O4). */
    val pressRelease = SpringMotion(0.7f, 400f)

    /** O3: the number flies, 25 dp × 0.95 → 80 dp. */
    val number = NumberFlight.Arc(400, StandardEasing)

    /** O4: Main fades out: grid, today's circle, pad, header, tabs, cards. */
    val mainExit = Timing(90, 0, AccelerateEasing)

    /** O5: the day enters as one surface, all but its number: fade and rise, on the same tween. */
    val dayEnter = Timing(300, 100, StandardEasing)

    /** O5: the rise. */
    const val RISE_DP = 24f

    /** O6: landed; `CONFIRM` on the day's first open ([OpenedDays.markOpened]). */
    const val LANDED_MS = 400L
}

/**
 * The predictive back gesture (abrir-dia §2). The finger seeks the transition
 * to `p` (play time τ = p × [TOTAL_MS]); every row is in τ.
 */
object GestureBack {
    /** The transition's total duration, its longest animation. */
    const val TOTAL_MS = 750

    /** B2: the number goes home along the open's arc, on the switch's landing ([BackLanding]). */
    val number = NumberFlight.Arc(TOTAL_MS, BackLanding)

    /** B1: the day's scale, corners and edge (the platform back's neutral stand-in). */
    val recede = Timing(TOTAL_MS, 0, StandardEasing)

    /** B1: the day's scale at τ 750, pivot at its centre. */
    const val DAY_SCALE = 0.7f

    /** B1: its corner radius at τ 750. */
    const val CORNER_DP = 28f

    /** B1: a grey edge this wide, in over the first [EDGE_IN_FRACTION] of the gesture. */
    const val EDGE_DP = 1.5f

    const val EDGE_IN_FRACTION = 0.05f

    /** B1: the edge and the shadow come in over the first 5 % of τ (37.5 ms, a tween's whole 38), with no curve. */
    val edgeIn = Timing((EDGE_IN_FRACTION * TOTAL_MS).roundToInt(), 0, LinearEasing)

    /** B1's edge: the preview's ring outside the day, `0 0 0 1.5px rgba(128, 128, 128, 0.9)` (abrir-dia/assets/anim.js:403). */
    val EDGE_GREY = Color(0xFF808080)

    const val EDGE_ALPHA = 0.9f

    /** B1's soft shadow: the preview's `0 10px 28px rgba(0, 0, 0, 0.14)`, in and out with the edge. */
    val SHADOW_COLOR = Color.Black

    const val SHADOW_ALPHA = 0.14f

    const val SHADOW_OFFSET_DP = 10f

    /** The shadow's blur radius, as CSS's and `DropShadowScope.radius` both mean it. */
    const val SHADOW_BLUR_DP = 28f

    /** B3: the day fades out at τ 450 (the grid is behind it from the first frame, B4). */
    val dayExit = Timing(90, 450, AccelerateEasing)

    /** B5x: a cancel from [fraction] goes back to the day in `fraction × 750` ms on FastOutSlowIn, then snaps. */
    fun cancel(fraction: Float): TweenSpec<Float> = tweenOf((fraction * TOTAL_MS).toInt(), easing = FastOutSlowInEasing)
}

/** The top bar's arrow, and any back that is not a gesture (abrir-dia §3): a fade-through, never seeked. */
object ArrowBack {
    /** A3: the number goes home along the same arc. */
    val number = NumberFlight.Arc(300, DecelerateEasing)

    /** A2: the day fades out from the lift. */
    val dayExit = Timing(90, 0, AccelerateEasing)

    /** A4: Main and its circle come back. */
    val mainEnter = Timing(210, 90, DecelerateEasing)

    /** A5: home. */
    const val HOME_MS = 300L
}

/** «Abrir la sorpresa»: the sheet's pad → the day's header (sorpresa §2). Times from the lift R. */
object SheetHandOff {
    /** H1: the button scales to this from the touch-down, and holds. */
    const val PRESS_SCALE = 0.96f

    /** H1: the press, from the touch-down. */
    val press = Timing(100, 0, StandardEasing)

    /** H2: the lift inside, the commit point. */
    val pressRelease = SpringMotion(0.7f, 400f)

    /** H4: the number (72 → 80 dp) and the glyph (26 → 18 dp) fly, within 1 % at 332 ms. */
    val number = NumberFlight.Spring(SpringMotion(1f, 400f))

    /** H3: the day covers Main, its scrim and the sheet, which stay as they are. */
    val cover = Timing(200, 0, AccelerateEasing)

    /** H4: the special day's number accent → primary and the glyph paper → primary: the source fades out over the target. */
    val tint = Timing(250, 0, StandardEasing)

    /** H5: the day's content rises once the cover is opaque: fade and rise, on the same tween. */
    val content = Timing(300, 200, StandardEasing)

    /** H5: the rise. */
    const val RISE_DP = 24f

    /** H6: landed, the flight's 0.1 % point; `CONFIRM` on the day's first open. Wait for it with [scaledDelay]. */
    const val LANDED_MS = 462L
}
