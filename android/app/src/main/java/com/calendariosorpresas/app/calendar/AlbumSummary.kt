package com.calendariosorpresas.app.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.glyph
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")
private val monthOnlyFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

/** The board's columns for «Lo que guardó …». */
private const val TALLY_COLUMNS = 4

/** One line of «Lo que guardó …»: how many days held [type], or were left empty when [type] is null. */
internal data class AlbumTally(val type: SurpriseType?, val count: Int)

/**
 * «Lo que guardó diciembre» (board Album-Mes): how many of [days] held each type,
 * as [types] gives it by day id, in [SurpriseType]'s order, then how many were
 * left empty and cost an X ([CalendarDay.costAnX]), the count the ✕ stands
 * beside. A grace month's empty day cost no X, so it counts nowhere, as the
 * user chose. A kind the month did not hold is left out, and so is a day whose
 * type is unknown: it counts nowhere either.
 */
internal fun albumTallies(days: List<CalendarDay>, types: Map<String, SurpriseType>): List<AlbumTally> {
    val held = days.filter { it.emptyAt == null }.mapNotNull { types[it.id] }.groupingBy { it }.eachCount()
    val empty = days.count { it.costAnX }
    return (SurpriseType.entries.map { AlbumTally(it, held[it] ?: 0) } + AlbumTally(null, empty))
        .filter { it.count > 0 }
}

/**
 * The month's tallies for «Lo que guardó …», or none when its count would be
 * partial and pass for the month's: while the surprises load ([reading] null),
 * when the days failed to load ([daysFailed]), or when a surprise could not be
 * read ([DayFillReading.complete]), as for a member who owes their partner.
 */
internal fun monthTallies(days: List<CalendarDay>, daysFailed: Boolean, reading: DayFillReading?): List<AlbumTally> =
    if (reading == null || daysFailed || !reading.complete) {
        emptyList()
    } else {
        albumTallies(days, reading.fills.mapValues { it.value.type })
    }

/** The kind's name for a tally of [count] ("mensajes", "1 foto"); null [type] is the empty days ("vacíos"). */
internal fun tallyLabel(type: SurpriseType?, count: Int): String {
    val noun = type?.label?.lowercase(spanish) ?: "vacío"
    return if (count == 1) noun else "${noun}s"
}

/** A day's type as the album speaks it, with its article ("un mensaje", "una foto"). */
internal fun spokenType(type: SurpriseType): String {
    val article = when (type) {
        SurpriseType.PHOTO -> "una"
        SurpriseType.MESSAGE, SurpriseType.VIDEO, SurpriseType.VOUCHER, SurpriseType.AUDIO, SurpriseType.CHALLENGE -> "un"
    }
    return "$article ${type.label.lowercase(spanish)}"
}

/** The summary's title: «Lo que guardó diciembre». */
internal fun albumSummaryTitle(month: YearMonth): String = "Lo que guardó ${monthOnlyFormat.format(month)}"

/**
 * «Lo que guardó …» under the month's grid (board Album-Mes): a heading, then
 * [tallies] four to a row, each its count over its glyph and name, with the
 * pencil ✕ for the empty days. Each tally is spoken whole ("8 mensajes").
 */
@Composable
internal fun AlbumSummary(month: YearMonth, tallies: List<AlbumTally>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = albumSummaryTitle(month),
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = 22.8.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(bottom = 12.dp)
                .semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tallies.chunked(TALLY_COLUMNS).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { TallyItem(it, Modifier.weight(1f)) }
                    repeat(TALLY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TallyItem(tally: AlbumTally, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dash = colors.onSurfaceVariant.copy(alpha = 0.35f)
    val label = tallyLabel(tally.type, tally.count)
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clearAndSetSemantics { contentDescription = "${tally.count} $label" }
            .drawBehind {
                drawLine(
                    color = dash,
                    start = Offset.Zero,
                    end = Offset(0f, size.height),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
                )
            }
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Text(
            text = "${tally.count}",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 26.sp),
            color = colors.onBackground,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val glyph = Modifier.size(14.dp)
            if (tally.type != null) {
                Icon(painter = painterResource(tally.type.glyph), contentDescription = null, tint = colors.primary, modifier = glyph)
            } else {
                // The board's ✕ here is twice the grid's stroke on a 14 dp box: the kit's heavier X.
                PencilMark(PencilAsset.BOX_X, color = colors.primary, modifier = glyph)
            }
            // The board's 13 sp fits a 412 dp screen; on a narrower one «mensajes» shrinks
            // a little rather than splitting mid-word.
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 13.sp),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
            )
        }
    }
}
