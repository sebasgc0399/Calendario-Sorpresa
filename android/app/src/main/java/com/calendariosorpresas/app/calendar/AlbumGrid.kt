package com.calendariosorpresas.app.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.semantics.Role as SemanticsRole

private val spanish = Locale.forLanguageTag("es")
private val dayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)

/** Monday-first weekday header, as on the calendar: initial and full name for screen readers. */
private val weekdays = listOf(
    "L" to "lunes",
    "M" to "martes",
    "X" to "miércoles",
    "J" to "jueves",
    "V" to "viernes",
    "S" to "sábado",
    "D" to "domingo",
)

/**
 * What a screen reader hears for a day of the album's grid, in the board's
 * words ("7 de diciembre: quedó vacío"): its date, its occasion ([special]),
 * whether it is still closed ([locked]), and whether it was left empty.
 */
internal fun albumDayDescription(day: CalendarDay, special: String?, locked: Boolean): String {
    val name = listOfNotNull(dayFormat.format(day.date), special, if (locked) "cerrado" else null).joinToString(", ")
    return if (day.emptyAt != null) "$name: quedó vacío" else name
}

/**
 * One ended month's grid (board Album-Mes): ruled weeks, every day open, a
 * special day's number in the accent, and the days left empty in the muted
 * tone, crossed with the pencil ✕ when they cost an X ([CalendarDay.costAnX]):
 * a grace month's empty day shows no ✕ (front A's S25, «Sí, sin la ✕ en los dos»).
 */
@Composable
internal fun AlbumGrid(
    calendar: Calendar,
    days: List<CalendarDay>,
    isBuilder: Boolean,
    now: Instant,
    onDayClick: (CalendarDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val rule = colors.onSurfaceVariant.copy(alpha = 0.28f)
    val month = calendar.month()
    val leading = leadingBlanks(month)
    val trailing = (7 - (leading + days.size) % 7) % 7
    val cells: List<CalendarDay?> = List(leading) { null } + days + List(trailing) { null }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 6.dp),
        ) {
            weekdays.forEachIndexed { index, (initial, name) ->
                Text(
                    text = initial,
                    style = AlmanacType.weekday,
                    textAlign = TextAlign.Center,
                    // Sunday in the palette's primary, as on the board.
                    color = if (index == weekdays.lastIndex) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = name },
                )
            }
        }
        Column(
            modifier = Modifier.drawBehind {
                drawRect(rule, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            },
        ) {
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .drawBehind { drawRect(rule, Offset.Zero, Size(size.width, 1.dp.toPx())) },
                ) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            // This check only drives the UI; the real lock lives in firestore.rules.
                            day?.let { AlbumDayCell(it, locked = !isBuilder && it.unlockAt.isAfter(now), onClick = { onDayClick(it) }) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumDayCell(day: CalendarDay, locked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val special = specialDayOn(day.date)
    val description = albumDayDescription(day, special?.occasion?.title, locked)
    val number = when {
        day.emptyAt != null || locked -> colors.onSurfaceVariant
        special != null -> colors.tertiary
        else -> colors.onBackground
    }
    val pencil = colors.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clickable(role = SemanticsRole.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .drawWithContent {
                drawContent()
                if (day.costAnX) {
                    val inset = Offset(11.dp.toPx(), 9.dp.toPx())
                    drawPencilX(
                        color = pencil.copy(alpha = 0.9f),
                        strokeWidth = 2.5.dp.toPx(),
                        topLeft = inset,
                        size = Size(size.width - 2 * inset.x, size.height - 2 * inset.y),
                    )
                }
            },
    ) {
        Text(
            text = "${day.number}",
            style = AlmanacType.dayNumber,
            color = number,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * The boards' ✕ ("M14 16 C30 32 52 58 86 84 M84 14 C62 36 40 58 16 86" on a
 * 100 by 100 box), stretched over [size] at [topLeft] as the boards stretch it.
 * A plain stroke: the pencil's grain and its drawing are the pencil kit's (T2).
 */
internal fun DrawScope.drawPencilX(color: Color, strokeWidth: Float, topLeft: Offset, size: Size) {
    fun x(at: Float) = topLeft.x + size.width * at / 100f
    fun y(at: Float) = topLeft.y + size.height * at / 100f
    val path = Path().apply {
        moveTo(x(14f), y(16f))
        cubicTo(x(30f), y(32f), x(52f), y(58f), x(86f), y(84f))
        moveTo(x(84f), y(14f))
        cubicTo(x(62f), y(36f), x(40f), y(58f), x(16f), y(86f))
    }
    drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
}
