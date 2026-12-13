package com.calendariosorpresas.app.couple

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.auth.DatePage
import com.calendariosorpresas.app.auth.drawn
import com.calendariosorpresas.app.ui.picker.MonthDayPicker
import com.calendariosorpresas.app.ui.picker.PickerMode
import com.calendariosorpresas.app.ui.picker.formatPickerDate
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import java.time.MonthDay

/**
 * The two birthday pages of P5 (board Entrar-Espera), [pages] as
 * [pairingPages] orders them. The second one, the partner's, is a dashed
 * outline that fills in as [partnerFill] goes from 0 to 1 (the dashed page
 * fades out as the filled one fades in); a page whose birthday is unknown
 * stays a dashed outline with no date. A drawing only: the title under it
 * says the couple is together.
 */
@Composable
internal fun PairingPages(pages: List<MonthDay?>, partnerFill: Float, modifier: Modifier = Modifier) {
    if (pages.size < 2) return
    val (first, second) = pages
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            if (first != null) {
                PairPage(first, Modifier.weight(1f).rotate(-2f))
            } else {
                BlankPage(null, Modifier.weight(1f).fillMaxHeight().rotate(-2f).alpha(0.85f))
            }
            val fill = if (second != null) partnerFill.coerceIn(0f, 1f) else 0f
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .rotate(2f),
            ) {
                if (fill < 1f) BlankPage(second, Modifier.fillMaxSize().alpha(0.85f * (1f - fill)))
                if (fill > 0f && second != null) PairPage(second, Modifier.alpha(fill))
            }
        }
    }
}

@Composable
private fun PairPage(day: MonthDay, modifier: Modifier) {
    DatePage(
        month = pageMonth(day),
        number = day.dayOfMonth.toString(),
        sheetHeight = 150.dp,
        numberSize = 78.dp,
        numberColor = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

/** The partner's page before they join: a dashed outline with the number outlined, or empty with no [day]. */
@Composable
private fun BlankPage(day: MonthDay?, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = with(LocalDensity.current) { 1.5.dp.toPx() }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.drawBehind {
            val stroke = 2.dp.toPx()
            drawRoundRect(
                color = muted.copy(alpha = 0.55f),
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                ),
            )
        },
    ) {
        if (day != null) {
            Text(
                text = pageMonth(day),
                style = MaterialTheme.typography.labelSmall.drawn(10.dp, letterSpacing = 2.5.dp),
                color = muted.copy(alpha = 0.7f),
            )
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.displayLarge.drawn(78.dp).copy(drawStyle = Stroke(width = outline)),
                color = muted.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * The user's own birthday on P1 and P4 (U2.4, A1 and A16: inline, under the
 * screen's question line): the month-day picker in its birthday mode, on its
 * result when [birthday] is already chosen. [onChosen] gets the choice at the
 * circle's close (D1's end, with CONFIRM), when the screen's button enables.
 */
@Composable
internal fun BirthdayPicker(birthday: MonthDay?, onChosen: (MonthDay) -> Unit) {
    MonthDayPicker(
        value = birthday?.let(::formatPickerDate),
        mode = PickerMode.BIRTHDAY,
        startOnResult = birthday != null,
        onChosen = { text -> parsePickerDate(text)?.let(onChosen) },
        // Only an anniversary's result has «Quitar».
        onRemoved = {},
    )
}
