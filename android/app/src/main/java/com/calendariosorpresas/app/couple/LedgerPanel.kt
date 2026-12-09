package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.account.AlmanacButton
import com.calendariosorpresas.app.account.PaperDialog
import com.calendariosorpresas.app.account.PlainButton
import com.calendariosorpresas.app.ui.almanac.MarkInk
import com.calendariosorpresas.app.ui.almanac.NotebookCard
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.almanac.XCard
import com.calendariosorpresas.app.ui.almanac.countBefore
import com.calendariosorpresas.app.ui.almanac.markInView
import com.calendariosorpresas.app.ui.theme.AlfaSlabOne
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

private const val TAG = "LedgerPanel"

/** A ledger write that failed: Firestore, the connection or the rules. */
internal const val SAVE_FAILED = "No se pudo guardar. Revisa tu conexión e inténtalo de nuevo."

private val pesos = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO"))

/** "$50.000", the way the couple writes pesos. */
fun formatPesos(amount: Long): String = "$" + pesos.format(amount)

private fun owedText(amount: Long?): String =
    amount?.let { "Le debes ${formatPesos(it)} a tu pareja" } ?: "Le debes a tu pareja"

private const val NO_PARTNER_ACCOUNT = "Tu pareja aún no anotó su cuenta para recibir el pago."

// The amount is not set in the app ("no lo pondré yo", answer 43), so nobody is told to set it here.
internal const val NO_AMOUNT = "Todavía no hay un monto definido."

/** «Cuenta y monto»'s problem when a saved account is erased: it stays unless the user cancels. */
internal const val ACCOUNT_BLANK = "Escribe tu cuenta, o cancela para dejarla como está."

/** What «Guardar» in «Cuenta y monto» does with the account typed. */
internal sealed interface SettingsStep {
    /** Nothing to write: the settings close. */
    data object Close : SettingsStep

    /** [account] is written ([saveLedgerSettings]); the settings close once it is saved. */
    data class Write(val account: String) : SettingsStep

    /** The settings stay open and say why ([message]). */
    data class Problem(val message: String) : SettingsStep
}

/**
 * «Guardar» with the account [typed] and the one [saved]: an erased saved
 * account is a problem; a blank one, or the same once trimmed, writes nothing;
 * anything else is written trimmed.
 */
internal fun settingsStep(typed: String, saved: String): SettingsStep = when {
    typed.isBlank() && saved.isNotEmpty() -> SettingsStep.Problem(ACCOUNT_BLANK)
    else -> typed.trim().takeIf { it.isNotEmpty() && it != saved }?.let(SettingsStep::Write) ?: SettingsStep.Close
}

/** The creditor's card: what the partner owes, or, with no amount set, that it is the third X's. */
internal fun owedToYouText(amount: Long?): String =
    amount?.let { "Tu pareja te debe ${formatPesos(it)}." } ?: "Tu pareja te debe el monto de la tercera X."

/** «Ya me pagó»'s question (board Cuenta-YaPago). */
internal const val PAID_TITLE = "¿Tu pareja ya te pagó?"

/** What confirming «Ya me pagó» means: the [amount] received, and the partner's X back to zero. */
internal fun paidQuestionText(amount: Long?): String =
    "Confirma solo si ya recibiste ${amount?.let(::formatPesos) ?: "el monto"}. " +
        "Sus X vuelven a cero y puede volver a armar y abrir días."

/**
 * «Ya me pagó»: the creditor asks ([ask]), the question shows while
 * [confirming], and confirming clears the partner's debt. While the write runs
 * ([clearing]) the button takes no second tap; a failed write leaves [failure].
 */
@Stable
internal class PaidFlow {
    var confirming by mutableStateOf(false)
        private set
    var clearing by mutableStateOf(false)
        private set
    var failure by mutableStateOf<String?>(null)
        private set

    /** Whether «Ya me pagó» takes a tap: not while the last confirmation is being written. */
    val canAsk: Boolean get() = !clearing

    fun ask() {
        confirming = true
    }

    fun cancel() {
        confirming = false
    }

    /**
     * Closes the question and runs [clear] in [scope]: it writes the payment
     * and tells whether it was saved. The states change at once, before the
     * write starts, so a second tap finds the button held.
     */
    fun confirm(scope: CoroutineScope, clear: suspend () -> Boolean): Job {
        confirming = false
        clearing = true
        failure = null
        return scope.launch {
            try {
                if (!clear()) failure = SAVE_FAILED
            } finally {
                clearing = false
            }
        }
    }
}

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
 * The ledger of the user's complete couple as it comes: [ledger] is null
 * while it loads or when the user is not paired; [answered] tells the two
 * apart, once Firestore has answered.
 */
