package com.calendariosorpresas.app.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.glyph
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilPen
import com.calendariosorpresas.app.ui.almanac.rememberPencilPaths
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
 * words ("1 de diciembre, abierto: un mensaje", "7 de diciembre: quedó vacío"):
 * its date, the name of the [special] day it is (the couple's name for one of
 * their own dates, answer 102), whether it is still closed ([locked]), and
 * whether it was left empty or, once its [type] is known, what it held.
 */
internal fun albumDayDescription(day: CalendarDay, special: SpecialDay?, locked: Boolean, type: SurpriseType? = null): String {
    val name = listOfNotNull(dayFormat.format(day.date), special?.name, if (locked) "cerrado" else null).joinToString(", ")
    return when {
        day.leftEmpty -> "$name: quedó vacío"
        type != null && !locked -> "$name, abierto: ${spokenType(type)}"
        else -> name
    }
}

/**
 * One ended month's grid (board Album-Mes): ruled weeks, every day open, a
 * special day's number in the accent, each day's type glyph under its number
 * once [types] holds it (they load after the grid, which never waits for them),
 * and the days left empty in the muted tone, crossed with the pencil ✕ when they
 * cost an X ([CalendarDay.costAnX]): a grace month's empty day shows no ✕
 * (front A's S25, «Sí, sin la ✕ en los dos»).
 */
@Composable
internal fun AlbumGrid(
    calendar: Calendar,
    days: List<CalendarDay>,
    isBuilder: Boolean,
    now: Instant,
    dates: CoupleDates,
    onDayClick: (CalendarDay) -> Unit,
    modifier: Modifier = Modifier,
    types: Map<String, SurpriseType> = emptyMap(),
) {
    val colors = MaterialTheme.colorScheme
    val rule = colors.onSurfaceVariant.copy(alpha = 0.28f)
    val month = calendar.month()
    val leading = leadingBlanks(month)
    val trailing = (7 - (leading + days.size) % 7) % 7
    val cells: List<CalendarDay?> = List(leading) { null } + days + List(trailing) { null }
    Column(modifier = modifier.fillMaxWidth()) {
        AlbumWeekdays()
        Column(
            modifier = Modifier.drawBehind {
                drawRect(rule, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            },
        ) {
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AlbumWeekHeight)
                        .drawBehind { drawRect(rule, Offset.Zero, Size(size.width, 1.dp.toPx())) },
                ) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            // This check only drives the UI; the real lock lives in firestore.rules.
                            day?.let {
                                AlbumDayCell(
                                    day = it,
                                    special = specialDayOn(it.date, dates),
                                    type = types[it.id],
                                    locked = !isBuilder && it.unlockAt.isAfter(now),
                                    onClick = { onDayClick(it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A week's row in the album's grid (board Album-Mes). */
private val AlbumWeekHeight = 64.dp

/** L to D over the album's grid, Sunday in the palette's primary, as on the board; each one's full name for a screen reader. */
@Composable
private fun AlbumWeekdays() {
    val colors = MaterialTheme.colorScheme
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
                color = if (index == weekdays.lastIndex) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = name },
            )
        }
    }
}

/**
 * The month's grid while its days load (UX batch S4): the weekdays, then
 * ruled weeks with a block in each day's place, still and in the rule ink.
 * TalkBack hears [spoken], as it heard the text before the skeleton.
 */
@Composable
internal fun AlbumGridSkeleton(spoken: String, modifier: Modifier = Modifier) {
    val ink = skeletonInk()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        AlbumWeekdays()
        repeat(SKELETON_WEEKS) { SkeletonWeek(ink, height = AlbumWeekHeight) }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ink),
        )
    }
}

/**
 * A day of the grid: its number and, once known, its [type]'s glyph under it
 * (the glyph's room is kept while the type loads, so the number does not move);
 * an empty day only its number, with the kit's pencil ✕ when it cost an X, drawn
 * whole and still: the album shows past marks.
 */
@Composable
private fun AlbumDayCell(day: CalendarDay, special: SpecialDay?, type: SurpriseType?, locked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = albumDayDescription(day, special, locked, type)
    val number = when {
        day.leftEmpty || locked -> colors.onSurfaceVariant
        special != null -> colors.tertiary
        else -> colors.onBackground
    }
    val pencil = colors.primary
    val paths = rememberPencilPaths(PencilAsset.GRID_X)
    val pen = remember { PencilPen() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clickable(role = SemanticsRole.Button, onClick = onClick)
            .semantics { contentDescription = description }
            // As the calendar's days: a touch target at least 48 dp wide, past the 45.7 dp a 360 dp phone gives a cell (UX S6, K7).
            .minimumInteractiveComponentSize()
            .drawWithContent {
                drawContent()
                if (day.costAnX) {
                    // The board's box: 11 dp in from the sides, 9 dp from the rules.
                    inset(horizontal = 11.dp.toPx(), vertical = 9.dp.toPx()) {
                        pen.draw(this, paths, pencil, alpha = 0.9f) { 1f }
                    }
                }
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.clearAndSetSemantics {},
        ) {
            Text(
                text = "${day.number}",
                style = AlmanacType.dayNumber,
                color = number,
                maxLines = 1,
            )
            if (!day.leftEmpty) {
                val glyph = Modifier.size(12.dp)
                if (type != null) {
                    Icon(painter = painterResource(type.glyph), contentDescription = null, tint = pencil, modifier = glyph)
                } else {
                    Spacer(glyph)
                }
            }
        }
    }
}
