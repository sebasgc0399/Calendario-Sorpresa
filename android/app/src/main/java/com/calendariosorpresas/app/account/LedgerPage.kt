package com.calendariosorpresas.app.account

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.couple.LEDGER_RULES
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.MAX_ACCOUNT_LENGTH
import com.calendariosorpresas.app.couple.NO_AMOUNT
import com.calendariosorpresas.app.couple.NotebookTape
import com.calendariosorpresas.app.couple.SAVE_FAILED
import com.calendariosorpresas.app.couple.SettingsStep
import com.calendariosorpresas.app.couple.formatPesos
import com.calendariosorpresas.app.couple.saveLedgerSettings
import com.calendariosorpresas.app.couple.settingsStep
import com.calendariosorpresas.app.ui.almanac.MarkQueue
import com.calendariosorpresas.app.ui.almanac.MotionClock
import com.calendariosorpresas.app.ui.almanac.NotebookCard
import com.calendariosorpresas.app.ui.almanac.PENCIL_READ_MS
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.almanac.PencilSeen
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.markInView
import com.calendariosorpresas.app.ui.theme.AlfaSlabOne
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "LedgerPage"

/**
 * Board Cuenta-Monto, a whole page over the sheet: how the X work (the grace
 * month's rule included, S7), each person's X in three boxes, the amount,
 * read-only (the developer sets it from the console, answer 43), and where
 * the person gets paid, saved with «Guardar» as the settings always were
 * ([settingsStep]: only their own account is written). The arrow, «Cancelar»
 * and the system's back return to the sheet, except while saving.
 */
@Composable
internal fun LedgerPage(uid: String, ledger: Ledger, onBack: () -> Unit) {
    val partnerUid = ledger.partnerOf(uid) ?: return
    val savedAccount = ledger.payAccounts[uid].orEmpty()
    var account by rememberSaveable { mutableStateOf(savedAccount) }
    var saving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun save() {
        val step = settingsStep(typed = account, saved = savedAccount)
        problem = (step as? SettingsStep.Problem)?.message
        if (step !is SettingsStep.Write) {
            if (step == SettingsStep.Close) onBack()
            return
        }
        saving = true
        scope.launch {
            try {
                saveLedgerSettings(ledger.coupleId, uid, step.account)
                onBack()
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save the ledger settings", e)
                problem = SAVE_FAILED
            } finally {
                saving = false
            }
        }
    }

    val leave = { if (!saving) onBack() }
    Dialog(onDismissRequest = leave, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    IconButton(onClick = leave, enabled = !saving) {
                        Icon(painterResource(R.drawable.account_back), contentDescription = BACK_TO_ACCOUNT, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = ACCOUNT_TITLE,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = LocalPalette.current.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(48.dp))
                }
                Text(
                    text = LEDGER_ENTRY,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(start = 20.dp, top = 4.dp, end = 20.dp)
                        .semantics { heading() },
                )
                RulesCard(Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp))
                XBoxesSection(uid, partnerUid, ledger, Modifier.padding(start = 20.dp, top = 24.dp, end = 20.dp))
                AmountLine(ledger.debtAmount, Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp))
                AccountField(
                    account = account,
                    onChange = { account = it.take(MAX_ACCOUNT_LENGTH) },
                    enabled = !saving,
                    modifier = Modifier.padding(start = 20.dp, top = 24.dp, end = 20.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 20.dp, top = 22.dp, end = 20.dp),
                ) {
                    PlainButton(
                        "Cancelar",
                        onClick = onBack,
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                    )
                    AlmanacButton(
                        text = if (saving) "Guardando…" else "Guardar",
                        onClick = ::save,
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                    )
                }
                problem?.let { SaveFailed(it) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** How the X work, on a notebook page taped a little askew (board Cuenta-Monto): the X and the debt, then the grace month. */
@Composable
private fun RulesCard(modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = -0.5f },
    ) {
        NotebookCard {
            LEDGER_RULES.forEach { Text(text = it, style = AlmanacType.notebookLine) }
        }
        NotebookTape()
    }
}

/** The X boxes' days, for the [owners] they were read for. */
private data class LoadedBoxes(val owners: List<BoxOwner>, val dates: Map<String, XDates>)

/**
 * Both people's X, three boxes each (board Cuenta-Monto), read as one
 * sentence. The boxes stay blank until the days of their X are in; then each
 * X not seen yet draws on in pencil, in date order and 120 ms apart, once it
 * is on screen and nothing covers the page (x-lapiz: «Lo mismo en las casillas
 * de la cuenta»). An X seen before shows whole; nothing vibrates.
 */
