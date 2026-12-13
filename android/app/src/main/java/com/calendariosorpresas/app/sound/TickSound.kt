package com.calendariosorpresas.app.sound

import android.os.Build
import com.calendariosorpresas.app.ui.almanac.SegmentTicker

/** U4.4, event 1: the tick's SoundPool rate by peg index mod 6. Deterministic, the same every turn. */
private val TICK_RATES = floatArrayOf(1.00f, 0.97f, 1.02f, 0.99f, 1.03f, 0.98f)

/** The roulette tick's rate when the wheel crosses [peg]. */
fun tickRate(peg: Int): Float = TICK_RATES[Math.floorMod(peg, TICK_RATES.size)]

/**
 * The roulette's tick sound for one spin: one per peg crossing that passes
 * the haptic's 50 ms gate (ruleta SPEC, haptics). The gate is the haptic's
 * own [SegmentTicker] as it runs below API 34, where it skips a crossing
 * within 50 ms of its last tick: there a crossing skipped for touch is
 * skipped for sound, and on every level the sound's ticks stay at least
 * 50 ms apart.
 */
class TickSound {
    private val gate = SegmentTicker(sdk = Build.VERSION_CODES.O)

    /** The rate to play a crossing of [peg] at [nowMs] (the haptic's clock), or null to stay silent. */
    fun onCrossing(peg: Int, nowMs: Long): Float? = gate.onCrossing(nowMs)?.let { tickRate(peg) }
}
