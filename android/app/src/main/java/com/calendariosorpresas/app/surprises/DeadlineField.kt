package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.picker.PickerSize
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")

internal val deadlineFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)

private val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", spanish)

private val dayNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanish)

/**
 * A picker day as a screen reader says it, with its weekday («domingo 20 de
 * diciembre»), since the weekday row above the grid is hidden from it.
 */
internal fun deadlineDayName(day: LocalDate): String = dayNameFormat.format(day)

/** The last valid day of [deadline], as the app writes it: "10 de diciembre". */
internal fun deadlineLabel(deadline: Instant): String = deadlineFormat.format(lastDayOf(deadline, ZoneId.systemDefault()))

/**
 * The dates the builder may pick for a voucher or a challenge: from [firstDay]
 * (the day's own date) to the last day of its month. The month closes
 * everything (answer 61), so a later date would never count.
 */
internal fun deadlineDays(firstDay: LocalDate): ClosedRange<LocalDate> =
    firstDay..firstDay.withDayOfMonth(firstDay.lengthOfMonth())

/** [firstDay]'s month as the picker lays it out: weeks from Monday, a null for each blank before the 1st. */
internal fun deadlineMonthCells(firstDay: LocalDate): List<LocalDate?> {
    val first = firstDay.withDayOfMonth(1)
    return List(first.dayOfWeek.value - 1) { null } + List(first.lengthOfMonth()) { first.plusDays(it.toLong()) }
}

/**
 * The date the picker opens on, drawn chosen (UX window 2, item 1): the saved
 * [deadline]'s last day in [zone]. A deadline after the month's end opens on
 * the month's last day, since the month closes everything (answer 61); one
 * before [firstDay], or none, opens with no day chosen.
 */
internal fun initialDeadlineDay(deadline: Instant?, firstDay: LocalDate, zone: ZoneId): LocalDate? {
    val days = deadlineDays(firstDay)
    val lastDay = deadline?.let { lastDayOf(it, zone) } ?: return null
    return when {
        lastDay < days.start -> null
        lastDay > days.endInclusive -> days.endInclusive
        else -> lastDay
    }
}

/** What the picker's «Listo» does with the day it shows chosen. */
internal sealed interface DeadlineDone {
    /** No day is chosen yet: «Listo» is off. */
    data object Off : DeadlineDone

    /** The day the sheet opened on: «Listo» only closes it, and nothing changes. */
    data object Close : DeadlineDone

    /** Another day: «Listo» hands it over. */
    data class Pick(val day: LocalDate) : DeadlineDone
}

/** «Listo»'s [DeadlineDone] for the [selected] day of a sheet that opened on [initial] (UX window 2, item 1). */
internal fun deadlineDone(selected: LocalDate?, initial: LocalDate?): DeadlineDone = when (selected) {
    null -> DeadlineDone.Off
    initial -> DeadlineDone.Close
    else -> DeadlineDone.Pick(selected)
}

/**
 * The builder picks the last day of a voucher or a challenge from
 * [deadlineDays]. [onPicked] gets the moment it ends in the phone's zone, only
 * for a day other than the one the picker opened on. [prompt] shows while
 * there is no date; [chosen] gets the date written out; [title] heads the
 * picker (board Armar-Vale).
 */
@Composable
internal fun DeadlineField(
    prompt: String,
    title: String,
    chosen: (String) -> String,
    deadline: Instant?,
    firstDay: LocalDate,
    enabled: Boolean,
    onPicked: (Instant) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (deadline == null) prompt else chosen(deadlineLabel(deadline)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        EditorOutlinedButton(if (deadline == null) "Elegir fecha" else "Cambiar", enabled = enabled) { picking = true }
    }
    if (picking) {
        val zone = ZoneId.systemDefault()
        DeadlinePicker(
            title = title,
            chosen = chosen,
            initial = initialDeadlineDay(deadline, firstDay, zone),
            firstDay = firstDay,
            onDismiss = { picking = false },
            onDone = { day ->
                onPicked(deadlineFor(day, zone))
                picking = false
            },
        )
    }
}

/** The sheet's torn top edge, as the board cuts it: x in hundredths of the width, y in dp. */
private val tornTopPoints = listOf(
    0 to 8, 4 to 2, 9 to 7, 14 to 1, 19 to 6, 25 to 0, 31 to 6, 37 to 1, 43 to 7, 49 to 2,
    55 to 7, 61 to 0, 67 to 6, 73 to 1, 79 to 7, 85 to 2, 91 to 7, 96 to 1, 100 to 6,
)

private val TornTop = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val dp = density.density
        val path = Path()
        tornTopPoints.forEachIndexed { i, (x, y) ->
            if (i == 0) path.moveTo(0f, y * dp) else path.lineTo(size.width * x / 100f, y * dp)
        }
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()
        return Outline.Generic(path)
    }
}

private val weekdayInitials = listOf("L", "M", "X", "J", "V", "S", "D")

/** A week's row in the picker: a day's least touch target, 48 (UX batch K7). */
internal val DeadlineDayRow: Dp = 48.dp

/** The month's inset inside the sheet, its weekday row's too (UX window 2, item 2): the sheet's words and buttons keep [SheetPadding]. */
private val DeadlineGridInset: Dp = 4.dp

/** The sheet's inner side padding for its title, its lines and its buttons. */
private val SheetPadding: Dp = 20.dp

/**
 * A day's width in a window [windowWidth] wide: the sheet on the page's side
 * margins ([Spacing.Side]) and the month [DeadlineGridInset] in it, so (344 - 8)
 * / 7 = 48 on a 384 dp phone and over 44 on a 360 (UX window 2, item 2).
 */
