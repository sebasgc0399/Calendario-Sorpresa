package com.calendariosorpresas.app.couple

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.calendariosorpresas.app.sound.AppSound
import com.calendariosorpresas.app.sound.AppSounds
import com.calendariosorpresas.app.ui.almanac.AccelerateEasing
import com.calendariosorpresas.app.ui.almanac.DecelerateEasing
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.Haptics
import com.calendariosorpresas.app.ui.almanac.StandardEasing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.time.MonthDay

/** «¡Ya están juntos!», in the board's heading's place: 48 dp under the sheets. */
private val WordsTop = 48.dp

/**
 * P5, «¡Ya están juntos!», on both phones (U3.4; emparejar SPEC, J1-J7 and
 * P5-A1 to A3): the couple's two [pages], the joiner's sheet on the right
 * filling in. t0 waits until the screen is in front, so a pairing that
 * completes in the background plays on the next resume; [onStart] then sets
 * the couple's seen flag. The [arrival] decides the way in: the inviter's
 * [waitingCopy] (P2) leaves at J1, the joiner's P5 fades in from P4. At J4,
 * [togetherLanded] fires once; a back skips ahead to J7 (with no landing when
 * it comes before it), and J7 fades P5 out before [onDone] loads the
 * calendars. With «Quitar animaciones» everything cuts at t0 and the hold
 * stays.
 */
@Composable
internal fun TogetherPage(
    pages: List<MonthDay?>,
    arrival: TogetherArrival,
    onStart: () -> Unit,
    onDone: () -> Unit,
    waitingCopy: (@Composable () -> Unit)? = null,
) {
    val animate = remember { animatorsEnabled() }
    val haptics = rememberHaptics()
    val latestHaptics by rememberUpdatedState(haptics)
    val latestStart by rememberUpdatedState(onStart)
    val latestDone by rememberUpdatedState(onDone)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()

    val landing = remember {
        TogetherLanding {
            togetherLanded(
                confirm = { latestHaptics.perform(Haptic.CONFIRM) },
                chime = { AppSounds.play(AppSound.PAIRING) },
            )
        }
    }
    // The joiner's P5 comes in over P4's fade-out; J7 takes it out.
    val shown = remember { Animatable(if (arrivalMs(arrival, animate) > 0) 0f else 1f) }
    val waiting = remember { Animatable(1f) }
    val paper = remember { Animatable(0f) }
    val ink = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    var together by remember { mutableStateOf(false) }
    var timeline by remember { mutableStateOf<Job?>(null) }
    var leaving by remember { mutableStateOf(false) }

    // J7, from the hold's end or a back: P5 out, then the calendars.
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            timeline?.cancel()
            // A back before t0 skips P5 as well: it is not offered again.
            latestStart()
            scope.launch {
                if (animate) shown.animateTo(0f, tween(TogetherTiming.OUT_MS, easing = AccelerateEasing)) else shown.snapTo(0f)
                latestDone()
            }
        }
    }

    LaunchedEffect(Unit) {
        timeline = coroutineContext.job
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        if (shown.value < 1f) shown.animateTo(1f, tween(TogetherTiming.IN_MS, easing = DecelerateEasing))
        // t0.
        latestStart()
        if (animate) {
            coroutineScope {
                if (waitingCopyLeaves(arrival)) {
                    launch { waiting.animateTo(0f, tween(TogetherTiming.WAITING_OUT_MS, easing = AccelerateEasing)) }
                }
                launch { paper.animateTo(1f, tween(TogetherTiming.PAPER_MS, easing = StandardEasing)) }
                launch {
                    ink.animateTo(
                        1f,
                        tween(TogetherTiming.INK_MS, delayMillis = TogetherTiming.INK_DELAY_MS, easing = StandardEasing),
                    )
                }
            }
        } else {
            waiting.snapTo(0f)
            paper.snapTo(1f)
            ink.snapTo(1f)
        }
        // J4, then J5's words.
        landing.land()
        together = true
        if (animate) {
            launch { words.animateTo(1f, tween(TogetherTiming.WORDS_IN_MS, easing = DecelerateEasing)) }
        } else {
            words.snapTo(1f)
        }
        // J6: reading time, a delay() that «Quitar animaciones» keeps.
        delay(TogetherTiming.HOLD_MS)
        leave()
    }

    // P5-A1: back goes straight to the calendar; before the landing, the fill cuts to its end with no CONFIRM.
    BackHandler {
        if (!leaving) {
            if (landing.back()) {
                scope.launch {
                    waiting.snapTo(0f)
                    paper.snapTo(1f)
                    ink.snapTo(1f)
                }
            }
            leave()
        }
    }

    // The words' line is kept from the start, so the centred scene does not move when they come.
    val wordsLine = with(LocalDensity.current) { MaterialTheme.typography.headlineSmall.lineHeight.toDp() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown.value },
    ) {
        // The scene centred between the header and the bottom (S4, E1).
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            PairingPages(pages = pages, paper = paper.value, ink = ink.value)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = WordsTop)
                    .heightIn(min = wordsLine)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                if (together) Title(TOGETHER, Modifier.graphicsLayer { alpha = words.value })
            }
        }
        // J1: P2's copy leaves over the scene, where it was; it is no longer read out.
        if (waitingCopy != null && waiting.value > 0f) {
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = waiting.value }
                    .clearAndSetSemantics {},
            ) {
                waitingCopy()
            }
        }
    }
}

/**
 * J4, P5's landing, the one moment the joiner's sheet is full, on both
 * phones: [confirm], the CONFIRM haptic, then [chime], the pairing chime
 * (U4.4 event 5), on the same frame and once; the chime goes through U4's
 * play gate. A back before the landing never reaches it.
 */
internal fun togetherLanded(confirm: () -> Unit, chime: () -> Unit) {
    confirm()
    chime()
}