@Stable
class LedgerWatch {
    var ledger by mutableStateOf<Ledger?>(null)
        internal set
    var answered by mutableStateOf(false)
        internal set
}

/**
 * The [LedgerWatch] of [uid]'s couple, kept up to date while shown. [reloadKey]
 * looks for the couple again, for example after pairing.
 */
@Composable
fun rememberLedgerWatch(uid: String, reloadKey: Any?): LedgerWatch {
    val watch = remember(uid) { LedgerWatch() }
    DisposableEffect(uid, reloadKey) {
        val registration = listenToPairedLedger(uid) { found ->
            watch.ledger = found
            watch.answered = true
        }
        onDispose { registration.remove() }
    }
    return watch
}

/**
 * The ledger of the user's complete couple, kept up to date while shown; null
 * while it loads or when the user is not paired. [reloadKey] looks for the
 * couple again, for example after pairing.
 */
@Composable
fun rememberLedger(uid: String, reloadKey: Any?): Ledger? = rememberLedgerWatch(uid, reloadKey).ledger

/** The debt banner's last line (S7, approved by the couple): a grace month's empty days add no X. */
internal const val DEBT_WHILE_OWING =
    "Mientras tanto, cada día que quede vacío te suma otra X (salvo en un mes de gracia), y cada tres X la deuda crece."

/** The rules of the X in the settings, in order: the X and the debt, then the grace month (S7). */
internal val LEDGER_RULES = listOf(
    "Cada día que queda vacío suma una X a quien arma. A la tercera X debe el monto a su pareja, " +
        "y cada tres X más se le suma otra vez, hasta que pague.",
    "Si el calendario se crea a menos de 15 días de su mes, o con el mes ya empezado, ese primer mes " +
        "es de gracia: sus días vacíos no suman X.",
)

/** The pencil X on the debt card: one per X, up to the third, which opened the debt. */
internal fun debtCardMarks(xCount: Long): Int = xCount.coerceIn(0, X_FOR_DEBT.toLong()).toInt()

/**
 * The days of the X on the debt card, oldest first, for their pencil marks'
 * ids: the [count] latest of the debtor's [xDays] (each a day that cost them
 * an X, with when it was left empty) up to the debt's opening ([since]), which
 * the third X opened. Without [since], the latest X stand in. Fewer when fewer
 * are found.
 */
internal fun debtXDates(xDays: List<Pair<LocalDate, Instant>>, since: Instant?, count: Int): List<LocalDate> =
    xDays.filter { (_, emptyAt) -> since == null || !emptyAt.isAfter(since) }
        .map { it.first }
        .distinct()
        .sorted()
        .takeLast(count)

/** The debt card's three X (board Cal-Deuda), oldest to newest, each a 96x40 mark at 1:1. */
private val debtMarks = listOf(PencilAsset.DEBT_X1, PencilAsset.DEBT_X2, PencilAsset.DEBT_X3)

/**
 * The debtor's card, above the countdown (board Cal-Deuda): what they owe and
 * to whom, the X that opened the debt, where to pay, and what stays closed
 * until the partner taps «Ya me pagó». Nothing when [uid] owes nothing. Each
 * X draws on with its [markInk] by place, left to right; null draws it whole.
 */
@Composable
fun DebtCard(
    uid: String,
    ledger: Ledger,
    modifier: Modifier = Modifier,
    markInk: (place: Int) -> MarkInk? = { null },
) {
    val partnerUid = ledger.partnerOf(uid) ?: return
    if (!ledger.owes(uid)) return
    DebtBanner(
        amount = ledger.amountOwedBy(uid),
        partnerAccount = ledger.payAccounts[partnerUid],
        marks = debtCardMarks(ledger.xCount(uid)),
        markInk = markInk,
        modifier = modifier,
    )
}

/** Both X counts in one line, the person's first (boards Cuenta-Cobro and Cuenta-Hoja). */
internal fun xTally(mine: Long, theirs: Long): String = "X: tú $mine · tu pareja $theirs"

/**
 * The creditor's card (board Cuenta-Cobro), above the grid as [DebtCard] is
 * for the debtor: what the partner owes, their X up to the third, both X
 * counts and «Ya me pagó», which asks first (board Cuenta-YaPago) and then
 * clears the partner's debt and X. Nothing while the partner owes nothing,
 * except a failed «Ya me pagó», which stays said. Keep the call in place while
 * the couple is shown: the write and its failure outlive the card, which
 * leaves as soon as the phone writes the payment, before the server answers.
 */
