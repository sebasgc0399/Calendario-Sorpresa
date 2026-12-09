package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val redeemedFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

/**
 * Whether a voucher was redeemed, and until when it can be. Both see it; only
 * the builder marks it ("solo el creador"). There is no warning before it
 * expires (50); once expired it reads "Vencido" and cannot be redeemed.
 */
@Composable
internal fun VoucherState(redeemedAt: Instant?, expiresAt: Instant?) {
    Text(
        text = when {
            redeemedAt != null -> "Vale canjeado el ${redeemedFormat.format(redeemedAt.atZone(ZoneId.systemDefault()))}."
            expiresAt == null -> "Este vale todavía no se ha canjeado."
            // The phone's clock picks the wording; the rules refuse redeeming it on the server clock.
            hasPassed(expiresAt, Instant.now()) -> "Vencido: valía hasta el ${deadlineLabel(expiresAt)}. Ya no se puede canjear."
            else -> "Vale hasta el ${deadlineLabel(expiresAt)}. Todavía no se ha canjeado."
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private enum class RedeemStatus { Idle, Confirming, Saving, Failed }

/**
 * The builder marks the voucher redeemed, after confirming: it happens once
 * and cannot be undone.
 */
@Composable
internal fun RedeemVoucherButton(calendarId: String, dayId: String, onRedeemed: (Instant) -> Unit) {
    val scope = rememberCoroutineScope()
    var status by remember(calendarId, dayId) { mutableStateOf(RedeemStatus.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(
            enabled = status != RedeemStatus.Saving,
            onClick = { status = RedeemStatus.Confirming },
        ) { Text("Marcar como canjeado") }
        if (status == RedeemStatus.Failed) {
            Text(
                text = "No se pudo marcar. Revisa tu conexión e inténtalo de nuevo; un vale vencido ya no se puede canjear.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    if (status == RedeemStatus.Confirming) {
        AlertDialog(
            onDismissRequest = { status = RedeemStatus.Idle },
            title = { Text("¿Marcar el vale como canjeado?") },
            text = { Text("Lo verán los dos, y no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        status = RedeemStatus.Saving
                        scope.launch {
                            try {
                                onRedeemed(redeemVoucher(calendarId, dayId))
                                status = RedeemStatus.Idle
                            } catch (e: FirebaseFirestoreException) {
                                Log.w("RedeemVoucher", "Could not redeem $dayId", e)
                                status = RedeemStatus.Failed
                            }
                        }
                    },
                ) { Text("Marcar") }
            },
            dismissButton = { TextButton(onClick = { status = RedeemStatus.Idle }) { Text("Cancelar") } },
        )
    }
}
