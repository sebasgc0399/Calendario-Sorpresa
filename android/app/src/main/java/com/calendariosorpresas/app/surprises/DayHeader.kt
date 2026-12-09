package com.calendariosorpresas.app.surprises

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The full-screen day's header, the same for both roles (boards Abrir-*,
 * Armar-Ruleta, Armar-Visto; doc L49): the day's big number, its weekday and
 * month in capitals, the type line, «★ ESPECIAL» on a special day, and a
 * hairline under it. The number and the glyph are what flies between the grid
 * and the day (abrir-dia, sorpresa): their modifier slots take the flight.
 */

private val spanish = Locale.forLanguageTag("es")

private val weekdayFormat = DateTimeFormatter.ofPattern("EEEE", spanish)

private val monthFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

/** The header glyph's size (board Abrir-Mensaje): the roulette's winner shrinks to it as it flies in. */
internal val HeaderGlyphSize = 18.dp

/** Material 3's standard (emphasized) curve: the type line's crossfade. */
private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** What the header's type line shows. */
internal sealed interface TypeLine {
    /** The type's glyph and its name ([SurpriseType.dayName]). */
    data class Known(val type: SurpriseType) : TypeLine

    /** The builder's day with no type yet: a dashed box and «Por llenar» (board Armar-Ruleta). */
    data object ToFill : TypeLine

    /**
     * No line: a recipient's day with no type known, a day left empty for good
     * (board Abrir-Estados), or the builder's day before its read when the grid
     * didn't know its type (the neutral look, as the grid's).
     */
    data object None : TypeLine
}

/**
 * What the builder's day tells the header once it is read: its saved [type]
 * (null: none saved yet) and whether it can still be filled ([fillable]).
 */
internal data class BuilderHeader(val type: SurpriseType?, val fillable: Boolean)

/**
 * The header's type line for the role ([isBuilder]) and the day's state.
 * [knownType] is the type known before the day is read (the grid's fill, or
 * the sheet's surprise). [isEmptyDay], the server left the day empty, no
 * longer changes the line: a day not yet read shows no «Por llenar» anyway,
 * and a read one says itself whether it can still be filled.
 *
 * The recipient sees the [openedType] (the surprise just read) or else the
 * [knownType], and no line without one. The builder sees the type its day
 * read and saved ([builderRead]), which only a confirmed save fills (L22);
 * with no type, «Por llenar», unless the day can no longer be filled. Before
 * the read (loading, a failed read, or a configuration change that reopened
 * the day), the builder sees the [knownType], and no line without one: a day
 * whose type isn't read yet doesn't claim «Por llenar».
 */
@Suppress("UNUSED_PARAMETER") // isEmptyDay: kept for the callers; see above.
internal fun dayTypeLine(
    isBuilder: Boolean,
    knownType: SurpriseType?,
    isEmptyDay: Boolean = false,
    builderRead: BuilderHeader? = null,
    openedType: SurpriseType? = null,
): TypeLine {
    if (!isBuilder) return (openedType ?: knownType)?.let { TypeLine.Known(it) } ?: TypeLine.None
    if (builderRead == null) return knownType?.let { TypeLine.Known(it) } ?: TypeLine.None
    return when {
        builderRead.type != null -> TypeLine.Known(builderRead.type)
        builderRead.fillable -> TypeLine.ToFill
        else -> TypeLine.None
    }
}

/** The header number's colour. */
internal enum class HeaderTone { PRIMARY, INK, MUTED }

/**
 * The boards' rule for the header number (sorpresa SPEC, "The day's header
 * colour"): today primary, a day left empty muted, any other ink. «★ ESPECIAL»
 * is a tag beside the type and does not change it.
 */
internal fun headerTone(isToday: Boolean, isEmptyDay: Boolean): HeaderTone = when {
    isEmptyDay -> HeaderTone.MUTED
    isToday -> HeaderTone.PRIMARY
    else -> HeaderTone.INK
}

/** The caps line: «MIÉRCOLES · DICIEMBRE». */
internal fun dayCapsLine(date: LocalDate): String =
    "${weekdayFormat.format(date)} · ${monthFormat.format(date)}".uppercase(spanish)

/** The top bar's title: the calendar's, with « · Tú lo armas» for its builder (board Armar-Ruleta). */
internal fun dayTopBarTitle(calendarTitle: String, isBuilder: Boolean): String {
    val title = calendarTitle.trim()
    return when {
        !isBuilder -> title
        title.isEmpty() -> "Tú lo armas"
        else -> "$title · Tú lo armas"
    }
}

/** The day as said aloud: «Miércoles 9 de diciembre», or «Día 9» without its date. */
internal fun daySpoken(dayNumber: Int, date: LocalDate?): String =
    date?.let { "${weekdayFormat.format(it).replaceFirstChar { c -> c.titlecase(spanish) }} $dayNumber de ${monthFormat.format(it)}" }
        ?: "Día $dayNumber"

