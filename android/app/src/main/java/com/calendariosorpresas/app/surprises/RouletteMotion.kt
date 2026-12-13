package com.calendariosorpresas.app.surprises

import androidx.compose.animation.core.Easing
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/*
 * The roulette's motion (Video Studio's ruleta/SPEC.md, "Landing math" and the
 * phase table). Units are degrees, deg/s and ms. The wheel's rotation `phi` is
 * clockwise positive and unbounded, so it counts turns. Segment `i` (the
 * SurpriseType of ordinal `i`, in the board's order) spans [60i, 60i + 60)
 * clockwise from 12 o'clock in the wheel's own angles; the pointer is fixed at
 * 12 o'clock.
 */

/** One segment: six types in a turn. */
internal const val SEGMENT_DEG = 60f

/** At rest «Mensaje» sits centred under the pointer, as on the board. */
internal const val REST_PHI = -30f

/** Below this release speed no landing curve makes two turns from the finger's speed: the kick runs first (R3k). */
internal const val MIN_LANDING_OMEGA = 420f

/** A faster fling loses speed at the lift (6 turns/s). */
internal const val MAX_OMEGA = 2160f

/** The weak-release kick (R3k) and the tap's kick (B3): 300 ms up to 1080 deg/s. */
internal const val KICK_MS = 300
internal const val KICK_OMEGA = 1080f

/** The tap's wind-up (B2): back 6 deg in 180 ms. */
internal const val WIND_UP_DEG = 6f
internal const val WIND_UP_MS = 180

/** How far from a segment's middle the wheel may stop: at least 9 deg from a peg. */
internal const val LANDING_JITTER = 21f

/** The landing aims this far past its stop, and R4's spring brings it back. */
private const val OVERSHOOT_DEG = 2f
private const val MIN_LANDING_MS = 2600f
private const val MAX_LANDING_MS = 5200f

/** Natural landing time per deg/s of release speed. */
private const val NATURAL_MS_PER_OMEGA = 3.5f

/** k above 3 by T's rounding to whole ms only; a clamped T is far above it. */
private const val K_ROUNDING = 0.01f

/** The pointer's push: the last 15% of each pitch turns it up to 16 deg (flap). */
private const val FLAP_ZONE = 0.15f
internal const val FLAP_MAX_DEG = 16f

/** R5d, the winner's flight into the day header, and the dashed box's fade over its end. */
internal const val FLIGHT_MS = 420
private const val DASHED_FADE_MS = 60f

/** The landing tries at most this many turns past its first candidate; k falls below 2 long before. */
private const val MAX_CANDIDATES = 40

/** A release's speed, clamped; an unreadable one (NaN) counts as a release at rest. */
private fun releaseSpeed(omega: Float): Float = if (omega.isNaN()) 0f else min(abs(omega), MAX_OMEGA)

/** [a] modulo [n], in [0, n). */
internal fun floorMod(a: Float, n: Float): Float = ((a % n) + n) % n

/** The segment under the pointer when the wheel is at [phi]. */
internal fun segmentAt(phi: Float): Int = (floorMod(-phi, 360f) / SEGMENT_DEG).toInt().coerceAtMost(5)

/** Which pitch [phi] is in: a crossing, with its tick, is a change of pitch. */
internal fun pitchOf(phi: Float): Int = floor(phi / SEGMENT_DEG).toInt()

/**
 * The peg a crossing from pitch [from] into pitch [to] passed: the index of
 * its boundary, at `index * SEGMENT_DEG`, so a peg keeps its index in both
 * directions. When a dropped frame skipped pegs, the last one crossed.
 */
internal fun crossedPeg(from: Int, to: Int): Int = if (to > from) to else to + 1

/**
 * A landing, solved once at the release: the wheel turns [distance] (signed,
 * [OVERSHOOT_DEG] past its stop) in [durationMs] along [landingCurve] with
 * start slope [k], then settles back to [rest].
 */
internal data class Landing(val distance: Float, val durationMs: Int, val k: Float) {
    /** Where the wheel rests after R4's settle, from the release. */
    val rest: Float get() = distance - sign(distance) * OVERSHOOT_DEG
}

/**
 * The landing from a release at [phiRel] turning at [omega] onto segment
 * [target], [jitter] deg from its middle. It leaves at the finger's speed and
 * stops exactly on the target, after at least two turns, with k in [2, 3]
 * (always decelerating, never turning back). Null below [MIN_LANDING_OMEGA]:
 * the caller kicks first.
 */
