package com.calendariosorpresas.app.surprises

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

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

/** Material 3's standard (emphasized) curve: the type line's fades. */
private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** What the header's type line shows. */
internal sealed interface TypeLine {
    /** The type's glyph and its name ([SurpriseType.dayName]). */
    data class Known(val type: SurpriseType) : TypeLine

    /** The builder's day with no type yet: a dashed box and «Por llenar» (board Armar-Ruleta). */
    data object ToFill : TypeLine

    /**
     * No line: a recipient's day read with no type to show, a day left empty
     * for good (board Abrir-Estados), or the builder's day before its read when
     * the grid didn't know its type (the neutral look, as the grid's).
     */
    data object None : TypeLine

    /**
     * The recipient's day before its read, with no type known yet (a first
     * open from the grid): the line's row is held, empty, so the caps line and
     * the content slot don't move when the type comes with the read.
     */
    data object Pending : TypeLine
}

/**
 * What the builder's day tells the header once it is read: its saved [type]
 * (null: none saved yet) and whether it can still be filled ([fillable]).
 */
internal data class BuilderHeader(val type: SurpriseType?, val fillable: Boolean)

/**
 * The header's type line for the role ([isBuilder]) and the day's state.
 * [knownType] is the type known before the day is read (the grid's fill, or
 * the sheet's surprise). The builder's day needs no flag for a day the server
 * left empty: a day not yet read shows no «Por llenar» anyway, and a read one
 * says itself whether it can still be filled.
 *
 * The recipient sees the [openedType] (the surprise just read) or else the
 * [knownType]; without one, the line is held for the type until the day is
 * read ([recipientRead]), and then there is none. A day the grid already shows
 * as left empty ([knownEmpty]) has no type to wait for: no line from the start.
 * The builder sees the type its day
 * read and saved ([builderRead]), which only a confirmed save fills (L22);
 * with no type, «Por llenar», unless the day can no longer be filled. Before
 * the read (loading, a failed read, or a configuration change that reopened
 * the day), the builder sees the [knownType], and no line without one: a day
 * whose type isn't read yet doesn't claim «Por llenar».
 */
internal fun dayTypeLine(
    isBuilder: Boolean,
    knownType: SurpriseType?,
    builderRead: BuilderHeader? = null,
    openedType: SurpriseType? = null,
    recipientRead: Boolean = true,
    knownEmpty: Boolean = false,
): TypeLine {
    if (!isBuilder) {
        val waits = !recipientRead && !knownEmpty
        return (openedType ?: knownType)?.let { TypeLine.Known(it) } ?: if (waits) TypeLine.Pending else TypeLine.None
    }
    if (builderRead == null) return knownType?.let { TypeLine.Known(it) } ?: TypeLine.None
    return when {
        builderRead.type != null -> TypeLine.Known(builderRead.type)
        builderRead.fillable -> TypeLine.ToFill
        else -> TypeLine.None
    }
}

/**
 * Whether the header draws the type line's row held, unseen: while the [line]
 * waits for its type, and, once a header [held] it, also when the read finds
 * no type, so the caps line and the slot never move during the open (U1.8).
 */
internal fun keepsHeldRow(line: TypeLine, held: Boolean): Boolean =
    line == TypeLine.Pending || (held && line == TypeLine.None)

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

/** A no-break space, U+00A0. */
private val NoBreakSpace = Char(0xA0)

/** «Tú lo armas» glued with no-break spaces: a wrapped title breaks after «·», never inside it. */
private val BuilderRole = "Tú${NoBreakSpace}lo${NoBreakSpace}armas"

/**
 * The top bar's title: the calendar's, with « · Tú lo armas» for its builder
 * (board Armar-Ruleta). At a large font it wraps only after «·» (UX window 2,
 * item 13).
 */
internal fun dayTopBarTitle(calendarTitle: String, isBuilder: Boolean): String {
    val title = calendarTitle.trim()
    return when {
        !isBuilder -> title
        title.isEmpty() -> BuilderRole
        // The space before «·» doesn't break either, so the dot never starts a line (as colorsContext).
        else -> "$title$NoBreakSpace· $BuilderRole"
    }
}

