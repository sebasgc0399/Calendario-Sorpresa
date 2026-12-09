package com.calendariosorpresas.app.ui.almanac

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToLong

/** Every pencil draw-on: a hand that speeds up and slows down (the motion index's material rules). */
val PencilEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** [ms] under the animator duration [scale]: 0 when "Quitar animaciones" is on. */
fun scaledMillis(ms: Long, scale: Float): Long = (ms * scale).roundToLong()

/**
 * Waits [ms] under the screen's animator duration scale. Compose scales its
 * animations but not `delay()`, so the batch's read delays and staggers go
 * through here (x-lapiz, ritual, sorpresa).
 */
suspend fun scaledDelay(ms: Long) {
    val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val wait = scaledMillis(ms, scale)
    if (wait > 0) delay(wait)
}

/**
 * Whether animations run: false with "Quitar animaciones". A new mark then
 * starts complete, so not even one frame lacks it (x-lapiz, "Quitar
 * animaciones").
 */
fun animatorsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()
