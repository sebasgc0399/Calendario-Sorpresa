package com.calendariosorpresas.app.surprises

import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What the screen does for a [RouletteDraw]: the wheel's motion, then the reveal or the error. */
internal interface RouletteStage {
    /** The wheel's angular velocity now, in deg/s (clockwise positive). */
    val omega: Float

    /**
     * Turns the wheel from a release at [omega] in [dir] onto [target]'s
     * segment (R3k's kick when slow, R3's landing) and returns at the stop,
     * with R4's settle and R5a's spotlight running on.
     */
    suspend fun land(omega: Float, dir: Float, target: SurpriseType)

    /** [type] stands: the result line (R5b), its flight into the day header (R5d), then the editor. */
    suspend fun reveal(type: SurpriseType)

    /** [type] is on the wheel but could not be saved: the result line, the error and «Reintentar». */
    suspend fun failed(type: SurpriseType)
}

/**
 * One draw of the roulette ("lo que sale es ley"). The outcome is decided
 * once, when the wheel is released, and [save]d at once while the wheel lands
 * on it. «Reintentar» saves the same outcome again and leaves the wheel where
 * it stopped. A type already stored wins ([saveSurpriseType]): the wheel then
 * lands on that one instead, from the speed it has.
 *
 * [save] returns the type that stands, or null when it could not be saved.
 * [pick] decides the outcome, at random among the six types.
 */
internal class RouletteDraw(
    private val save: suspend (SurpriseType) -> SurpriseType?,
    private val pick: () -> SurpriseType = { SurpriseType.entries.random() },
) {
    /** The outcome on the wheel; null until the wheel is released. */
    var outcome: SurpriseType? = null
        private set

    private var dir = 1f

    /** Decides the outcome, saves it and lands the wheel on it; the wheel spins once. */
    suspend fun spin(stage: RouletteStage, omega: Float, dir: Float) {
        if (outcome != null) return
        val drawn = pick()
        outcome = drawn
        this.dir = dir
        coroutineScope {
            val saving = async { save(drawn) }
            var landing = launch { stage.land(omega, dir, drawn) }
            val stands = saving.await()
            if (stands != null && stands != drawn) {
                val now = stage.omega
                landing.cancelAndJoin()
                outcome = stands
                landing = launch { stage.land(now, dir, stands) }
            }
            landing.join()
            settle(stage, stands)
        }
    }

    /** Saves the same outcome again, without moving the wheel (unless a stored type wins). */
    suspend fun retry(stage: RouletteStage) {
        val drawn = outcome ?: return
        val stands = save(drawn)
        if (stands != null && stands != drawn) {
            outcome = stands
            stage.land(0f, dir, stands)
        }
        settle(stage, stands)
    }

    private suspend fun settle(stage: RouletteStage, stands: SurpriseType?) {
        if (stands != null) stage.reveal(stands) else stage.failed(checkNotNull(outcome))
    }
}