@Composable
fun CreditCard(uid: String, ledger: Ledger, modifier: Modifier = Modifier) {
    val partnerUid = ledger.partnerOf(uid) ?: return
    val paid = remember { PaidFlow() }
    val scope = rememberCoroutineScope()
    val owed = ledger.owes(partnerUid)
    val amount = ledger.amountOwedBy(partnerUid)

    if (owed || paid.failure != null) {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (owed) {
                CreditBanner(
                    amount = amount,
                    tally = xTally(mine = ledger.xCount(uid), theirs = ledger.xCount(partnerUid)),
                    marks = debtCardMarks(ledger.xCount(partnerUid)),
                    canPay = paid.canAsk,
                    onPaid = paid::ask,
                )
            }
            paid.failure?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }

    if (paid.confirming) {
        PaperDialog(title = PAID_TITLE, text = paidQuestionText(amount), onDismissRequest = paid::cancel) {
            AlmanacButton(
                text = "Sí, ya me pagó",
                onClick = { paid.confirm(scope) { clearDebtOf(ledger.coupleId, partnerUid) } },
                modifier = Modifier.padding(top = 20.dp),
            )
            PlainButton("Cancelar", onClick = paid::cancel, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/**
 * The X of the couple, below the grid: both X counts and «Cuenta y monto»
 * (each one's account; the shared amount, read-only, since only the developer
 * sets it, from the console), and, while [credit], the creditor's card
 * ([CreditCard]) above them. The debtor's card is [DebtCard], above the
 * countdown. A count waits for the new X of its
 * owner still [landing] on the page, and then fades to its value (x-lapiz §3).
 * [beside]: a card that sits to the left of «Las X», each half the width and
 * as tall as the other, «Las X» with one line per member (board Cal-Armo: the
 * builder's «Por llenar»); without it «Las X» takes the whole width. [credit]:
 * false when the page shows [CreditCard] itself, above the grid as on board
 * Cuenta-Cobro.
 */
@Composable
fun LedgerPanel(
    uid: String,
    ledger: Ledger,
    modifier: Modifier = Modifier,
    landing: (owner: String) -> Int = { 0 },
    beside: (@Composable (Modifier) -> Unit)? = null,
    credit: Boolean = true,
) {
    val partnerUid = ledger.partnerOf(uid) ?: return
    var editing by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (credit) CreditCard(uid = uid, ledger = ledger)
        Column {
            val mine = ledger.xCount(uid)
            val theirs = ledger.xCount(partnerUid)
            if (beside == null) {
                XCard(
                    mine = mine,
                    theirs = theirs,
                    mineShown = countBefore(mine, landing(uid)),
                    theirsShown = countBefore(theirs, landing(partnerUid)),
                )
            } else {
                // At a large font size either card grows, and the other grows with it.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(IntrinsicSize.Min),
                ) {
                    beside(Modifier.weight(1f).fillMaxHeight())
                    XCard(
                        mine = mine,
                        theirs = theirs,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        mineShown = countBefore(mine, landing(uid)),
                        theirsShown = countBefore(theirs, landing(partnerUid)),
                        stacked = true,
                    )
                }
            }
            TextButton(onClick = { editing = true }, modifier = Modifier.align(Alignment.End)) { Text("Cuenta y monto") }
        }
    }

    if (editing) {
        LedgerSettingsDialog(uid = uid, ledger = ledger, onDone = { editing = false })
    }
}

/** «Ya me pagó»'s write ([clearPartnerDebt]): whether it was saved. */
private suspend fun clearDebtOf(coupleId: String, partnerUid: String): Boolean =
    try {
        clearPartnerDebt(coupleId, partnerUid)
        true
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "Could not clear the partner's debt", e)
        false
    }

/**
 * "Le debes $X a tu pareja" on a notebook page taped a little askew (board
 * Cal-Deuda): the amount large, the debt's pencil X beside it ([marks], each
 * drawn on with its [markInk]), the account to pay to, and what stays closed
 * meanwhile.
 */
@Composable
private fun DebtBanner(
    amount: Long?,
    partnerAccount: String?,
    marks: Int,
    markInk: (place: Int) -> MarkInk?,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val strong = AlmanacType.notebookLine.copy(fontWeight = FontWeight.Medium)
    Box(modifier = modifier.fillMaxWidth().graphicsLayer { rotationZ = -0.6f }) {
        NotebookCard {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { contentDescription = owedText(amount) },
                ) {
                    if (amount == null) {
                        Text(text = owedText(null), style = strong)
                    } else {
                        Text(text = "Le debes", style = strong)
                        BasicText(
                            text = formatPesos(amount),
                            style = DebtAmount.copy(color = colors.primary),
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = DebtAmount.fontSize),
                        )
                        Text(text = "a tu pareja", style = strong)
                    }
                }
                if (marks > 0) {
                    Box(modifier = Modifier.padding(top = 14.dp).size(width = 96.dp, height = 40.dp)) {
                        debtMarks.take(marks).forEachIndexed { place, mark ->
                            val ink = markInk(place)
                            PencilMark(
                                asset = mark,
                                color = colors.primary,
                                progress = ink?.let { { stroke -> it.progress(stroke) } } ?: { 1f },
                                modifier = Modifier.matchParentSize().markInView(ink),
                            )
                        }
                    }
                }
            }
            Text(
                text = partnerAccount?.let {
                    buildAnnotatedString {
                        append("Págale a: ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(it) }
                    }
                } ?: AnnotatedString(NO_PARTNER_ACCOUNT),
                style = AlmanacType.notebookLine,
            )
            if (amount == null) Text(text = NO_AMOUNT, style = AlmanacType.notebookLine)
            Text(
                text = "No puedes armar ni abrir días hasta que tu pareja toque «Ya me pagó».",
                style = AlmanacType.notebookLine,
            )
            Text(text = DEBT_WHILE_OWING, style = AlmanacType.notebookLine.copy(fontSize = 12.sp), color = palette.muted)
        }
        NotebookTape()
    }
}

