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
import androidx.compose.foundation.layout.size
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
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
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

/** The date the picker opens on: the saved [deadline]'s last day in [zone], when it is one of [deadlineDays]. */
internal fun initialDeadlineDay(deadline: Instant?, firstDay: LocalDate, zone: ZoneId): LocalDate? =
    deadline?.let { lastDayOf(it, zone) }?.takeIf { it in deadlineDays(firstDay) }

/**
 * The builder picks the last day of a voucher or a challenge from
 * [deadlineDays]. [onPicked] gets the moment it ends in the phone's zone.
 * [prompt] shows while there is no date; [chosen] gets the date written out;
 * [title] heads the picker (board Armar-Vale).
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

/**
 * The picker as a sheet torn off the almanac (board Armar-Vale): [title], the
 * month, its weeks from Monday with Sundays in the primary, and only
 * [deadlineDays] offered. The chosen day gets the pencil circle and its line
 * ([chosen]); «Listo», the full-width Primary, hands it to [onDone], with
 * «Cancelar» under it.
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
    Dialog(onDismissRequest = onDismiss) {
        val scheme = MaterialTheme.colorScheme
        val palette = LocalPalette.current
        val days = deadlineDays(firstDay)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.background, TornTop)
                .semantics { paneTitle = title }
                .padding(start = 20.dp, top = 26.dp, end = 20.dp, bottom = 20.dp),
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
                    modifier = Modifier.semantics { heading() },
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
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
                        .padding(top = 6.dp)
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
                Column(Modifier.padding(top = 4.dp).selectableGroup()) {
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
                            .padding(top = 10.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // The sheet keeps its drawing; its buttons are the set's (F9): «Listo» on top, «Cancelar» under it.
            ButtonStack(Modifier.padding(top = Spacing.TextToControl)) {
                EditorPrimaryButton("Listo", enabled = selected != null) { selected?.let(onDone) }
                SecondaryButton(text = CANCEL_TEXT, onClick = onDismiss)
            }
        }
    }
}

/** One day of the picker: offered or not, and circled in pencil once chosen. */
@Composable
private fun DeadlineDay(day: LocalDate, offered: Boolean, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val muted = LocalPalette.current.muted
    val color = when {
        selected -> scheme.primary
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
        if (selected) PencilMark(PencilAsset.TODAY_CIRCLE, scheme.primary, Modifier.size(width = 44.dp, height = 40.dp))
        // The picker's numbers keep their drawn line.
        Text(
            text = "${day.dayOfMonth}",
            style = if (selected) {
                MaterialTheme.typography.titleMedium.copy(lineHeight = 18.sp)
            } else {
                MaterialTheme.typography.bodyLarge.copy(lineHeight = 16.sp)
            },
            color = color,
        )
    }
}