/** The special day's tag beside the type (board Abrir-Audio), without its star. */
internal fun specialTag(isSpecial: Boolean): String? = if (isSpecial) "ESPECIAL" else null

/** What TalkBack reads for the whole header: «Sábado 12 de diciembre. Por llenar. Día especial». */
internal fun dayHeaderDescription(dayNumber: Int, date: LocalDate?, line: TypeLine, isSpecial: Boolean): String =
    listOfNotNull(
        daySpoken(dayNumber, date),
        when (line) {
            is TypeLine.Known -> line.type.dayName
            TypeLine.ToFill -> "Por llenar"
            TypeLine.None -> null
        },
        "Día especial".takeIf { isSpecial },
    ).joinToString(". ")

/** The header's glyph slot: the roulette's winner flies into it (R5d). */
@Stable
internal class DayHeaderSlot {
    /** Where the slot is laid out; a flight reads it when it starts. */
    var coordinates: LayoutCoordinates? = null

    /** The dashed box's alpha: it fades out over the flight's last 60 ms. */
    var dashedAlpha by mutableFloatStateOf(1f)
}

/**
 * The day's header. [dayNumber] in Alfa Slab One at 80 sp, in [headerTone]'s
 * colour; the caps line once the [date] is known; the type [line], whose glyph
 * box is the roulette's landing [slot]; «★ ESPECIAL» on a special day
 * ([isSpecial]). TalkBack reads it as one heading ([dayHeaderDescription]).
 *
 * [numberModifier] and [glyphModifier] are the slots for the number's and the
 * glyph's flights (shared bounds); [glyphModifier] sits on the 18 dp glyph box
 * of a [TypeLine.Known] or [TypeLine.ToFill] line.
 */
@Composable
internal fun DayHeader(
    dayNumber: Int,
    date: LocalDate?,
    line: TypeLine,
    isToday: Boolean,
    isEmptyDay: Boolean,
    isSpecial: Boolean,
    slot: DayHeaderSlot,
    modifier: Modifier = Modifier,
    numberModifier: Modifier = Modifier,
    glyphModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    val description = dayHeaderDescription(dayNumber, date, line, isSpecial)
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp)
            .clearAndSetSemantics {
                contentDescription = description
                heading()
            },
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
        ) {
            Text(
                text = "$dayNumber",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 68.8.sp),
                color = when (headerTone(isToday, isEmptyDay)) {
                    HeaderTone.PRIMARY -> colors.primary
                    HeaderTone.INK -> colors.onSurface
                    HeaderTone.MUTED -> muted
                },
                modifier = numberModifier,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                // Board Abrir-Estados lifts a lone caps line a little higher.
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = if (line == TypeLine.None) 4.dp else 2.dp),
            ) {
                date?.let {
                    Text(
                        text = dayCapsLine(it),
                        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 12.sp, letterSpacing = 1.4.sp),
                        color = muted,
                    )
                }
                if (line != TypeLine.None) TypeLineRow(line, slot, glyphModifier)
            }
            specialTag(isSpecial)?.let { tag ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    val style = MaterialTheme.typography.labelSmall.copy(lineHeight = 11.sp, letterSpacing = 1.6.sp)
                    Text(text = "★", style = style.copy(fontSize = 14.sp, lineHeight = 14.sp, letterSpacing = 0.sp), color = colors.primary)
                    Text(text = tag, style = style, color = colors.primary)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(muted.copy(alpha = 0.3f)),
        )
    }
}

/**
 * The type line (boards Abrir-Fotos, Armar-Ruleta, Armar-Visto): the glyph in
 * primary and the type's name in ink, or the dashed box and «Por llenar» in
 * muted. The name crossfades from muted to ink in 150 ms when the builder's
 * saved type arrives; the box is where the roulette's winner lands ([slot]).
 */
@Composable
private fun TypeLineRow(line: TypeLine, slot: DayHeaderSlot, glyphModifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 18.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = glyphModifier
                .size(HeaderGlyphSize)
                .onGloballyPositioned { slot.coordinates = it },
        ) {
            if (line is TypeLine.Known) {
                Icon(
                    painter = painterResource(line.type.glyph),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HeaderGlyphSize),
                )
            } else {
                DashedBox(muted, Modifier.graphicsLayer { alpha = slot.dashedAlpha })
            }
        }
        Crossfade(targetState = line, animationSpec = tween(150, easing = Standard), label = "dayFill") { shown ->
            Text(
                text = if (shown is TypeLine.Known) shown.type.dayName else "Por llenar",
                style = style,
                color = if (shown is TypeLine.Known) ink else muted,
            )
        }
    }
}

/** The 14 dp dashed square of a day still to fill (board Armar-Ruleta). */
@Composable
private fun DashedBox(color: Color, modifier: Modifier) {
    Canvas(modifier.size(14.dp)) {
        val width = 1.5.dp.toPx()
        drawRect(
            color = color,
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))),
        )
    }
}
