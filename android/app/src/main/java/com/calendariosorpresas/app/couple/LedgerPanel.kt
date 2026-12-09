package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private const val TAG = "LedgerPanel"
private const val SAVE_FAILED = "No se pudo guardar. Revisa tu conexión e inténtalo de nuevo."

private val pesos = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO"))

/** "$50.000", the way the couple writes pesos. */
fun formatPesos(amount: Long): String = "$" + pesos.format(amount)

private fun owedText(amount: Long?): String =
    amount?.let { "Le debes ${formatPesos(it)} a tu pareja" } ?: "Le debes a tu pareja"

private const val NO_PARTNER_ACCOUNT = "Tu pareja aún no anotó su cuenta para recibir el pago."

/**
 * Why a member who owes cannot build ("no puede armar ni abrir, hasta pagar",
 * answer 45), for the calendar screen to show when they tap a day of the
 * calendar they build: what they owe and where to pay it.
 */
fun buildBlockedNotice(ledger: Ledger, uid: String): String {
    val account = ledger.partnerOf(uid)?.let { ledger.payAccounts[it] }
    return listOf(
        owedText(ledger.amountOwedBy(uid)) + (account?.let { " (págale a: $it)." } ?: "."),
        if (account == null) NO_PARTNER_ACCOUNT else null,
        "Hasta que toque «Ya me pagó», no puedes armar días.",
    ).filterNotNull().joinToString(" ")
}

/**
 * The ledger of the user's complete couple, kept up to date while shown; null
 * while it loads or when the user is not paired. [reloadKey] looks for the
 * couple again, for example after pairing.
 */
@Composable
fun rememberLedger(uid: String, reloadKey: Any?): Ledger? {
    var coupleId by remember(uid) { mutableStateOf<String?>(null) }
    var ledger by remember(uid) { mutableStateOf<Ledger?>(null) }
    LaunchedEffect(uid, reloadKey) {
        coupleId = try {
            loadPairedCouple(uid)?.id
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not load the couple", e)
            null
        }
    }
    DisposableEffect(coupleId) {
        val id = coupleId
        if (id == null) ledger = null
        val registration = id?.let { listenToLedger(it) { found -> ledger = found } }
        onDispose { registration?.remove() }
    }
    return ledger
}

/**
 * The X and the debt of the couple, above the grid: the debtor's banner with the
 * partner's account, the creditor's "Ya me pagó", both X counts, and the
 * settings (each one's account and the shared amount).
 */
@Composable
fun LedgerPanel(uid: String, ledger: Ledger, modifier: Modifier = Modifier) {
    val partnerUid = ledger.partnerOf(uid) ?: return
    var editing by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (ledger.owes(uid)) {
            DebtBanner(amount = ledger.amountOwedBy(uid), partnerAccount = ledger.payAccounts[partnerUid])
        }
        if (ledger.owes(partnerUid)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ledger.amountOwedBy(partnerUid)?.let { "Tu pareja te debe ${formatPesos(it)}." }
                        ?: "Tu pareja te debe el monto de la tercera X.",
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { confirming = true }, enabled = !clearing) { Text("Ya me pagó") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val mine = ledger.xCount(uid)
            val theirs = ledger.xCount(partnerUid)
            Text(
                text = "X: tú $mine · tu pareja $theirs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription =
                            "Tienes $mine X y tu pareja $theirs. Cada tres X se debe el monto a la pareja."
                    },
            )
            TextButton(onClick = { editing = true }) { Text("Cuenta y monto") }
        }
        failure?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    if (confirming) {
        val amount = ledger.amountOwedBy(partnerUid)?.let(::formatPesos) ?: "el monto"
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("¿Tu pareja ya te pagó?") },
            text = { Text("Confirma solo si ya recibiste $amount. Sus X vuelven a cero y puede volver a armar y abrir días.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    clearing = true
                    failure = null
                    scope.launch {
                        try {
                            clearPartnerDebt(ledger.coupleId, partnerUid)
                        } catch (e: FirebaseFirestoreException) {
                            Log.w(TAG, "Could not clear the partner's debt", e)
                            failure = SAVE_FAILED
                        } finally {
                            clearing = false
                        }
                    }
                }) { Text("Sí, ya me pagó") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancelar") } },
        )
    }
    if (editing) {
        LedgerSettingsDialog(uid = uid, ledger = ledger, onDone = { editing = false })
    }
}

/** "Le debes $X a tu pareja", with the account to pay to. */
@Composable
private fun DebtBanner(amount: Long?, partnerAccount: String?) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = owedText(amount), style = MaterialTheme.typography.titleMedium)
            Text(text = partnerAccount?.let { "Págale a: $it" } ?: NO_PARTNER_ACCOUNT)
            if (amount == null) Text("Todavía no anotan el monto: pónganlo en «Cuenta y monto».")
            Text("No puedes armar ni abrir días hasta que tu pareja toque «Ya me pagó».")
            Text("Mientras tanto, cada día que quede vacío te suma otra X, y cada tres X la deuda crece.")
        }
    }
}

/** Where the user gets paid, and the couple's amount; either can be left as it is. */
@Composable
private fun LedgerSettingsDialog(uid: String, ledger: Ledger, onDone: () -> Unit) {
    val savedAccount = ledger.payAccounts[uid].orEmpty()
    val savedAmount = ledger.debtAmount?.toString().orEmpty()
    var account by rememberSaveable { mutableStateOf(savedAccount) }
    var amount by rememberSaveable { mutableStateOf(savedAmount) }
    var saving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun save() {
        val newAccount = account.trim().takeIf { it.isNotEmpty() && it != savedAccount }
        val newAmount = amount.takeIf { it.isNotEmpty() && it != savedAmount }?.toLongOrNull()
        problem = when {
            account.isBlank() && savedAccount.isNotEmpty() -> "Escribe tu cuenta, o cancela para dejarla como está."
            amount.isNotEmpty() && amount != savedAmount && (newAmount ?: 0L) !in 1L..MAX_DEBT_AMOUNT ->
                "El monto va de ${formatPesos(1)} a ${formatPesos(MAX_DEBT_AMOUNT)}."
            else -> null
        }
        if (problem != null) return
        if (newAccount == null && newAmount == null) return onDone()
        saving = true
        scope.launch {
            try {
                saveLedgerSettings(ledger.coupleId, uid, newAccount, newAmount)
                onDone()
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save the ledger settings", e)
                problem = SAVE_FAILED
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDone() },
        title = { Text("Cuenta y monto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Cada día que queda vacío suma una X a quien arma. A la tercera X debe este monto a su pareja, " +
                        "y cada tres X más se le suma otra vez, hasta que pague.",
                )
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it.take(MAX_ACCOUNT_LENGTH) },
                    label = { Text("Tu cuenta para recibir el pago") },
                    supportingText = { Text("Nequi o número de cuenta") },
                    singleLine = true,
                    enabled = !saving,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { typed -> amount = typed.filter(Char::isDigit).take(9) },
                    label = { Text("Monto, en pesos") },
                    supportingText = { Text("Lo pueden cambiar los dos; cuenta desde la próxima tercera X") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !saving,
                )
                problem?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save() }, enabled = !saving) { Text(if (saving) "Guardando…" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onDone, enabled = !saving) { Text("Cancelar") } },
    )
}