/** The day as said aloud: «Miércoles 9 de diciembre», or «Día 9» without its date. */
internal fun daySpoken(dayNumber: Int, date: LocalDate?): String =
    date?.let { "${weekdayFormat.format(it).replaceFirstChar { c -> c.titlecase(spanish) }} $dayNumber de ${monthFormat.format(it)}" }
        ?: "Día $dayNumber"

/** The special day's tag beside the type (board Abrir-Audio), without its star. */
internal fun specialTag(isSpecial: Boolean): String? = if (isSpecial) "ESPECIAL" else null

/** The space between the caps and type column and «★ ESPECIAL» beside it (board Abrir-Audio's 16 px gap). */
private val TagGap = 16.dp

/** The space between the header's lines: the caps line, the type line, and «★ ESPECIAL» on its own line. */
private val LineGap = 8.dp

/**
 * Whether «★ ESPECIAL» takes its own line under the type line. Beside it, the
 * caps and type column first gets its whole unwrapped width ([metaWidth]);
 * the [gap] and the tag's [tagWidth] must fit in what is left of the header's
 * [width]. So the tag never squeezes the column: a large font or a narrow
 * screen moves it instead.
 */
internal fun specialTagOnOwnLine(width: Int, metaWidth: Int, tagWidth: Int, gap: Int): Boolean =
    metaWidth + gap + tagWidth > width

/**
 * The words a header text wraps between: its text split at its spaces, with
 * a word that has no letter or digit (the caps line's «·») kept on the word
 * before it, so no line starts with it.
 */
internal fun headerWords(text: String): List<String> {
    val words = mutableListOf<String>()
    text.split(' ').filter(String::isNotEmpty).forEach { word ->
        if (words.isNotEmpty() && word.none(Char::isLetterOrDigit)) {
            words[words.lastIndex] = "${words.last()} $word"
        } else {
            words += word
        }
    }
    return words
}

/**
 * A header word ([headerWords]) and the mark it carries, the caps line's «·»
 * («MARTES ·» is «MARTES» and «·»), or the word alone and null. The mark is
 * drawn as its own element, untracked, a space from the words on each side,
 * so tracking never leaves more room on one side of it (UX window 2, item 14).
 */
internal fun headerWordParts(word: String): Pair<String, String?> {
    val space = word.lastIndexOf(' ')
    return if (space < 0) word to null else word.substring(0, space) to word.substring(space + 1)
}

/**
 * The lines of words laid out one after another in [maxWidth], given each
 * word's width ([widths]) and the [space] between two words on a line. Lines
 * break only between words: a word wider than the line sits alone on its own
 * line (its text ends in «…» there), so no word is ever split. Each range
 * indexes [widths].
 */
internal fun wrapAtSpaces(widths: List<Int>, space: Int, maxWidth: Int): List<IntRange> {
    val lines = mutableListOf<IntRange>()
    var start = 0
    var used = 0
    widths.forEachIndexed { i, width ->
        when {
            i == start -> used = width
            used + space + width <= maxWidth -> used += space + width
            else -> {
                lines += start until i
                start = i
                used = width
            }
        }
    }
    if (widths.isNotEmpty()) lines += start until widths.size
    return lines
}

