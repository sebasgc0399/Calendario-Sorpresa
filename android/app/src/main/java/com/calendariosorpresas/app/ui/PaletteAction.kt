package com.calendariosorpresas.app.ui

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.Palette
import com.calendariosorpresas.app.ui.theme.paletteById
import com.calendariosorpresas.app.ui.theme.savePalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

private const val TAG = "PaletteAction"
private const val SAVE_FAILED = "No se pudieron guardar los colores. Inténtalo de nuevo."

/**
 * The builder's "Colores" entry: a button that opens [ColorPicker] in a dialog.
 * Beside it, [NoticeSoundAction] ("Avisos") sets this phone's midnight notice.
 *
 * A choice shows at once through [onPaletteChange], so the screen and the
 * open dialog take the new colors, and is saved with [savePalette]. Offline,
 * the save waits for the connection while the new colors stay on screen. If
 * the save fails, the last saved palette comes back and a message says so.
 *
 * [paletteId] is the palette shown now for the builder's calendar [calendarId].
 */
@Composable
fun PaletteAction(
    calendarId: String,
    paletteId: String?,
    onPaletteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var dialogOpen by remember { mutableStateOf(false) }
    var message by remember(calendarId) { mutableStateOf<String?>(null) }
    // The palette the server has: a failed save goes back to it.
    var saved by remember(calendarId) { mutableStateOf(paletteById(paletteId).id) }
    val shown by rememberUpdatedState(paletteById(paletteId).id)

    fun choose(palette: Palette) {
        message = null
        onPaletteChange(palette.id)
        scope.launch {
            try {
                savePalette(calendarId, palette.id)
                saved = palette.id
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save palette ${palette.id}", e)
                // Undo only if no newer choice has replaced this one meanwhile.
                if (shown == palette.id) onPaletteChange(saved)
                message = SAVE_FAILED
            }
        }
    }

    Column(modifier) {
        Row {
            TextButton(onClick = { dialogOpen = true }) { Text("Colores") }
            // This phone's sound for the midnight notice sits beside the
            // colors: the screen's only row of settings (answer 55).
            NoticeSoundAction()
        }
        message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            confirmButton = {
                TextButton(onClick = { dialogOpen = false }) { Text("Listo") }
            },
            title = { Text("Colores del calendario") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Quien abre el calendario lo verá con estos colores.")
                    ColorPicker(
                        selectedId = paletteId,
                        onSelect = { choose(it) },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
        )
    }
}
