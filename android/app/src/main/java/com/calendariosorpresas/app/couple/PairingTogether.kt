package com.calendariosorpresas.app.couple

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.Haptics
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.scaledDelay
import kotlinx.coroutines.delay
import java.time.MonthDay

/** The motion index's standard curve (STD). */
private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * P5, on both phones (U3.4; board Entrar-Espera): the couple's two [pages],
 * the partner's dashed sheet filling in ([TogetherTiming]); when it is full,
 * [partnerSheetFilled] and «¡Ya están juntos!» (81 A); then, after the
 * hold, [onDone] loads the calendars. With «Quitar animaciones» the sheet is
 * full at once and the hold stays.
 */
@Composable
internal fun TogetherPage(pages: List<MonthDay?>, onDone: () -> Unit) {
    val animate = remember { animatorsEnabled() }
    val haptics = rememberHaptics()
    val latestHaptics by rememberUpdatedState(haptics)
    val latestDone by rememberUpdatedState(onDone)
    val fill = remember { Animatable(if (animate) 0f else 1f) }
    var together by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (animate) {
            scaledDelay(TogetherTiming.FILL_START_MS)
            fill.animateTo(1f, tween(TogetherTiming.FILL_MS, easing = Standard))
        }
        partnerSheetFilled(latestHaptics)
        together = true
        // Reading time, not motion: it stays with «Quitar animaciones».
        delay(TogetherTiming.HOLD_MS)
        latestDone()
    }

    PairingPages(pages = pages, partnerFill = fill.value, modifier = Modifier.padding(top = 16.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 40.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (together) Title(TOGETHER)
    }
}

/**
 * P5's "filled" moment, the one point where the partner's sheet is full, on
 * both phones: CONFIRM fires here. T9 adds the pairing chime here too, with
 * the same CONFIRM (U4.4, event 5); no sound plays yet.
 */
internal fun partnerSheetFilled(haptics: Haptics) {
    haptics.perform(Haptic.CONFIRM)
}
