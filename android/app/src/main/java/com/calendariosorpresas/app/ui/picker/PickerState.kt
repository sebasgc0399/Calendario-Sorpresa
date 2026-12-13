package com.calendariosorpresas.app.ui.picker

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate as animateValue
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.MonthDay

/** What the picker tells the outside: the circle's `CONFIRM`, a date [chosen] at D1's end, an anniversary [removed]. */
internal class PickerEvents(
    val confirm: () -> Unit,
    val chosen: (MonthDay) -> Unit,
    val removed: () -> Unit,
)

/**
 * The picker's state and its sequence (selector-cumple §1-§6), run in
 * [scope]: the view at rest or the one a [move] heads for ([rest]), the
 * move's play time ([ms] from its lift), the [saved] date, and the page's
 * [mark] with its [circle] and the [fading] one it replaced. A tap its part
 * does not take now ([takesTouches]) does nothing. With [animate] false
 * («Quitar animaciones») every move is a cut and the circle is whole at the
 * lift; the hold stays (A11).
 */
@Stable
internal class PickerState(
    initial: PickerView,
    saved: MonthDay?,
    private val scope: CoroutineScope,
    private val events: PickerEvents,
    var animate: Boolean,
) {
    /** The view at rest, or the one the running move heads for. */
    var rest: PickerView by mutableStateOf(initial)
        private set

    /** The move running, or null at rest. */
    var move: PickerMove? by mutableStateOf(null)
        private set

    /** The date chosen last, or the one the picker opened with. */
    var saved: MonthDay? by mutableStateOf(saved)
        private set

    /** «Quitar» was tapped: the screen is closing, and nothing takes touches any more. */
    var removed: Boolean by mutableStateOf(false)
        private set

    /** The day circled on the page shown. */
    var mark: Int? by mutableStateOf((initial as? PickerView.Page)?.let { pageMark(it.month, saved) })
        private set

    /** The mark's circle, 0 to 1. */
    var circle: Float by mutableFloatStateOf(if (mark != null) 1f else 0f)
        private set

    /** The day whose circle fades out as the mark moved (90 ms), until it has. */
    var fading: Int? by mutableStateOf(null)
        private set

    /** The fading circle as far as it was drawn when the mark moved. */
    var fadingCircle: Float by mutableFloatStateOf(0f)
        private set

    /** The fading circle's opacity. */
    var fadingAlpha: Float by mutableFloatStateOf(0f)
        private set

    /** The running move's play time, ms from its lift. */
    var ms: Float by mutableFloatStateOf(0f)
        private set

    private var choice: Job? = null
    private var moving: Job? = null
    private var fadeJob: Job? = null
    private var seeking = false
    private var changeAfterChoice = false
    private var backAfterMove = false

    /** Whether the mark's circle is drawing or holding: a tap on it then changes nothing (A12). */
    val choosing: Boolean get() = choice?.isActive == true

    /**
     * The step caption now ([stepCaption]): it follows [rest], which each step
     * sets at its own trigger (M2's and «Cambiar»'s lift, the arrow's lift or
     * the back gesture's commit, D3's start), so a seeking gesture keeps «¿Qué
     * día?» (A21).
     */
    val caption: String? get() = stepCaption(rest)

    /** The frame to paint now. */
    fun frame(geometry: PickerGeometry): PickerFrame = pickerFrame(rest, move, ms, geometry)

    /** Whether [part] takes touches now ([takesTouches]); nothing does once «Quitar» was tapped. */
    fun takes(part: PickerPart): Boolean = !removed && takesTouches(part, rest, move)

    /** A saved date from outside (the host's value): the next page and «Cambiar» use it. */
    fun adopt(date: MonthDay?) {
        saved = date
    }

    /** M2: a lift on [month]'s sheet opens its page; the saved day's circle, on its own month, whole and still. */
    fun openMonth(month: Int) {
        if (!takes(PickerPart.GRID)) return
        showMark(pageMark(month, saved))
        start(PickerMove.OpenMonth(month))
    }

    /**
     * A lift on [day] of the page (D1-D4): its circle draws from zero while
     * the old one fades; `CONFIRM` and the choice at the circle's end; the
     * hold; then the flight to the result. The marked day during its circle
     * or hold changes nothing (A12).
     */
    fun tapDay(day: Int) {
        val page = rest as? PickerView.Page ?: return
        if (!takes(PickerPart.PAGE) || dayTap(day, mark, choosing) == DayTap.KEEP) return
        choice?.cancel()
        fade(fadingMark(day, mark))
        mark = day
        circle = if (animate) 0f else 1f
        val date = MonthDay.of(page.month, day)
        choice = scope.launch {
            if (animate) {
                animateValue(0f, 1f, animationSpec = PickerTiming.circle.tween()) { value, _ -> circle = value }
            }
            events.confirm()
            saved = date
            events.chosen(date)
            delay(PickerTiming.HOLD_MS)
            start(PickerMove.Choose(date))
        }
    }

    /**
     * M3: the arrow, or a back with no gesture: the page shrinks back into its
     * sheet. A back while the page still opens (M2, C1) waits for it to land,
     * so nothing jumps.
     */
    fun back() {
        val page = rest as? PickerView.Page ?: return
        val running = move
        if (running is PickerMove.OpenMonth || running is PickerMove.Change) {
            backAfterMove = true
            return
        }
        if (running != null && !seeking) return
        seeking = false
        endChoice()
        start(PickerMove.Back(page.month))
    }

    /** «Cambiar»: the month's page, the saved circle whole and still; during D3 it waits for the landing. */
    fun change() {
        val result = rest as? PickerView.Result ?: return
        if (!takes(PickerPart.CAMBIAR)) return
        if (move is PickerMove.Choose) {
            changeAfterChoice = true
            return
        }
        showMark(result.date.dayOfMonth)
        start(PickerMove.Change(result.date))
    }

    /**
     * «Quitar» (A17): reported at the lift, no `CONFIRM`; the screen deletes the
     * anniversary and closes back to «Tu cuenta», so the picker stays as it is
     * and takes no more touches.
     */
    fun remove() {
        if (!takes(PickerPart.QUITAR)) return
        removed = true
        events.removed()
    }

    /**
     * The back gesture at [progress] on the page at rest: M3 seeked under the
     * finger (selector-cumple §2), the page still the view until the lift.
     * Nothing moves with «Quitar animaciones».
     */
    fun seekBack(progress: Float) {
        val page = rest as? PickerView.Page ?: return
        if (!animate) return
        if (!seeking) {
            if (move != null) return
            endChoice()
            seeking = true
            moving?.cancel()
            move = PickerMove.Back(page.month)
        }
        ms = seekMs(PickerMove.Back(page.month), progress)
    }

    /** The back's commit: the rest of M3 from where the finger left it; with no progress, the arrow's back. */
    fun commitBack() {
        val seeked = move as? PickerMove.Back
        if (!seeking || seeked == null) {
            back()
            return
        }
        seeking = false
        rest = seeked.to
        val end = moveDurationMs(seeked).toFloat()
        run(seeked) { animateValue(ms, end, animationSpec = tween((end - ms).toInt(), easing = LinearEasing)) { value, _ -> ms = value } }
    }

    /** A cancelled gesture: the page grows back from where the finger left it (abrir-dia's B5x), and stays. */
    fun cancelBack() {
        val seeked = move as? PickerMove.Back ?: return
        if (!seeking) return
        seeking = false
        run(seeked) { animateValue(ms, 0f, animationSpec = tween(ms.toInt(), easing = FastOutSlowInEasing)) { value, _ -> ms = value } }
    }

    /** Waits until no choice and no move runs. */
    suspend fun idle() {
        while (true) {
            val running = listOfNotNull(choice, moving, fadeJob).filter { it.isActive }
            if (running.isEmpty()) return
            running.forEach { it.join() }
        }
    }

    /** A page's circle shown whole and still on [day], or none. */
    private fun showMark(day: Int?) {
        endChoice()
        mark = day
        circle = if (day != null) 1f else 0f
    }

    private fun endChoice() {
        choice?.cancel()
        choice = null
        fadeJob?.cancel()
        fading = null
    }

    /** [day]'s circle fades out in 90 ms from wherever it was drawn to. */
    private fun fade(day: Int?) {
        fadeJob?.cancel()
        fading = day
        if (day == null) return
        fadingCircle = circle
        fadingAlpha = if (animate) 1f else 0f
        fadeJob = scope.launch {
            if (animate) animateValue(1f, 0f, animationSpec = PickerTiming.markFade.tween()) { value, _ -> fadingAlpha = value }
            fading = null
        }
    }

    /** Starts [next] from its lift; a cut with «Quitar animaciones». */
    private fun start(next: PickerMove) {
        rest = next.to
        val duration = moveDurationMs(next)
        ms = if (animate) 0f else duration.toFloat()
        run(next) {
            if (animate) animateValue(0f, duration.toFloat(), animationSpec = tween(duration, easing = LinearEasing)) { value, _ -> ms = value }
        }
    }

    /**
     * Runs [next]'s clock in [play], then lands it: a «Cambiar» tapped during
     * D3 goes once the result is at rest, a back during M2 or C1 once the page is.
     */
    private fun run(next: PickerMove, play: suspend () -> Unit) {
        moving?.cancel()
        move = next
        moving = scope.launch {
            try {
                play()
            } finally {
                if (move === next) move = null
            }
            if (next is PickerMove.Choose && changeAfterChoice) {
                changeAfterChoice = false
                change()
            }
            if ((next is PickerMove.OpenMonth || next is PickerMove.Change) && backAfterMove) {
                backAfterMove = false
                back()
            }
        }
    }
}
