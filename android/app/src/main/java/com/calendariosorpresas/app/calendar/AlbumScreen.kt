package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.CalendarioTheme
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", spanish)

private fun monthName(calendar: Calendar): String =
    monthFormat.format(calendar.month()).replaceFirstChar { it.titlecase(spanish) }

private fun roleText(role: Role): String = when (role) {
    Role.BUILDER -> "Lo armaste tú"
    Role.RECIPIENT -> "Te lo armó tu pareja"
}

/** A month's days, and whether reading them failed (then no day shows its empty mark). */
private data class AlbumMonthDays(val days: List<CalendarDay>, val failed: Boolean)

/**
 * The album (requirement 11, "Queda como álbum de recuerdos"): the calendars
 * whose month has ended ([albumEntries]), then one month's grid, then a day as
 * it was. Back goes up one level, and from the list back to the calendar.
 * [owesDebt]: the user has an open debt, which keeps the days they never opened
 * closed here too (`firestore.rules`).
 */
@Composable
internal fun AlbumScreen(
    entries: List<AlbumEntry>,
    now: Instant,
    owesDebt: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = entries.firstOrNull { it.calendar.id == selectedId }
    if (selected == null) {
        BackHandler(onBack = onClose)
        AlbumList(entries = entries, onOpen = { selectedId = it.calendar.id }, onClose = onClose, modifier = modifier)
    } else {
        BackHandler { selectedId = null }
        AlbumMonth(entry = selected, now = now, owesDebt = owesDebt, onBack = { selectedId = null }, modifier = modifier)
    }
}

@Composable
private fun AlbumHeader(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onBack) { Text("Volver") }
    }
}

/** Every ended calendar, the newest month first, each in its builder's colors. */
@Composable
private fun AlbumList(
    entries: List<AlbumEntry>,
    onOpen: (AlbumEntry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarioTheme {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                AlbumHeader(title = "Álbum de recuerdos", onBack = onClose)
                Text(
                    text = "Los calendarios cuyo mes ya terminó, con lo que guardó cada día.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    items(entries, key = { it.calendar.id }) { entry ->
                        CalendarioTheme(paletteId = entry.calendar.palette) {
                            Surface(
                                onClick = { onOpen(entry) },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(text = entry.calendar.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${monthName(entry.calendar)} · ${roleText(entry.role)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One ended month: its grid, every day open, the days left empty marked with an ✕. */
@Composable
private fun AlbumMonth(
    entry: AlbumEntry,
    now: Instant,
    owesDebt: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val calendar = entry.calendar
    val isBuilder = entry.role == Role.BUILDER
    var openDay by remember(calendar.id) { mutableStateOf<CalendarDay?>(null) }
    val month by produceState<AlbumMonthDays?>(null, calendar.id) {
        value = try {
            AlbumMonthDays(loadMonth(calendar), failed = false)
        } catch (e: FirebaseFirestoreException) {
            Log.w("AlbumScreen", "Could not load the days of ${calendar.id}", e)
            AlbumMonthDays(monthDays(calendar, emptyMap()), failed = true)
        }
    }

    CalendarioTheme(paletteId = calendar.palette) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                AlbumHeader(title = calendar.title, onBack = onBack)
                Text(
                    text = "${monthName(calendar)} · ${roleText(entry.role)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                when (val loaded = month) {
                    null -> Text(
                        text = "Cargando…",
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                    )
                    else -> {
                        if (loaded.failed) {
                            Text(
                                text = "No se pudieron cargar todos los días: los vacíos pueden no tener su ✕.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        MonthGrid(
                            loaded = LoadedCalendar(calendar, loaded.days),
                            isBuilder = isBuilder,
                            now = now,
                            onDayClick = { day, _ -> openDay = day },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        openDay?.let { day ->
            val special = specialDayOn(day.date)?.occasion?.title
            AlertDialog(
                onDismissRequest = { openDay = null },
                confirmButton = { TextButton(onClick = { openDay = null }) { Text("Cerrar") } },
                title = { Text(listOfNotNull("Día ${day.number}", special).joinToString(" · ")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        AlbumDay(calendarId = calendar.id, day = day, isBuilder = isBuilder, owesDebt = owesDebt)
                    }
                },
            )
        }
    }
}