internal fun deadlineCellWidth(windowWidth: Dp): Dp = (windowWidth - Spacing.Side * 2 - DeadlineGridInset * 2) / 7

/**
 * The picker as a sheet torn off the almanac (board Armar-Vale): [title], the
 * month, its weeks from Monday with Sundays in the primary, and only
 * [deadlineDays] offered. It opens on [initial], already chosen. The chosen
 * day gets the pencil circle and its line ([chosen]); «Listo», the full-width
 * Primary, hands a new day to [onDone] and on [initial] only closes the sheet
 * ([deadlineDone]), with «Cancelar» under it.
 */
@Composable
private fun DeadlinePicker(
    title: String,
    chosen: (String) -> String,
    initial: LocalDate?,
    firstDay: LocalDate,
    onDismiss: () -> Unit,
    onDone: (LocalDate) -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    // Not the platform's dialog width (320 at 384 dp, a day 40 wide): the page's margins (deadlineCellWidth).
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val scheme = MaterialTheme.colorScheme
        val palette = LocalPalette.current
        val days = deadlineDays(firstDay)
        Column(
            modifier = Modifier
                .padding(horizontal = Spacing.Side)
                .fillMaxWidth()
                .background(scheme.background, TornTop)
                .semantics { paneTitle = title }
                .padding(top = 26.dp, bottom = 20.dp),
        ) {
            // As in Material's date picker dialog: in a short window (landscape, split
            // screen, a large font) the month scrolls, so «Listo» never leaves the screen.
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                    modifier = Modifier
                        .padding(horizontal = SheetPadding)
                        .semantics { heading() },
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = SheetPadding, top = 14.dp, end = SheetPadding)
                        .heightIn(min = 44.dp),
                ) {
                    Text(
                        text = monthFormat.format(firstDay).uppercase(spanish),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurface,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = DeadlineGridInset, top = 6.dp, end = DeadlineGridInset)
                        .clearAndSetSemantics {}
                        .drawBehind {
                            val rule = 1.dp.toPx()
                            drawRect(palette.muted.copy(alpha = 0.25f), Offset(0f, size.height - rule), Size(size.width, rule))
                        }
                        .padding(bottom = 8.dp),
                ) {
                    weekdayInitials.forEachIndexed { i, initial ->
                        Text(
                            text = initial,
                            style = AlmanacType.weekday,
                            color = if (i == 6) scheme.primary else palette.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Column(Modifier.padding(start = DeadlineGridInset, top = 4.dp, end = DeadlineGridInset).selectableGroup()) {
                    deadlineMonthCells(firstDay).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(7) { i ->
                                Box(Modifier.weight(1f).height(DeadlineDayRow), contentAlignment = Alignment.Center) {
                                    week.getOrNull(i)?.let { day ->
                                        DeadlineDay(day, offered = day in days, selected = day == selected) { selected = day }
                                    }
                                }
                            }
                        }
                    }
                }
                selected?.let { day ->
                    Text(
                        text = chosen(deadlineFormat.format(day)),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        modifier = Modifier
                            .padding(start = SheetPadding, top = 10.dp, end = SheetPadding)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // The sheet keeps its drawing; its buttons are the set's (F9): «Listo» on top, «Cancelar» under it.
            ButtonStack(Modifier.padding(start = SheetPadding, top = Spacing.TextToControl, end = SheetPadding)) {
                EditorPrimaryButton("Listo", enabled = deadlineDone(selected, initial) != DeadlineDone.Off) {
                    when (val done = deadlineDone(selected, initial)) {
                        DeadlineDone.Off -> Unit
                        // The day it opened on: nothing to hand over, so the editor's state stays as it is.
                        DeadlineDone.Close -> onDismiss()
                        is DeadlineDone.Pick -> onDone(done.day)
                    }
                }
                SecondaryButton(text = CANCEL_TEXT, onClick = onDismiss)
            }
        }
    }
}

/** The chosen day's pencil circle at the birthday picker's opacity (its page's `CIRCLE_ALPHA`). */
private const val CHOSEN_CIRCLE_ALPHA = 0.92f

/**
 * One day of the picker: offered or not, and once chosen circled in pencil in
 * the birthday picker's selected style (UX window 2, item 1): the number keeps
 * its colour and type, and the primary circle, 44 × 50 as that page's
 * ([PickerSize.DAY_RING_WIDTH]), is drawn over it.
 */
@Composable
private fun DeadlineDay(day: LocalDate, offered: Boolean, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val muted = LocalPalette.current.muted
    val color = when {
        !offered -> muted.copy(alpha = 0.45f)
        day.dayOfWeek == DayOfWeek.SUNDAY -> scheme.primary
        else -> scheme.onSurface
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            // At least 48 × 48 to the touch where seven columns leave a day narrower.
            .minimumInteractiveComponentSize()
            .selectable(selected = selected, enabled = offered, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = deadlineDayName(day) },
    ) {
        // The picker's numbers keep their drawn line.
        Text(
            text = "${day.dayOfMonth}",
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 16.sp),
            color = color,
        )
        if (selected) {
            PencilMark(
                asset = PencilAsset.TODAY_CIRCLE,
                color = scheme.primary,
                alpha = CHOSEN_CIRCLE_ALPHA,
                // A 50 dp circle in a 48 dp row: it overhangs by 1 dp at the top and the bottom, as drawn.
                modifier = Modifier.requiredSize(width = PickerSize.DAY_RING_WIDTH.dp, height = PickerSize.DAY_RING_HEIGHT.dp),
            )
        }
    }
}
