package com.calendariosorpresas.app.couple

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.auth.DatePage
import com.calendariosorpresas.app.auth.drawn
import java.time.MonthDay

/**
 * The two birthday pages over the waiting and invitation screens (boards
 * Entrar-Espera and Entrar-Invitacion), [pages] as [pairingPages] orders them.
 * While [partnerJoined] is false the second one is still a dashed outline.
 * A drawing only: the title under it says who is invited.
 */
@Composable
internal fun PairingPages(pages: List<MonthDay>, partnerJoined: Boolean, modifier: Modifier = Modifier) {
    if (pages.size < 2) return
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
            PairPage(pages[0], Modifier.weight(1f).rotate(-2f))
            if (partnerJoined) {
                PairPage(pages[1], Modifier.weight(1f).rotate(2f))
            } else {
                BlankPage(
                    pages[1],
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .rotate(2f)
                        .alpha(0.85f),
                )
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

/** The partner's page before they join: a dashed outline with the number outlined. */
@Composable
private fun BlankPage(day: MonthDay, modifier: Modifier) {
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

/**
 * The inviter's birthday, one page per option (board Entrar-Invitar): a radio
 * group whose options read as their caption ("7 de abril"); the chosen page's
 * number is circled in pencil.
 */
@Composable
internal fun BirthdayChoice(
    birthdays: List<MonthDay>,
    selected: MonthDay?,
    onSelect: (MonthDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        birthdays.forEachIndexed { index, option ->
            val chosen = option == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(option) }),
            ) {
                DatePage(
                    month = pageMonth(option),
                    number = option.dayOfMonth.toString(),
                    sheetHeight = 104.dp,
                    numberSize = 58.dp,
                    numberColor = if (chosen) colors.primary else colors.onSurfaceVariant,
                    gap = 2.dp,
                    numberModifier = if (chosen) Modifier.pencilCircle(colors.primary) else Modifier,
                    modifier = Modifier.rotate(if (index % 2 == 0) -1.5f else 1.5f),
                )
                Text(
                    text = birthdayLabel(option),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (chosen) colors.onSurface else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

/** The board's pencil ring, 92 by 78 around the number (its path in hundredths of that box). */
private fun Modifier.pencilCircle(color: Color) = drawBehind {
    val width = 92.dp.toPx()
    val height = 78.dp.toPx()
    val left = (size.width - width) / 2
    val top = (size.height - height) / 2
    fun x(at: Float) = left + width * at / 100f
    fun y(at: Float) = top + height * at / 100f
    val ring = Path().apply {
        moveTo(x(50f), y(8f))
        cubicTo(x(78f), y(7f), x(93f), y(26f), x(92f), y(50f))
        cubicTo(x(91f), y(77f), x(71f), y(93f), x(47f), y(92f))
        cubicTo(x(22f), y(91f), x(7f), y(72f), x(8f), y(48f))
        cubicTo(x(9f), y(26f), x(27f), y(9f), x(56f), y(11f))
    }
    drawPath(ring, color.copy(alpha = 0.92f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
}
