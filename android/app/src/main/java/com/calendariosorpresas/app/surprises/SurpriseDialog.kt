package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException

private sealed interface DialogState {
    data object Loading : DialogState
    data object Error : DialogState
    data class Loaded(val result: SurpriseResult) : DialogState
}

@Composable
fun SurpriseDialog(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    onClose: () -> Unit,
) {
    var state by remember(calendarId, dayId) { mutableStateOf<DialogState>(DialogState.Loading) }
    LaunchedEffect(calendarId, dayId) {
        state = try {
            DialogState.Loaded(fetchSurprise(calendarId, dayId))
        } catch (e: FirebaseFirestoreException) {
            Log.w("SurpriseDialog", "Could not read surprise $dayId", e)
            DialogState.Error
        } catch (e: NoSuchElementException) {
            Log.w("SurpriseDialog", e.message.orEmpty())
            DialogState.Error
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        title = { Text("Día $dayNumber") },
        text = {
            when (val current = state) {
                DialogState.Loading -> Text("Abriendo…")
                DialogState.Error -> Text("No se pudo abrir la sorpresa. Inténtalo de nuevo.")
                is DialogState.Loaded -> when (val result = current.result) {
                    SurpriseResult.Locked -> Text("Todavía no. Esta sorpresa aún está cerrada.")
                    is SurpriseResult.Ready -> Column {
                        Text(
                            text = result.surprise.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = result.surprise.body,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        },
    )
}