/** What TalkBack reads for the whole header: «Sábado 12 de diciembre. Por llenar. Día especial». */
internal fun dayHeaderDescription(dayNumber: Int, date: LocalDate?, line: TypeLine, isSpecial: Boolean): String =
    listOfNotNull(
        daySpoken(dayNumber, date),
        when (line) {
            is TypeLine.Known -> line.type.dayName
            TypeLine.ToFill -> "Por llenar"
            TypeLine.None, TypeLine.Pending -> null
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
 * ([isSpecial]), beside the type when it fits and else on its own line under
 * it ([HeaderMeta]). The caps and type lines wrap only at their spaces
 * ([SpaceWrappedText]), never inside a word. TalkBack reads it as one heading
 * ([dayHeaderDescription]).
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
    // A line held for its type (TypeLine.Pending) fades in with the content's crossfade (abrir-dia W3).
    val held = remember { line == TypeLine.Pending }
    val lineAlpha = remember { Animatable(if (held) 0f else 1f) }
    LaunchedEffect(line == TypeLine.Pending) {
        if (line != TypeLine.Pending) lineAlpha.animateTo(1f, tween(DaySlotTiming.SWAP_MS, easing = Standard))
    }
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
            // Board Abrir-Estados lifts a lone caps line a little higher; a held row isn't lone.
            val reserved = keepsHeldRow(line, held)
            val metaBottom = if (line == TypeLine.None && !reserved) 4.dp else 2.dp
            HeaderMeta(
                tag = specialTag(isSpecial),
                metaBottom = metaBottom,
                // The column and the tag share what the number leaves; the column is served first.
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(LineGap),
                    modifier = Modifier.padding(bottom = metaBottom),
                ) {
                    date?.let {
                        SpaceWrappedText(
                            text = dayCapsLine(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                        )
                    }
                    when {
                        // Held at the longest type name's size, unseen, and kept if the read finds no type.
                        reserved -> Box(Modifier.graphicsLayer { alpha = 0f }) {
                            TypeLineRow(TypeLine.Known(SurpriseType.MESSAGE), DayHeaderSlot(), Modifier)
                        }
                        line == TypeLine.None -> Unit
                        else -> if (held) {
                            Box(Modifier.graphicsLayer { alpha = lineAlpha.value }) { TypeLineRow(line, slot, glyphModifier) }
                        } else {
                            TypeLineRow(line, slot, glyphModifier)
                        }
                    }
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
 * muted. When the builder's saved type arrives the old name fades out in
 * 90 ms, then the new one in over 120 ms, so the two never draw over each
 * other; the box is where the roulette's winner lands ([slot]).
 */
@Composable
private fun TypeLineRow(line: TypeLine, slot: DayHeaderSlot, glyphModifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.titleMedium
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
        // Out, then in: «Un vale» never draws over «Por llenar» (window 2, nit 15).
        AnimatedContent(
            targetState = line,
            transitionSpec = {
                fadeIn(tween(120, delayMillis = 90, easing = Standard)) togetherWith
                    fadeOut(tween(90, easing = Standard)) using SizeTransform(clip = false)
            },
            label = "dayFill",
        ) { shown ->
            SpaceWrappedText(
                text = if (shown is TypeLine.Known) shown.type.dayName else "Por llenar",
                style = style,
                color = if (shown is TypeLine.Known) ink else muted,
            )
        }
    }
}

/**
 * The caps and type column ([meta]) and, on a special day, «★ ESPECIAL»
 * ([tag]). The tag sits beside the column, at the right and on its bottom
 * (board Abrir-Audio), only when the column keeps its whole width
 * ([specialTagOnOwnLine]); else it takes its own line under the type line,
 * [LineGap] below it. [metaBottom] is the column's own bottom padding.
 */
@Composable
private fun HeaderMeta(
    tag: String?,
    metaBottom: Dp,
    modifier: Modifier = Modifier,
    meta: @Composable () -> Unit,
) {
    Layout(
        content = {
            meta()
            tag?.let { SpecialTag(it) }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val column = measurables[0]
        val special = measurables.getOrNull(1)
        val gap = TagGap.roundToPx()
        val beside = special != null && (
            !constraints.hasBoundedWidth ||
                !specialTagOnOwnLine(
                    width = constraints.maxWidth,
                    metaWidth = column.maxIntrinsicWidth(Constraints.Infinity),
                    tagWidth = special.maxIntrinsicWidth(Constraints.Infinity),
                    gap = gap,
                )
            )
        if (special != null && beside) {
            val tagPlaced = special.measure(loose)
            val columnPlaced = column.measure(loose.copy(maxWidth = max(0, loose.maxWidth - gap - tagPlaced.width)))
            val width = (columnPlaced.width + gap + tagPlaced.width).coerceIn(constraints.minWidth, constraints.maxWidth)
            val height = max(columnPlaced.height, tagPlaced.height)
            layout(width, height) {
                columnPlaced.place(0, height - columnPlaced.height)
                tagPlaced.place(width - tagPlaced.width, height - tagPlaced.height)
            }
        } else {
            val columnPlaced = column.measure(loose)
            val tagPlaced = special?.measure(loose)
            val tagTop = columnPlaced.height - metaBottom.roundToPx() + LineGap.roundToPx()
            val height = if (tagPlaced == null) columnPlaced.height else tagTop + tagPlaced.height
            val width = max(columnPlaced.width, tagPlaced?.width ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
            layout(width, height) {
                columnPlaced.place(0, 0)
                tagPlaced?.place(0, tagTop)
            }
        }
    }
}

/**
 * «★ ESPECIAL» (board Abrir-Audio): primary, in the overline style; the ★ is
 * the tag's mark, drawn a little larger, like an icon.
 */
@Composable
private fun SpecialTag(tag: String) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(bottom = 4.dp),
    ) {
        val style = MaterialTheme.typography.labelSmall
        Text(text = "★", style = style.copy(fontSize = 14.sp, lineHeight = 14.sp, letterSpacing = 0.sp), color = primary)
        Text(text = tag, style = style, color = primary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * [text] wrapped only at its spaces ([headerWords], [wrapAtSpaces]): each
 * word is its own one-line text, so a large font or a narrow screen never
 * breaks one across lines; a word wider than the whole width ends in «…». A
 * word's mark (the caps line's «·», [headerWordParts]) is its own untracked
 * text, the same space from the word before it as from the word after it.
 */
@Composable
private fun SpaceWrappedText(text: String, style: TextStyle, color: Color) {
    val words = remember(text) { headerWords(text) }
    val measurer = rememberTextMeasurer()
    val space = remember(measurer, style) { wordSpace(measurer, style) }
    val spaceDp = with(LocalDensity.current) { space.toDp() }
    Layout(
        content = {
            words.forEach { word ->
                val (lead, mark) = headerWordParts(word)
                if (mark == null) {
                    Text(text = word, style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                } else {
                    // The mark keeps its place: a word too wide for the line gives way to it.
                    Row {
                        Text(
                            text = lead,
                            style = style,
                            color = color,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(spaceDp))
                        Text(text = mark, style = style.copy(letterSpacing = 0.sp), color = color, maxLines = 1, softWrap = false)
                    }
                }
            }
        },
        measurePolicy = remember(space) { SpaceWrapPolicy(space) },
    )
}

/**
 * A word space in [style], its tracking included: what a space adds between
 * two letters. A lone space's own width depends on how the platform tracks a
 * text's ends; this does not.
 */
private fun wordSpace(measurer: TextMeasurer, style: TextStyle): Int =
    measurer.measure("H H", style).size.width - measurer.measure("HH", style).size.width

/** [SpaceWrappedText]'s lines ([wrapAtSpaces]): its words [space] apart, each line under the last. */
private class SpaceWrapPolicy(private val space: Int) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val words = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val lines = wrapAtSpaces(words.map { it.width }, space, constraints.maxWidth)
        val lineHeights = lines.map { line -> line.maxOf { words[it].height } }
        val width = lines.maxOfOrNull { line -> line.sumOf { words[it].width } + space * (line.count() - 1) } ?: 0
        return layout(
            width.coerceIn(constraints.minWidth, constraints.maxWidth),
            lineHeights.sum().coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            var y = 0
            lines.forEachIndexed { i, line ->
                var x = 0
                line.forEach { word ->
                    words[word].place(x, y)
                    x += words[word].width + space
                }
                y += lineHeights[i]
            }
        }
    }

    // The longest word, and all of them on one line.
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.sumOf { it.maxIntrinsicWidth(height) } + space * max(0, measurables.size - 1)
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
