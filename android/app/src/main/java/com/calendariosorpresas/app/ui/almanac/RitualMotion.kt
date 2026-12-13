package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.CubicBezierEasing
import java.time.LocalDate

/**
 * The daily ritual's numbers (ritual SPEC, section 1): ms from the calendar's
 * first frame with data (t = 0), dp and degrees. Nothing in it vibrates
 * (decision 3).
 */
object RitualTiming {
    /** R0: the before-state shows this long, yesterday's sheet on the pad and today locked. */
    const val START_MS = 300L

    /** T1: the top sheet lifts on its binding. */
    const val LIFT_MS = 200L

    /** T2: it tears along its edge and falls, from the lift's end. */
    const val FALL_MS = 420L

    /** T2: it fades over the fall's last 40 %, from R0. */
    const val FADE_DELAY_MS = 452L
    const val FADE_MS = 168L

    /** U1: today's lock fades. */
    const val LOCK_FADE_MS = 150L

    /** U2: today's number fills and drops into its place. */
    const val FILL_MS = 200L

    /** U3: today's circle draws this long after the unlock starts. */
    const val CIRCLE_DELAY_MS = 100L

    const val LIFT_DEGREES = -18f
    const val TURN_DEGREES = 8f
    const val FALL_DP = 440f

    /** The camera, 3.33 times the sheet's height away. */
    const val CAMERA_DP = 390f

    /** A locked number sits this much higher than today's: half the lock's row. */
    const val LOCKED_RISE_DP = 6.5f

    /** The lift's shadow: the sheet's shape this much lower, in ink at most this strong. */
    const val SHADOW_DP = 3f
    const val SHADOW_ALPHA = 0.16f
}

/** T1, the lift. */
val LiftEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** T2, the fall, and U1, the lock's fade. */
val FallEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

/** U2, the number's fill. */
val FillEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Whether the ritual plays [today]: once a day, at the first open, per person ([lastRitual] is theirs). */
fun ritualRuns(lastRitual: LocalDate?, today: LocalDate): Boolean = lastRitual != today

/**
 * Whether the day's first page sounds the tear at once, at the cut to the new
 * number (U4.6): without animations ([animate] false) the ritual doesn't play,
 * yet its tear still sounds, once a day, when the countdown's sheet [tears].
 * With animations the ritual sounds its own tear at the lift's end.
 */
fun tearsAtCut(animate: Boolean, lastRitual: LocalDate?, today: LocalDate, tears: Boolean): Boolean =
    !animate && tears && ritualRuns(lastRitual, today)

/**
 * The count on the sheet that tears off: the last one the person saw, even
 * days ago ("Una sola hoja aunque haya varios días sin abrir", decision 2), so
 * the pad jumps to [today]'s; yesterday's when none was seen ahead of today.
 */
fun tornCount(lastSeen: Long?, today: Long): Long =
    if (lastSeen != null && lastSeen > today) lastSeen else today + 1

/**
 * When the unlock starts after R0: once the falling sheet has cleared today's
 * cell, by today's [row] in the grid (the SPEC's table, worst column and turn);
 * the fall's end below row 3, or with today in another month.
 */
fun unlockDelay(row: Int?): Long = when (row) {
    1 -> 500L
    2 -> 540L
    3 -> 590L
    else -> RitualTiming.LIFT_MS + RitualTiming.FALL_MS
}

/**
 * One open's timing, from t = 0: whether the sheet [tear]s, when today
 * [unlockAt] (null when it does not unlock on screen), when the pencil queue
 * starts ([queueStart], today's circle's slot, after the tear: decision 1),
 * and when the timed part has [settledAt].
 */
data class RitualPlan(val tear: Boolean, val unlockAt: Long?, val queueStart: Long, val settledAt: Long)

/**
 * The plan when the ritual [runs] or not. [tear]: a countdown sheet shows to
 * tear off; [todayRow]: today's week in the grid, null in another month;
 * [todayUnlocks]: today shows its circle (not empty, not kept by a debt).
 * Without a sheet the unlock starts at R0. Without the ritual new marks wait
 * only the pencil's read delay.
 */
fun ritualPlan(runs: Boolean, tear: Boolean, todayRow: Int?, todayUnlocks: Boolean): RitualPlan {
    if (!runs) return RitualPlan(tear = false, unlockAt = null, queueStart = PENCIL_READ_MS, settledAt = 0)
    val unlock = RitualTiming.START_MS + if (tear) unlockDelay(todayRow) else 0L
    val unlockAt = unlock.takeIf { todayUnlocks && todayRow != null }
    val fallen = if (tear) RitualTiming.START_MS + RitualTiming.LIFT_MS + RitualTiming.FALL_MS else RitualTiming.START_MS
    return RitualPlan(
        tear = tear,
        unlockAt = unlockAt,
        queueStart = unlock + RitualTiming.CIRCLE_DELAY_MS,
        settledAt = maxOf(fallen, unlockAt?.plus(RitualTiming.FILL_MS) ?: 0L),
    )
}

/**
 * When the ritual ends, the moment the sheet «¡Tienes una sorpresa!» may rise
 * (decision 1, variant A): the timed part, then today's circle, if it draws
 * from [circleStart].
 */
fun ritualEnd(plan: RitualPlan, circleStart: Long?): Long =
    maxOf(plan.settledAt, circleStart?.plus(PencilDraw.CIRCLE.durationMs) ?: 0L)

/** The kit's seeded random numbers (`mulberry32` in `assets/anim.js`), in [0, 1). */
fun mulberry32(seed: Int): () -> Double {
    var a = seed
    return {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (a or 1)
        t = (t + ((t xor (t ushr 7)) * (t or 61))) xor t
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}

/**
 * A day's tear: the fall's turn [sign] and the torn top [edge], 27 points of
 * x as a fraction of the width and depth in dp.
 */
data class Tear(val sign: Float, val edge: List<Pair<Float, Float>>)

/** The deepest a tooth of the torn edge goes, in dp. */
private const val TEAR_DEPTH_DP = 4.5

/**
 * [date]'s tear, seeded with `yyyymmdd`: the same day tears the same way on
 * every replay. The first draw sets the turn, then each point takes an x
 * jitter (inner points only) and a depth, even points deeper than odd ones.
 */
fun tearFor(date: LocalDate): Tear {
    val random = mulberry32(date.year * 10_000 + date.monthValue * 100 + date.dayOfMonth)
    val sign = if (random() < 0.5) -1f else 1f
    val last = 26
    val edge = (0..last).map { i ->
        val jitter = if (i == 0 || i == last) 0.0 else (random() - 0.5) * 2 * 0.3
        val depth = random()
        val y = if (i % 2 == 0) (0.6 + 0.4 * depth) * TEAR_DEPTH_DP else (0.15 + 0.35 * depth) * TEAR_DEPTH_DP
        ((i + jitter) / last).toFloat() to y.toFloat()
    }
    return Tear(sign, edge)
}
