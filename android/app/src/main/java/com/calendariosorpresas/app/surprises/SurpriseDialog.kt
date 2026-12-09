package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.time.Instant

/**
 * The window of one day. The builder spins the roulette (or picks the type on
 * a special day), fills the surprise (text, or a photo, video or audio) and
 * sees whether it was seen; after that, the builder may redeem a voucher and
 * sees a challenge's proof. The recipient opens the surprise, which marks it
 * seen, and sends the proof of a challenge. Once seen, both write in the day's
 * conversation, that day only.
 *
 * [dayId] is the two-digit day number ("01".."31"); [unlockAt] is the day's
 * opening time, stored with a new surprise so the lock matches the grid.
 * [isBuilder] only picks the view: `firestore.rules` and `storage.rules`
 * decide what each one may read and write.
 */
@Composable
fun SurpriseDialog(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    unlockAt: Instant,
    isBuilder: Boolean,
    isSpecialDay: Boolean,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        title = { Text("Día $dayNumber") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (isBuilder) {
                    BuilderDay(calendarId, dayId, dayNumber, unlockAt, isSpecialDay)
                } else {
                    RecipientDay(calendarId, dayId, unlockAt)
                }
            }
        },
    )
}
