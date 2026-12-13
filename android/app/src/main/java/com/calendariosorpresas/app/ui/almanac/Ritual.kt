package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.calendariosorpresas.app.sound.AppSound
import com.calendariosorpresas.app.sound.AppSounds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Today's ritual on the calendar (ritual SPEC, sections 1, 3 and 4): the
 * pad's top sheet lifts, tears along [tear]'s edge and falls; today's lock
 * fades, its number fills, and its [circle] draws on in the pencil queue.
 * When it [runs] every value starts at the before-state, so the first frame
 * with data shows yesterday's sheet and today locked; otherwise all of it is
 * at rest from the first frame. Nothing in it vibrates (decision 3); only
 * the tear sounds (U4.4).
 */
@Stable
class DailyRitual(val runs: Boolean, val tear: Tear?) {
    /** T1, the lift, and T2, the fall, each 0 → 1 of its move. */
    val lift = Animatable(0f)
    val fall = Animatable(0f)

    /** T2, the torn sheet's fade. */
    val sheetAlpha = Animatable(1f)

    /** U1, today's lock, 1 → 0, and U2, its number's fill, 0 → 1. */
    val lock = Animatable(if (runs) 1f else 0f)
    val solid = Animatable(if (runs) 0f else 1f)

    /** U3, today's circle, drawn by the pencil queue (decision 1). */
    val circle = MarkInk(PencilDraw.CIRCLE, drawn = !runs)

    /** Whether the torn sheet has gone. */
    var sheetGone by mutableStateOf(!runs)
        private set

    /** Whether today's lock and outline have gone. */
    var unlocked by mutableStateOf(!runs)
        private set

    /**
     * Whether the ritual is over: at its end, at the first touch, or when the
     * screen leaves. The sheet «¡Tienes una sorpresa!» rises after it
     * (decision 1, variant A).
     */
    var ended by mutableStateOf(!runs)
        private set

    /** Whether [play] ran, so another screen of the day (the other tab) does not play it again. */
    var started = !runs
        private set

    /**
     * Plays [plan] from t = 0 on [clock]; today's circle draws from
     * [circleStart] in the pencil queue. [onTear] sounds the tear as the fall
     * starts, at the lift's end (U4.4), unless a touch already ended the
     * ritual. With "Quitar animaciones" the ritual doesn't play: the page
     * sounds the tear at the cut to the new number instead ([tearsAtCut]).
     */
    suspend fun play(
        clock: MotionClock,
        plan: RitualPlan,
        circleStart: Long?,
        onTear: () -> Unit = { AppSounds.play(AppSound.TEAR) },
    ) {
        started = true
        try {
            coroutineScope {
                if (plan.tear) {
                    launch {
                        clock.until(RitualTiming.START_MS)
                        lift.animateTo(1f, tween(RitualTiming.LIFT_MS.toInt(), easing = LiftEasing))
                    }
                    launch {
                        clock.until(RitualTiming.START_MS + RitualTiming.LIFT_MS)
                        if (!ended) onTear()
                        fall.animateTo(1f, tween(RitualTiming.FALL_MS.toInt(), easing = FallEasing))
                    }
                    launch {
                        clock.until(RitualTiming.START_MS + RitualTiming.FADE_DELAY_MS)
                        sheetAlpha.animateTo(0f, tween(RitualTiming.FADE_MS.toInt(), easing = LinearEasing))
                        sheetGone = true
                    }
                } else {
                    sheetGone = true
                }
                val unlockAt = plan.unlockAt
                if (unlockAt != null) {
                    val unlock = listOf(
                        launch {
                            clock.until(unlockAt)
                            lock.animateTo(0f, tween(RitualTiming.LOCK_FADE_MS.toInt(), easing = FallEasing))
                        },
                        launch {
                            clock.until(unlockAt)
                            solid.animateTo(1f, tween(RitualTiming.FILL_MS.toInt(), easing = FillEasing))
                        },
                    )
                    launch {
                        unlock.joinAll()
                        unlocked = true
                    }
                } else {
                    unlocked = true
                }
                clock.until(ritualEnd(plan, circleStart))
            }
        } finally {
            // Leaving mid-ritual: the next screen shows today at rest.
            withContext(NonCancellable) { finish() }
        }
    }

    /**
     * Jumps to the end state, as a touch does: the finger is never blocked, so
     * the touch is handled at once and nothing waits for the ritual. A touch
     * before it starts leaves nothing to play.
     */
    suspend fun finish() {
        started = true
        lift.snapTo(1f)
        fall.snapTo(1f)
        sheetAlpha.snapTo(0f)
        lock.snapTo(0f)
        solid.snapTo(1f)
        circle.finish()
        sheetGone = true
        unlocked = true
        ended = true
    }
}
