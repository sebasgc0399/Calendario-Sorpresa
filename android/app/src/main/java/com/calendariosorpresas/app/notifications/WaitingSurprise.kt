package com.calendariosorpresas.app.notifications

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.LoadedCalendar
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.fetchSurprise
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.Instant

private const val TAG = "WaitingSurprise"

/** The newest days checked for a waiting surprise, to bound the reads when the app opens. */
private const val DAYS_TO_CHECK = 7

/** A day that opened with a filled surprise the recipient has not seen yet. */
data class WaitingSurprise(val day: CalendarDay, val surprise: Surprise)

/**
 * The ids of the days of [calendarId] with a "seen" mark (`opens/{dayId}`).
 * Both members may read them.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadSeenDayIds(calendarId: String): Set<String> =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId).collection("opens")
        .get()
        .await()
        .documents
        .map { it.id }
        .toSet()

/**
 * The newest day of the recipient's [opening] calendar that has opened by
 * [now], holds a filled surprise and has no seen mark; null when there is none.
 *
 * Surprises are read only for days whose `unlockAt` has passed, and the rules
 * check it again with the server clock: a day still locked there, or without a
 * surprise, reads as [SurpriseResult.Locked] and is skipped. "Filled" is front
 * B's [Surprise.isFilled], the same test that lets its dialog mark a day seen.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun findWaitingSurprise(opening: LoadedCalendar, now: Instant): WaitingSurprise? {
    val calendarId = opening.calendar.id
    val opened = opening.days.filter { !it.unlockAt.isAfter(now) }
    if (opened.isEmpty()) return null
    val seen = loadSeenDayIds(calendarId)
    opened.filter { it.id !in seen }
        .sortedByDescending { it.unlockAt }
        .take(DAYS_TO_CHECK)
        .forEach { day ->
            val result = fetchSurprise(calendarId, day.id)
            if (result is SurpriseResult.Ready && result.surprise.isFilled) return WaitingSurprise(day, result.surprise)
        }
    return null
}

/**
 * The second notice of requirement 7: when the calendar screen opens and the
 * recipient has a surprise waiting, a half-screen window inside the app (not
 * a system overlay) offers to open it. [onOpen] opens that day through the
 * surprise dialog, which writes the seen mark. Dismissed, it comes back the
 * next time the app opens while the day is still unseen.
 */
@Composable
fun WaitingSurpriseWindow(opening: LoadedCalendar, onOpen: (CalendarDay) -> Unit) {
    var waiting by remember(opening.calendar.id) { mutableStateOf<WaitingSurprise?>(null) }
    var dismissed by rememberSaveable(opening.calendar.id) { mutableStateOf(false) }

    // Each reload of the calendar screen builds a new LoadedCalendar, so its
    // identity restarts the search, even when the days are equal (the builder
    // may have filled a day, or a mark may have been written, since).
    LaunchedEffect(opening.calendar.id, LoadIdentity(opening)) {
        if (dismissed) return@LaunchedEffect
        waiting = try {
            findWaitingSurprise(opening, Instant.now())
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not look for a waiting surprise", e)
            null
        }
    }

    val found = waiting
    if (found != null && !dismissed) {
        WaitingSurpriseSheet(
            dayNumber = found.day.number,
            calendarTitle = opening.calendar.title,
            onOpen = {
                dismissed = true
                onOpen(found.day)
            },
            onDismiss = { dismissed = true },
        )
    }
}

/** An effect key equal only for the same [LoadedCalendar] instance, never for an equal copy. */
private class LoadIdentity(private val loaded: LoadedCalendar) {
    override fun equals(other: Any?): Boolean = other is LoadIdentity && other.loaded === loaded

    override fun hashCode(): Int = System.identityHashCode(loaded)
}

/**
 * Option (b) of the partner's pending answer (question 42): it announces the
 * surprise and opens it on request. For option (a), show the surprise in the
 * sheet instead: [WaitingSurprise.surprise] is already loaded, and front B's
 * `RecipientDay(calendarId, dayId, unlockAt)` shows it and writes the seen mark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaitingSurpriseSheet(dayNumber: Int, calendarTitle: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    // The content takes half the screen, so the sheet opens straight to it
    // (no partially expanded step).
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val calendar = calendarTitle.ifBlank { "tu calendario" }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = "🎁",
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(
                text = "¡Tienes una sorpresa!",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "El día $dayNumber de «$calendar» ya se abrió y te está esperando.",
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = {
                    // Slide the sheet away first, then open the day's dialog.
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onOpen() }
                },
            ) {
                Text("Abrir la sorpresa")
            }
            TextButton(
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
            ) {
                Text("Más tarde")
            }
        }
    }
}
