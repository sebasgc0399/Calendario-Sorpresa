package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.auth.signOut
import com.calendariosorpresas.app.surprises.SurpriseDialog
import com.calendariosorpresas.app.ui.theme.Locked
import com.calendariosorpresas.app.ui.theme.Muted
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DEFAULT_TITLE = "Calendario de Sorpresas"

private val dayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

private sealed interface ScreenState {
    data object Loading : ScreenState
    data object Error : ScreenState
    data class Ready(val loaded: LoadedCalendar?) : ScreenState
}

/** Home for a signed-in user: the grid of their calendar's days. */
@Composable
fun CalendarScreen(user: FirebaseUser, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(user.uid) { mutableStateOf<ScreenState>(ScreenState.Loading) }
    var openDay by remember { mutableStateOf<CalendarDay?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    // Taken once per visit; a ticking clock (countdown) belongs to front A.
    val now = remember { Instant.now() }

    LaunchedEffect(user.uid) {
        state = try {
            ScreenState.Ready(loadFirstCalendar(user.uid))
        } catch (e: FirebaseFirestoreException) {
            Log.w("CalendarScreen", "Could not load the calendar", e)
            ScreenState.Error
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        val loaded = (state as? ScreenState.Ready)?.loaded
        Header(
            title = loaded?.calendar?.title ?: DEFAULT_TITLE,
            onSignOut = { scope.launch { signOut(context) } },
        )
        when (val current = state) {
            ScreenState.Loading -> Status("Cargando…")
            ScreenState.Error -> Status("No se pudo cargar el calendario.")
            is ScreenState.Ready -> {
                val ready = current.loaded
                if (ready == null) {
                    Status("Todavía no hay ningún calendario.")
                    return@Column
                }
                val isBuilder = ready.calendar.builderUid == user.uid
                if (isBuilder) {
                    Text(
                        text = "Tú armas este calendario: puedes ver todos los días.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(ready.days, key = { it.id }) { day ->
                        // This check only drives the UI; the real lock lives in firestore.rules.
                        val locked = !isBuilder && day.unlockAt.isAfter(now)
                        DayTile(
                            day = day,
                            locked = locked,
                            onClick = {
                                if (locked) {
                                    val opens = dayFormat.format(day.unlockAt.atZone(ZoneId.systemDefault()))
                                    notice = "El día ${day.number} se abre el $opens."
                                } else {
                                    notice = null
                                    openDay = day
                                }
                            },
                        )
                    }
                }
                notice?.let { message ->
                    Text(
                        text = message,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                openDay?.let { day ->
                    SurpriseDialog(
                        calendarId = ready.calendar.id,
                        dayId = day.id,
                        dayNumber = day.number,
                        unlockAt = day.unlockAt,
                        isBuilder = isBuilder,
                        // TODO(front A): special days
                        isSpecialDay = false,
                        onClose = { openDay = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, onSignOut: () -> Unit) {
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
        TextButton(onClick = onSignOut) { Text("Salir") }
    }
}

@Composable
private fun Status(message: String) {
    Text(
        text = message,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
    )
}

@Composable
private fun DayTile(day: CalendarDay, locked: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (locked) Locked else MaterialTheme.colorScheme.primary,
        contentColor = if (locked) Muted else MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .aspectRatio(1f)
            .semantics {
                contentDescription = if (locked) "Día ${day.number}, cerrado" else "Día ${day.number}"
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clearAndSetSemantics {},
            ) {
                Text(text = "${day.number}", style = MaterialTheme.typography.titleLarge)
                if (locked) Text("🔒")
            }
        }
    }
}