@Composable
private fun XBoxesSection(uid: String, partnerUid: String, ledger: Ledger, modifier: Modifier) {
    val owners = listOf(boxOwner(ledger, uid), boxOwner(ledger, partnerUid))
    val loaded by produceState<LoadedBoxes?>(null, owners) { value = LoadedBoxes(owners, loadBoxDates(uid, owners)) }
    val dates = loaded?.takeIf { it.owners == owners }?.dates
    val mine = xBoxes(owners[0], dates?.get(uid))
    val theirs = xBoxes(owners[1], dates?.get(partnerUid))

    // The person's seen marks, read once as the page opens, so what draws now is still next time.
    val context = LocalContext.current
    val queue = remember(uid) { MarkQueue(uid, PencilSeen.of(context), animatorsEnabled()) }
    val planned = boxMarks(mine + theirs).map { it to queue.ink(it) }
    val marks = rememberUpdatedState(planned)
    val ready = rememberUpdatedState(dates != null)
    LaunchedEffect(queue) {
        val effect = this
        snapshotFlow { ready.value }.first { it }
        val clock = MotionClock.start()
        queue.play(effect, clock, marks.value, PENCIL_READ_MS)
        // X that come while the page is open (a new day left empty) queue after the read delay.
        snapshotFlow { marks.value }.collect { later -> queue.play(effect, clock, later, clock.now() + PENCIL_READ_MS) }
    }
    // Once the boxes' days are in, the box X no longer in them (erased after «Ya me pagó») are
    // forgotten (x-lapiz: "Prune ids whose X no longer exist"); an owner read only in part keeps theirs.
    LaunchedEffect(loaded) {
        val boxes = loaded ?: return@LaunchedEffect
        val complete = boxes.dates.filterValues { it.complete }.keys
        val shown = boxes.owners.flatMap { boxMarks(xBoxes(it, boxes.dates[it.uid])) }.mapTo(mutableSetOf()) { it.id }
        PencilSeen.of(context).prune(uid) { keepsBoxMark(it, complete, shown) }
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    SideEffect { queue.covered = !focused }

    val muted = LocalPalette.current.muted
    Column(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = xBoxesDescription(ledger.xCount(uid), ledger.xCount(partnerUid))
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BoxesOf("Tú", mine, queue, Modifier.weight(1f))
            BoxesOf("Tu pareja", theirs, queue, Modifier.weight(1f))
        }
        Text(
            text = "A la tercera, se paga",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = muted,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** One person's name over their three boxes. */
@Composable
private fun BoxesOf(who: String, boxes: List<XBox>, queue: MarkQueue, modifier: Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Text(text = who, style = MaterialTheme.typography.labelLarge.copy(lineHeight = 17.sp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            boxes.forEach { XBoxCell(it, queue) }
        }
    }
}

/**
 * A 40 dp dashed box and its X: the kit's box X stretched into the box inset
 * 7 dp inside its border, 23 dp square (x-lapiz, Cuenta-Monto), drawn on with
 * its ink when it is a mark, whole when its day is unknown.
 */
@Composable
private fun XBoxCell(box: XBox, queue: MarkQueue) {
    val line = LocalPalette.current.muted.copy(alpha = 0.6f)
    Box(
        Modifier
            .size(40.dp)
            .drawBehind {
                val width = 1.5.dp.toPx()
                drawRoundRect(
                    color = line,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5.dp.toPx(), 3.dp.toPx()))),
                )
            },
    ) {
        val ink = (box as? XBox.Marked)?.let { queue.ink(it.mark) }
        if (box is XBox.Marked || box == XBox.Still) {
            PencilMark(
                asset = PencilAsset.BOX_X,
                color = MaterialTheme.colorScheme.primary,
                progress = ink?.let { { stroke -> it.progress(stroke) } } ?: { 1f },
                modifier = Modifier
                    .padding(8.5.dp)
                    .fillMaxSize()
                    .markInView(ink),
            )
        }
    }
}

/** The couple's amount under a rule, large in the palette's primary; or that there is none yet. */
@Composable
private fun AmountLine(amount: Long?, modifier: Modifier) {
    val muted = LocalPalette.current.muted
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(muted.copy(alpha = 0.3f)),
        )
        if (amount == null) {
            Text(
                text = NO_AMOUNT,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = muted,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = "Monto",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.alignByBaseline(),
                )
                BasicText(
                    text = formatPesos(amount),
                    style = AmountStyle.copy(color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.End),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = AmountStyle.fontSize),
                    modifier = Modifier
                        .weight(1f)
                        .alignByBaseline(),
                )
            }
        }
    }
}

/** The amount on board Cuenta-Monto: Alfa Slab One 30. */
private val AmountStyle = TextStyle(fontFamily = AlfaSlabOne, fontSize = 30.sp, lineHeight = 32.sp)

/**
 * Where the person gets paid: the field on the notebook's paper with an inked
 * edge (board Cuenta-Monto), its words and its hint as the settings had them.
 */
@Composable
private fun AccountField(account: String, onChange: (String) -> Unit, enabled: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val paper = LocalPalette.current.almanac.notebook
    OutlinedTextField(
        value = account,
        onValueChange = onChange,
        label = { Text("Tu cuenta para recibir el pago") },
        supportingText = { Text("Nequi o número de cuenta") },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.onBackground,
            unfocusedBorderColor = colors.onBackground,
            focusedLabelColor = colors.onBackground,
            focusedContainerColor = paper,
            unfocusedContainerColor = paper,
            disabledContainerColor = paper,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
