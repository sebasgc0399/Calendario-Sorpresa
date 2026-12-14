package com.calendariosorpresas.app.account

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.SAVE_FAILED
import com.calendariosorpresas.app.couple.Anniversaries
import com.calendariosorpresas.app.couple.saveCoupleSettings
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.DestructiveButton
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.picker.MonthDayPicker
import com.calendariosorpresas.app.ui.picker.formatPickerDate
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.MonthDay

private const val TAG = "AccountDates"

/** A date row's icon (T40), drawn at 24 dp in [ink] from [DateIconGeometry]: no fill, round caps and joins. */
@Composable
internal fun DateRowIcon(icon: DateIcon, ink: Color) {
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / DateIconGeometry.VIEWPORT
        val stroke = DateIconGeometry.STROKE * unit
        val sheet = DateIconGeometry.sheet
        drawRoundRect(
            color = ink,
            topLeft = Offset(sheet.left * unit, sheet.top * unit),
            size = Size(sheet.width * unit, sheet.height * unit),
            cornerRadius = CornerRadius(sheet.corner * unit),
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        dateIconLines(icon).forEach { line ->
            drawLine(
                color = ink,
                start = Offset(line.x1 * unit, line.y1 * unit),
                end = Offset(line.x2 * unit, line.y2 * unit),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** A date row of the home list (A19), in the entries' row type, with no motion of its own. */
@Composable
internal fun DateRowEntry(row: DateRow, onClick: () -> Unit) {
    AccountRow(
        icon = { ink -> DateRowIcon(dateRowIcon(row), ink) },
        title = dateRowTitle(row),
        summary = dateRowSummary(row),
        onClick = onClick,
    )
}

/**
 * The date pages' saves (U2.5, U2.6), kept as long as «Tu cuenta»'s button
 * so that a write, and its failure, outlive the page and the sheet. Each
 * choice saves at once, at the picker's D1 end (A14): there is no button.
 * Writes go through [saveCoupleSettings], the anniversaries as the whole list
 * (either member edits them; the last write wins). [problem] is the last
 * failed save's message ([SAVE_FAILED], as the ledger page says it), until
 * the next save or [clear].
 */
@Stable
internal class DateSaves(private val scope: CoroutineScope, private val uid: String) {
    var problem: String? by mutableStateOf(null)
        private set

    fun clear() {
        problem = null
    }

    /** [chosen] as [uid]'s own birthday on [ledger]'s couple; nothing is written for the same day. */
    fun setBirthday(ledger: Ledger, chosen: MonthDay) {
        val birthday = birthdayWrite(ledger.dates.birthdays[uid], chosen) ?: return
        write(ledger.coupleId, birthday = birthday)
    }

    /**
     * [chosen] in place of [replacing] (null: a new anniversary) on [ledger]'s
     * couple ([anniversaryEdit]). Returns the date the page shows from now on:
     * [chosen], or still [replacing] when the couple already keeps two others.
     * [revert] runs when the write fails.
     */
    fun setAnniversary(ledger: Ledger, replacing: MonthDay?, chosen: MonthDay, revert: () -> Unit): MonthDay? {
        val dates = ledger.dates
        return when (val edit = anniversaryEdit(dates.anniversaries, replacing, chosen, dates.anniversaryNames)) {
            AnniversaryEdit.Unchanged -> chosen.also { problem = null }
            AnniversaryEdit.Full -> replacing.also { problem = SAVE_FAILED }
            is AnniversaryEdit.Write -> chosen.also { write(ledger.coupleId, anniversaries = edit.stored(), onFailed = revert) }
        }
    }

    /** «Quitar»: [date] leaves [ledger]'s couple, with its name; nothing is written when it is not there (null, or removed meanwhile). */
    fun removeAnniversary(ledger: Ledger, date: MonthDay?) {
        val edit = anniversaryEdit(ledger.dates.anniversaries, replacing = date, chosen = null, names = ledger.dates.anniversaryNames)
        if (edit is AnniversaryEdit.Write) write(ledger.coupleId, anniversaries = edit.stored())
    }

    private fun AnniversaryEdit.Write.stored() = Anniversaries(anniversaries, names)

    // Started undispatched, so the writes reach Firestore in the order the person made them.
    private fun write(coupleId: String, birthday: MonthDay? = null, anniversaries: Anniversaries? = null, onFailed: () -> Unit = {}) {
        problem = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                saveCoupleSettings(coupleId, uid, birthday = birthday, anniversaries = anniversaries)
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save the couple's dates", e)
                onFailed()
                problem = SAVE_FAILED
            }
        }
    }
}

/** «Tu cumpleaños» (U2.5): the picker on [ledger]'s saved birthday of [uid], its result first. */
@Composable
internal fun BirthdayPage(uid: String, ledger: Ledger, saves: DateSaves, onBack: () -> Unit) {
    val latest by rememberUpdatedState(ledger)
    DatePage(
        picker = checkNotNull(datePicker(AccountPage.Birthday, ledger.dates.birthdays[uid])),
        problem = saves.problem,
        onChosen = { saves.setBirthday(latest, it) },
        onRemoved = {},
        onBack = onBack,
    )
}

/**
 * An anniversary's page (U2.6, A18), opened on [opened], or on the grid for
 * «Agregar aniversario» when null. The page keeps the date it shows: a choice
 * replaces it, and «Quitar» asks first ([RemoveQuestion], text 96), then
 * deletes it and goes to [onRemoved], which closes the page (A17).
 */
@Composable
internal fun AnniversaryPage(opened: MonthDay?, ledger: Ledger, saves: DateSaves, onRemoved: () -> Unit, onBack: () -> Unit) {
    val latest by rememberUpdatedState(ledger)
    var shown by rememberSaveable { mutableStateOf(opened?.let(::formatPickerDate)) }
    val question = remember { RemoveQuestion() }
    val scope = rememberCoroutineScope()
    val animate = remember { animatorsEnabled() }
    // A «Quitar» already confirmed still removes the date when the page leaves inside the dialog's fade.
    val latestShown by rememberUpdatedState(shown)
    DisposableEffect(question) {
        onDispose { if (question.pageLeft()) saves.removeAnniversary(latest, parsePickerDate(latestShown)) }
    }
    if (question.asking) {
        val asked = question.round
        RemoveAnniversaryDialog(question, onGone = {
            // The dialog's own exit fade plays over the page, which stays still; only then does the date go.
            scope.launch {
                delay(removalDelayMs(animate))
                question.dialogGone(asked)
            }
        })
    }
    DatePage(
        picker = checkNotNull(datePicker(AccountPage.Anniversary(opened), parsePickerDate(shown))),
        problem = saves.problem,
        onChosen = { chosen ->
            val before = shown
            val chosenText = formatPickerDate(chosen)
            // Shown first, so a failure that answers at once still puts the saved date back.
            shown = chosenText
            val now = saves.setAnniversary(latest, parsePickerDate(before), chosen, revert = {
                if (shown == chosenText) shown = before
            })
            if (now != chosen) shown = now?.let(::formatPickerDate)
        },
        onRemoved = {
            saves.removeAnniversary(latest, parsePickerDate(shown))
            onRemoved()
        },
        onBack = onBack,
        onRemoveAsked = question::ask,
    )
}

/** The dialog's default exit fade, which Compose's Dialog reports no end of. */
private const val DIALOG_EXIT_MS = 150L

/**
 * How long the anniversary waits after the question is dismissed before it
 * goes and the page closes: the dialog's exit fade, or nothing when
 * animations are off (ANIMATOR_DURATION_SCALE 0).
 */
internal fun removalDelayMs(animate: Boolean): Long = if (animate) DIALOG_EXIT_MS else 0L

/**
 * The question before an anniversary leaves (UX batch S5, text 96), in the
 * order UX asked for: [ask] only shows it; [confirm] hides it and keeps the
 * `remove`, which runs once at [dialogGone], once the dialog has faded out
 * over the page ([removalDelayMs]), so it never shows over «Tu cuenta».
 * [cancel], or a dialog that leaves unanswered, removes nothing; a removal
 * already confirmed is not asked again.
 */
@Stable
internal class RemoveQuestion {
    var asking: Boolean by mutableStateOf(false)
        private set
    private var pending: (() -> Unit)? = null
    private var confirmed = false

    /**
     * Which [ask] the question is on. Its dialog hands it back to
     * [dialogGone], so a cancelled dialog whose fade ends late can't end a
     * question asked again meanwhile.
     */
    var round: Int = 0
        private set

    fun ask(remove: () -> Unit) {
        if (confirmed) return
        round++
        pending = remove
        confirmed = false
        asking = true
    }

    fun cancel() {
        pending = null
        asking = false
    }

    fun confirm() {
        if (!asking) return
        confirmed = true
        asking = false
    }

    /** The dialog shown for [asked] has faded out; a later question's dialog is not this one's to end. */
    fun dialogGone(asked: Int) {
        if (asked != round) return
        val remove = pending.takeIf { confirmed }
        pending = null
        confirmed = false
        remove?.invoke()
    }

    /**
     * The page left while a confirmed removal still waited out the dialog's
     * fade: true when the date must still go (the caller removes it without
     * closing the page, which is already leaving); nothing then runs again.
     */
    fun pageLeft(): Boolean {
        val removes = confirmed && pending != null
        pending = null
        confirmed = false
        return removes
    }
}

/**
 * «¿Quitar este aniversario?» (text 96) over the anniversary's page: a
 * Destructive «Quitar» and «Cancelar» under it, coming and going with the
 * dialog's default fade. [onGone] runs as it is dismissed, answered or not.
 */
@Composable
private fun RemoveAnniversaryDialog(question: RemoveQuestion, onGone: () -> Unit) {
    val latestGone by rememberUpdatedState(onGone)
    // Declared before the dialog, so it is forgotten after it: the dialog's window is already dismissed.
    DisposableEffect(question) { onDispose { latestGone() } }
    PaperDialog(title = REMOVE_ANNIVERSARY_TITLE, text = REMOVE_ANNIVERSARY_TEXT, onDismissRequest = question::cancel) {
        DestructiveButton(text = REMOVE_ANNIVERSARY_CONFIRM, onClick = question::confirm)
        SecondaryButton(text = CANCEL_TEXT, onClick = question::cancel)
    }
}

/**
 * A date's page in «Tu cuenta» (A14, A18): the page header (F6) with the
 * account as its context line and the [picker]'s question line as the
 * title, then the picker, which gives each complete choice to [onChosen] and
 * an anniversary's «Quitar» to [onRemoved], after [onRemoveAsked] when there
 * is one; [problem] is a failed save, directly above the result's action
 * block (F5). A back on the grid or the result is the sheet's (back to the
 * list); the month page's is the picker's own.
 *
 * The picker shows its result as the hero page (B), whose region ends with
 * the action block; the page ends 24 dp under it, over the navigation bar's
 * inset, so the block sits at the inset + 24 dp. The padding adds only the
 * part of the inset that nothing around the page has taken already.
 */
@Composable
private fun DatePage(
    picker: DatePicker,
    problem: String?,
    onChosen: (MonthDay) -> Unit,
    onRemoved: () -> Unit,
    onBack: () -> Unit,
    onRemoveAsked: ((remove: () -> Unit) -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
    ) {
        PageHeader(title = picker.question, onBack = onBack, backDescription = BACK_TO_ACCOUNT, context = ACCOUNT_TITLE)
        MonthDayPicker(
            value = picker.value,
            mode = picker.mode,
            startOnResult = picker.startOnResult,
            onChosen = { text -> parsePickerDate(text)?.let(onChosen) },
            onRemoved = onRemoved,
            // The action block's 20 dp side margins.
            modifier = Modifier.padding(horizontal = Spacing.Side),
            resultLayout = picker.resultLayout,
            actionsStatus = problem,
            onRemoveAsked = onRemoveAsked,
        )
        Spacer(Modifier.height(Spacing.ActionBlockBottom))
    }
}
