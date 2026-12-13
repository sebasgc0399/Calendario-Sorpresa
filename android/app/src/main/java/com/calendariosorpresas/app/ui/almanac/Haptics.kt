package com.calendariosorpresas.app.ui.almanac

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * The batch's haptics. A haptic answers a touch, with one exception: the
 * special day's circle confirms once when it closes (answer 63). They fire
 * with "Quitar animaciones" too: it removes motion, not vibration.
 */
enum class Haptic {
    /** A finger down on something that opens (a day's number, «Abrir la sorpresa», «Girar»). */
    PRESS,

    /** The finger lifted inside it. */
    RELEASE,

    /** A first open landed, the roulette stopped, an idea's ink landed, the special circle closed. */
    CONFIRM,

    /** A drag crossed its threshold. */
    THRESHOLD_ON,

    /** A drag crossed back. */
    THRESHOLD_OFF,
}

/**
 * The platform constant for [haptic] on API level [sdk], with the fallbacks
 * the motion specs fixed for minSdk 26 (abrir-dia, celebración); null where
 * there is none.
 */
fun hapticConstant(haptic: Haptic, sdk: Int): Int? = when (haptic) {
    Haptic.PRESS -> HapticFeedbackConstants.VIRTUAL_KEY
    Haptic.RELEASE -> if (sdk >= 27) HapticFeedbackConstants.VIRTUAL_KEY_RELEASE else null
    Haptic.CONFIRM -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Haptic.THRESHOLD_ON ->
        if (sdk >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CONTEXT_CLICK
    Haptic.THRESHOLD_OFF ->
        if (sdk >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE else HapticFeedbackConstants.CLOCK_TICK
}

/** Below this, a segment crossing is "frequent" (the roulette above 1200 deg/s). */
private const val FREQUENT_MS = 50L

/**
 * The roulette's ticks, one per segment boundary crossed (ruleta, haptics).
 * From API 34, a crossing within 50 ms of the last is a frequent tick. Below
 * it, every tick is a clock tick (the platform's, since compat would click),
 * and ticks stay at least 50 ms apart.
 */
class SegmentTicker(private val sdk: Int = Build.VERSION.SDK_INT) {
    private var lastCrossing: Long? = null
    private var lastTick: Long? = null

    /** The constant to play for a crossing at [nowMs], or null to stay silent. */
    fun onCrossing(nowMs: Long): Int? {
        val sinceCrossing = lastCrossing?.let { nowMs - it }
        lastCrossing = nowMs
        if (sdk >= 34) {
            return if (sinceCrossing != null && sinceCrossing < FREQUENT_MS) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.SEGMENT_TICK
            }
        }
        val sinceTick = lastTick?.let { nowMs - it }
        if (sinceTick != null && sinceTick < FREQUENT_MS) return null
        lastTick = nowMs
        return HapticFeedbackConstants.CLOCK_TICK
    }
}

/** Plays haptics on [view]; nothing plays when the person turned touch feedback off. */
class Haptics(private val view: View) {
    fun perform(haptic: Haptic) {
        hapticConstant(haptic, Build.VERSION.SDK_INT)?.let { view.performHapticFeedback(it) }
    }

    /** A segment crossing at [nowMs] (for example `SystemClock.uptimeMillis()`), through [ticker]. */
    fun tick(ticker: SegmentTicker, nowMs: Long) {
        ticker.onCrossing(nowMs)?.let { view.performHapticFeedback(it) }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
