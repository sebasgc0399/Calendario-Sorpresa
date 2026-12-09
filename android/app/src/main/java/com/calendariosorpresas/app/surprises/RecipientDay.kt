package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant

private sealed interface RecipientState {
    data object Loading : RecipientState
    data object Error : RecipientState
    data object Locked : RecipientState

    /** The type is drawn but the builder has not filled it yet. */
    data object Waiting : RecipientState
    data class Ready(val surprise: Surprise) : RecipientState
}

/** What the recipient sees in a day: the surprise, once the server lets it be read. */
@Composable
internal fun RecipientDay(calendarId: String, dayId: String, unlockAt: Instant) {
    var state by remember(calendarId, dayId) { mutableStateOf<RecipientState>(RecipientState.Loading) }
    LaunchedEffect(calendarId, dayId) {
        state = try {
            when (val result = fetchSurprise(calendarId, dayId)) {
                is SurpriseResult.Ready ->
                    if (result.surprise.isFilled) RecipientState.Ready(result.surprise) else RecipientState.Waiting
                // The rules deny a day with nothing stored, so it reads as locked.
                SurpriseResult.Locked, SurpriseResult.Empty -> RecipientState.Locked
            }
        } catch (e: FirebaseFirestoreException) {
            Log.w("RecipientDay", "Could not read surprise $dayId", e)
            RecipientState.Error
        }
    }

    when (val current = state) {
        RecipientState.Loading -> Text("Abriendo…")
        RecipientState.Error -> Text("No se pudo abrir la sorpresa. Inténtalo de nuevo.")
        RecipientState.Locked -> Text(
            // The phone's clock only picks the wording; the server decided the lock.
            if (unlockAt.isAfter(Instant.now())) {
                "Todavía no. Esta sorpresa aún está cerrada."
            } else {
                "Aquí todavía no hay sorpresa. Vuelve más tarde."
            },
        )
        RecipientState.Waiting -> Text("Tu sorpresa aún se está preparando. Vuelve más tarde.")
        is RecipientState.Ready -> SurpriseContent(current.surprise)
    }
}

@Composable
private fun SurpriseContent(surprise: Surprise) {
    Column {
        surprise.type?.let {
            Text(
                text = it.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (surprise.title.isNotBlank()) {
            Text(
                text = surprise.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(text = surprise.body, modifier = Modifier.padding(top = 8.dp))
    }
}