internal fun solveLanding(phiRel: Float, omega: Float, target: Int, jitter: Float): Landing? {
    val w = releaseSpeed(omega)
    if (w < MIN_LANDING_OMEGA) return null
    val dir = if (omega < 0f) -1f else 1f
    val landMod = floorMod(-(SEGMENT_DEG * target + SEGMENT_DEG / 2 + jitter), 360f)
    val delta = floorMod(dir * (landMod - phiRel), 360f)
    val naturalMs = (NATURAL_MS_PER_OMEGA * w).coerceIn(MIN_LANDING_MS, MAX_LANDING_MS)
    val naturalDistance = w * naturalMs / 1000f / 3f
    var best: Landing? = null
    var bestDistance = 0f
    var d = delta
    while (d < 720f) d += 360f
    repeat(MAX_CANDIDATES) {
        val total = d + OVERSHOOT_DEG
        val ms = (3f * total / w * 1000f).coerceIn(MIN_LANDING_MS, MAX_LANDING_MS).roundToInt()
        val k = w * ms / 1000f / total
        // k only falls as the distance grows.
        if (k < 2f) return best
        if (k <= 3f + K_ROUNDING && (best == null || abs(d - naturalDistance) < abs(bestDistance - naturalDistance))) {
            best = Landing(dir * total, ms, min(k, 3f))
            bestDistance = d
        }
        d += 360f
    }
    return best
}

/** The landing's cubic Hermite curve: start slope [k], end slope 0, from 0 to 1. */
internal fun landingCurve(k: Float, u: Float): Float = k * u * (1 - u) * (1 - u) + u * u * (3 - 2 * u)

internal fun landingEasing(k: Float) = Easing { u -> landingCurve(k, u) }

/** R3k: the kick of a weak release, [distance] deg (unsigned) along [kickCurve] with [startSlope]. */
internal data class Kick(val distance: Float, val startSlope: Float)

/**
 * The kick of a release slower than [MIN_LANDING_OMEGA] (answer 62: it counts
 * anyway): from the finger's speed to [KICK_OMEGA] in [KICK_MS], at a constant
 * acceleration. Null when the release is fast enough to land at once.
 */
internal fun weakReleaseKick(omega: Float): Kick? {
    val w = releaseSpeed(omega)
    if (w >= MIN_LANDING_OMEGA) return null
    val distance = KICK_MS / 1000f * (w + KICK_OMEGA) / 2f
    return Kick(distance, startSlope = w * KICK_MS / 1000f / distance)
}

/** The kick's curve: slope [a] at the start, 2 - a at the end. */
internal fun kickCurve(a: Float, u: Float): Float = a * u + (1 - a) * u * u

internal fun kickEasing(a: Float) = Easing { u -> kickCurve(a, u) }

/** Below this speed (deg/s) a release reads as at rest: its sign is noise, not a direction. */
internal const val REST_OMEGA = 10f

/** A finger still for longer than this (ms) before lifting releases at rest. */
internal const val HOLD_MS = 40L

/** The direction a release turns: its own, or at rest the drag's last one ([lastDir], clockwise by default). */
internal fun releaseDirection(omega: Float, lastDir: Float): Float =
    if (omega.isNaN() || abs(omega) < REST_OMEGA) lastDir else sign(omega)

/**
 * The release speed: the tracker's, unless the finger was held still for
 * more than [HOLD_MS] before lifting. The tracker only samples moves, so
 * after a hold it still reports the last moving speed (T6a's verifier).
 */
internal fun releaseOmega(tracked: Float, lastMoveMs: Long, liftMs: Long): Float =
    if (liftMs - lastMoveMs > HOLD_MS) 0f else tracked

/**
 * The pointer's rotationZ at [phi] while the wheel turns in [dir]: the peg
 * about to cross pushes it over the last 15% of the pitch, and after the
 * crossing [release] (the spring from 16 to 0) holds it until a larger push.
 */
internal fun flapperRotation(phi: Float, dir: Float, release: Float): Float {
    val p = floorMod(phi, SEGMENT_DEG) / SEGMENT_DEG
    val x = if (dir >= 0f) (p - (1f - FLAP_ZONE)) / FLAP_ZONE else (FLAP_ZONE - p) / FLAP_ZONE
    val push = if (x > 0f) FLAP_MAX_DEG * x * x else 0f
    val angle = if (release >= 0f) max(push, release) else if (push > 0f) push else release
    return -dir * angle
}

/** The angle of ([x], [y]) around the centre in degrees: 0 at 12 o'clock, clockwise positive (y points down). */
internal fun angleOf(x: Float, y: Float): Float = Math.toDegrees(atan2(x, -y).toDouble()).toFloat()

/** [deg] wrapped into [-180, 180). */
internal fun wrapDegrees(deg: Float): Float = floorMod(deg + 180f, 360f) - 180f

/** The point [radius] from the centre at screen angle [deg] (0 at 12 o'clock, clockwise, y down). */
internal fun polar(deg: Float, radius: Float): Offset {
    val rad = Math.toRadians(deg.toDouble())
    return Offset((radius * sin(rad)).toFloat(), (-radius * cos(rad)).toFloat())
}

/** The upright angle nearest [deg]: the flying shape turns to it (R5d). */
internal fun nearestUpright(deg: Float): Float = (deg / 360f).roundToInt() * 360f

/** The day header's dashed box during the flight, at time fraction [t]: it fades out over the last 60 ms. */
internal fun dashedBoxAlpha(t: Float): Float = ((1f - t) * FLIGHT_MS / DASHED_FADE_MS).coerceIn(0f, 1f)