/** The tape that holds a notebook page to the sheet (boards Cal-Deuda, Cuenta-Cobro and Cuenta-Monto). */
@Composable
internal fun BoxScope.NotebookTape() {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (-9).dp)
            .graphicsLayer { rotationZ = 2f }
            .size(width = 64.dp, height = 18.dp)
            .shadow(1.dp, RectangleShape)
            .background(LocalPalette.current.locked.copy(alpha = 0.85f)),
    )
}

/**
 * "Tu pareja te debe" on a notebook page taped a little askew (board
 * Cuenta-Cobro): the [amount] large, the partner's X up to the third
 * ([marks]), whole, beside it, the [tally] of both X and «Ya me pagó», held
 * while a payment is being written ([canPay]).
 */
@Composable
private fun CreditBanner(amount: Long?, tally: String, marks: Int, canPay: Boolean, onPaid: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val strong = AlmanacType.notebookLine.copy(fontWeight = FontWeight.Medium)
    Box(modifier = Modifier.fillMaxWidth().graphicsLayer { rotationZ = -0.6f }) {
        NotebookCard {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { contentDescription = owedToYouText(amount) },
                ) {
                    if (amount == null) {
                        Text(text = owedToYouText(null), style = strong)
                    } else {
                        Text(text = "Tu pareja te debe", style = strong)
                        BasicText(
                            text = formatPesos(amount),
                            style = DebtAmount.copy(color = colors.primary),
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = DebtAmount.fontSize),
                        )
                    }
                }
                if (marks > 0) {
                    Box(modifier = Modifier.padding(top = 14.dp).size(width = 96.dp, height = 40.dp)) {
                        debtMarks.take(marks).forEach { mark ->
                            PencilMark(asset = mark, color = colors.primary, modifier = Modifier.matchParentSize())
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Text(
                    text = tally,
                    style = AlmanacType.notebookLine.copy(fontSize = 13.sp),
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onPaid,
                    enabled = canPay,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        // Busy rather than unavailable: the same colors, a little faded.
                        disabledContainerColor = colors.primary.copy(alpha = 0.7f),
                        disabledContentColor = colors.onPrimary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(text = "Ya me pagó", style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 19.sp))
                }
            }
        }
        NotebookTape()
    }
}

/** The amount owed on the debt card, 40 on 48 lines as on the board: two of the notebook's rules. */
private val DebtAmount = TextStyle(
    fontFamily = AlfaSlabOne,
    fontSize = 40.sp,
    lineHeight = 48.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/**
 * Where the user gets paid. The couple's amount shows read-only: the developer sets it from the
 * Firebase console (answer 43), and the rules refuse a client write that changes it.
 */
@Composable
private fun LedgerSettingsDialog(uid: String, ledger: Ledger, onDone: () -> Unit) {
    val savedAccount = ledger.payAccounts[uid].orEmpty()
    var account by rememberSaveable { mutableStateOf(savedAccount) }
    var saving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun save() {
        val step = settingsStep(typed = account, saved = savedAccount)
        problem = (step as? SettingsStep.Problem)?.message
        if (step !is SettingsStep.Write) {
            if (step == SettingsStep.Close) onDone()
            return
        }
        saving = true
        scope.launch {
            try {
                saveLedgerSettings(ledger.coupleId, uid, step.account)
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
                LEDGER_RULES.forEach { Text(it) }
                Text(ledger.debtAmount?.let { "Monto: ${formatPesos(it)}." } ?: NO_AMOUNT)
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it.take(MAX_ACCOUNT_LENGTH) },
                    label = { Text("Tu cuenta para recibir el pago") },
                    supportingText = { Text("Nequi o número de cuenta") },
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
