package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val deadlineFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

/** The last valid day of [deadline], as the app writes it: "10 de diciembre". */
internal fun deadlineLabel(deadline: Instant): String = deadlineFormat.format(lastDayOf(deadline, ZoneId.systemDefault()))

/** The date picker works in UTC midnights. */
private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/**
 * The builder picks the last day of a voucher or a challenge, from [firstDay]
 * (the day's own date) to the last day of its month: the month closes everything
 * (answer 61), so a later date would never count. [onPicked] gets the moment it
 * ends in the phone's zone. [prompt] shows while there is no date; [chosen] gets
 * the date written out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineField(
    prompt: String,
    chosen: (String) -> String,
    deadline: Instant?,
    firstDay: LocalDate,
    enabled: Boolean,
    onPicked: (Instant) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (deadline == null) prompt else chosen(deadlineLabel(deadline)), modifier = Modifier.weight(1f))
        OutlinedButton(enabled = enabled, onClick = { picking = true }) {
            Text(if (deadline == null) "Elegir fecha" else "Cambiar")
        }
    }
    if (picking) {
        val zone = ZoneId.systemDefault()
        val firstMillis = firstDay.toPickerMillis()
        val lastMillis = firstDay.withDayOfMonth(firstDay.lengthOfMonth()).toPickerMillis()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = deadline?.let { lastDayOf(it, zone).toPickerMillis() },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in firstMillis..lastMillis

                override fun isSelectableYear(year: Int): Boolean = year == firstDay.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onPicked(deadlineFor(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(), zone))
                        }
                        picking = false
                    },
                ) { Text("Listo") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = state)
        }
    }
}
