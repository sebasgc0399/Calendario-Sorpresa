package com.calendariosorpresas.app.ui

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "PaletteAction"

/** The colors' title, in the dialog and on board Cuenta-Colores. */
internal const val COLORS_TITLE = "Colores del calendario"

/** Who sees the colors. */
internal const val COLORS_HINT = "Quien abre el calendario lo verá con estos colores."

/** A save that failed; the last saved colors are back. */
internal const val PALETTE_SAVE_FAILED = "No se pudieron guardar los colores. Inténtalo de nuevo."

/**
 * The palette to show again after saving [failed] failed: the [saved] one,
 * unless a newer choice has replaced [failed] on screen ([shown]) meanwhile.
 */
internal fun paletteAfterFailedSave(shown: String, failed: String, saved: String): String? =
    saved.takeIf { shown == failed }

/**
 * The builder's choice of colors for a calendar. A choice shows at once
 * through the screen's palette change, so the screen and the open picker take
 * the new colors, and is saved with [savePalette]. Offline, the save waits for
 * the connection while the new colors stay on screen. If the save fails, the
 * last saved palette comes back ([paletteAfterFailedSave]) and [message] says so.
 */
@Stable
class PaletteChoice internal constructor(
    private val calendarId: String,
    initiallySaved: String,
    private val shown: State<String>,
    private val onPaletteChange: State<(String) -> Unit>,
    private val scope: CoroutineScope,
) {
    // The palette the server has: a failed save goes back to it.
    private var saved = initiallySaved

    /** Why the last choice did not stay, or null. */
    var message by mutableStateOf<String?>(null)
        private set

    fun choose(palette: Palette) {
        message = null
        onPaletteChange.value(palette.id)
        scope.launch {
            try {
                savePalette(calendarId, palette.id)
                saved = palette.id
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save palette ${palette.id}", e)
                paletteAfterFailedSave(shown.value, palette.id, saved)?.let { onPaletteChange.value(it) }
                message = PALETTE_SAVE_FAILED
            }
        }
    }
}

/**
 * The [PaletteChoice] for the builder's calendar [calendarId], whose palette
 * shown now is [paletteId]; [onPaletteChange] shows a palette on the screen.
 * Its saves run in this composition's scope: remember it where it outlives the
 * picker, and the page the picker opens from, so a save's answer still arrives
 * after the picker closes or the page leaves (on the calendar, for an open day).
 */
@Composable
fun rememberPaletteChoice(calendarId: String, paletteId: String?, onPaletteChange: (String) -> Unit): PaletteChoice {
    val scope = rememberCoroutineScope()
    val shown = rememberUpdatedState(paletteById(paletteId).id)
    val change = rememberUpdatedState(onPaletteChange)
    return remember(calendarId) { PaletteChoice(calendarId, paletteById(paletteId).id, shown, change, scope) }
}

/**
 * The builder's "Colores" entry: a button that opens [ColorPicker] in a dialog,
 * choosing through [rememberPaletteChoice]. The account sheet offers the same
 * choice on its own page (board Cuenta-Colores).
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
    val choice = rememberPaletteChoice(calendarId, paletteId, onPaletteChange)
    var dialogOpen by remember { mutableStateOf(false) }

    Column(modifier) {
        TextButton(onClick = { dialogOpen = true }) { Text("Colores") }
        choice.message?.let {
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
            title = { Text(COLORS_TITLE) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(COLORS_HINT)
                    ColorPicker(
                        selectedId = paletteId,
                        onSelect = choice::choose,
                        // One card a row: the dialog is narrower than a page.
                        columns = 1,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            },
        )
    }
}
