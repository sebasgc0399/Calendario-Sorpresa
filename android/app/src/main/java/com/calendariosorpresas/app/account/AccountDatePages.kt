package com.calendariosorpresas.app.account

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.calendar.PersonalDay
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
import com.calendariosorpresas.app.ui.theme.LocalPalette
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

/**
 * A date row of the home list (A19), in the entries' row type, with no motion
 * of its own; the cap's line (answer 112) is muted body text in the rows' text
 * column, with no icon and no chevron, and nothing to tap.
 */
@Composable
internal fun DateRowEntry(row: DateRow, onClick: () -> Unit) {
    val icon = dateRowIcon(row)
    if (icon == null) {
        // A row's box and rhythm: at least 64 dp, 10 dp above and below, the text centred on its height,
        // from the rows' text column (their 20 dp margin, the 24 dp icon and its 16 dp gap).
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = 60.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Text(text = dateRowTitle(row), style = MaterialTheme.typography.bodyMedium, color = LocalPalette.current.muted)
        }
        return
    }
    AccountRow(
        icon = { ink -> DateRowIcon(icon, ink) },
        title = dateRowTitle(row),
        summary = dateRowSummary(row),
        onClick = onClick,
    )
}

/**
 * The couple's settings write the date pages make: a [birthday], the dates
 * with their names, or the person's own [personalDays]; null leaves it as it is.
 */
internal typealias CoupleDatesSave = suspend (
    coupleId: String,
    birthday: MonthDay?,
    anniversaries: Anniversaries?,
    personalDays: List<PersonalDay>?,
) -> Unit

/**
 * The date pages' saves (U2.5, U2.6), kept as long as «Tu cuenta»'s button
 * so that a write, and its failure, outlive the page and the sheet. Each
 * choice saves at once, at the picker's D1 end (A14): there is no button.
 * Writes go through [save], [saveCoupleSettings] for [uid], the dates as the
 * whole list with all their names in one write (either member edits them; the
 * last write wins), and «Días que celebras» as [uid]'s own whole list of
 * personal days (answer 110). [problem] is the last failed choice's message
 * ([SAVE_FAILED], as the ledger page says it), until the next save or [clear].
 */
@Stable
internal class DateSaves(
    private val scope: CoroutineScope,
    private val uid: String,
    private val save: CoupleDatesSave = { coupleId, birthday, anniversaries, personalDays ->
        saveCoupleSettings(coupleId, uid, birthday = birthday, anniversaries = anniversaries, personalDays = personalDays)
    },
) {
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
     * [chosen] in place of [replacing] (null: a new date, named [newName] as
     * typed on the name page) on [ledger]'s couple ([anniversaryEdit]), the
     * date and its name in one write. Returns the date the page shows from now
     * on: [chosen], or still [replacing] when the couple already keeps two
     * others. [revert] runs when the write fails.
     */
    fun setAnniversary(ledger: Ledger, replacing: MonthDay?, chosen: MonthDay, newName: String? = null, revert: () -> Unit): MonthDay? {
        val dates = ledger.dates
        return when (val edit = anniversaryEdit(dates.anniversaries, replacing, chosen, dates.anniversaryNames, newName)) {
            AnniversaryEdit.Unchanged -> chosen.also { problem = null }
            AnniversaryEdit.Full -> replacing.also { problem = SAVE_FAILED }
            is AnniversaryEdit.Write -> chosen.also { write(ledger.coupleId, anniversaries = edit.stored(), onFailed = revert) }
        }
    }

    /**
     * A rename's «Guardar» (answer 104): [date]'s name as [typed] on
     * [ledger]'s couple ([anniversaryRename]), the whole list with its names
     * in one write. Unlike a choice the page waits for it, as the ledger
     * page's «Guardar» does: true once it is saved (or there was nothing to
     * write), false when it failed.
     */
    suspend fun rename(ledger: Ledger, date: MonthDay, typed: String): Boolean {
        val dates = ledger.dates
        val edit = anniversaryRename(dates.anniversaries, dates.anniversaryNames, date, typed) as? AnniversaryEdit.Write ?: return true
        return try {
            save(ledger.coupleId, null, edit.stored(), null)
            true
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not rename the couple's date", e)
            false
        }
    }

    /** «Quitar»: [date] leaves [ledger]'s couple, with its name; nothing is written when it is not there (null, or removed meanwhile). */
    fun removeAnniversary(ledger: Ledger, date: MonthDay?) {
        val edit = anniversaryEdit(ledger.dates.anniversaries, replacing = date, chosen = null, names = ledger.dates.anniversaryNames)
        if (edit is AnniversaryEdit.Write) write(ledger.coupleId, anniversaries = edit.stored())
    }

    /**
     * A switch of «Días que celebras» (answer 110): [days] as [uid]'s whole
     * list on [ledger]'s couple, in one write; [onFailed] runs when it fails,
     * and the page says so ([CelebratedDaysChoice.problem]), not [problem].
     */
    fun setPersonalDays(ledger: Ledger, days: List<PersonalDay>, onFailed: () -> Unit) {
        launchSave(ledger.coupleId, birthday = null, anniversaries = null, personalDays = days, onFailed = onFailed)
    }

    private fun AnniversaryEdit.Write.stored() = Anniversaries(anniversaries, names)

    private fun write(coupleId: String, birthday: MonthDay? = null, anniversaries: Anniversaries? = null, onFailed: () -> Unit = {}) {
        problem = null
        launchSave(coupleId, birthday, anniversaries, personalDays = null) {
            onFailed()
            problem = SAVE_FAILED
        }
    }

    // Started undispatched, so the writes reach Firestore in the order the person made them.
    private fun launchSave(
        coupleId: String,
        birthday: MonthDay?,
        anniversaries: Anniversaries?,
        personalDays: List<PersonalDay>?,
        onFailed: () -> Unit,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                save(coupleId, birthday, anniversaries, personalDays)
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save the couple's dates", e)
                onFailed()
            }
        }
    }
}

/** «Tu cumpleaños» (U2.5): the picker on [ledger]'s saved birthday of [uid], its result first. */
@Composable
internal fun BirthdayPage(uid: String, ledger: Ledger, saves: DateSaves, onBack: () -> Unit) {
    val latest by rememberUpdatedState(ledger)
    val picker = checkNotNull(datePicker(AccountPage.Birthday, ledger.dates.birthdays[uid]))
    DatePage(
        picker = picker,
        title = picker.question,
        problem = saves.problem,
        onChosen = { saves.setBirthday(latest, it) },
        onRemoved = {},
        onBack = onBack,
    )
}

/**
 * One of the couple's dates' page (U2.6, A18), opened on [opened], or on the
 * grid for «Agregar fecha especial» when null, after its name page: then the
 * first choice writes the date with [newName], as typed there, in one write,
 * and until that choice the arrow and back return to the name page with
 * [onBackToName]. The page is titled by its date's name (answer 105) and
 * keeps the date it shows: a choice replaces it («Cambiar fecha»), «Cambiar
 * nombre» gives it to [onRename], and «Quitar» asks first ([RemoveQuestion],
 * answer 106), then deletes it and goes to [onRemoved], which closes the
 * page (A17).
 */
@Composable
internal fun AnniversaryPage(
    opened: MonthDay?,
    ledger: Ledger,
    saves: DateSaves,
    onRemoved: () -> Unit,
    onBack: () -> Unit,
    newName: String = "",
    onBackToName: (() -> Unit)? = null,
    onRename: (MonthDay) -> Unit = {},
) {
    val latest by rememberUpdatedState(ledger)
    var shown by rememberSaveable { mutableStateOf(opened?.let(::formatPickerDate)) }
    // The name the page carries while its date is not on the couple (a choice not back yet): the
    // opened date's, or the one typed for a new date.
    var carried by rememberSaveable { mutableStateOf(opened?.let(ledger.dates::anniversaryName) ?: nameOrDefault(newName)) }
    val title = anniversaryTitle(ledger.dates, parsePickerDate(shown), carried)
    SideEffect { carried = title }
    // Adding, before the first choice (or after one that failed): back is the name page's, which
    // keeps the typed name. Declared before the picker, so its month page's own back still wins.
    val backToName = onBackToName?.takeIf { opened == null && shown == null }
    BackHandler(enabled = backToName != null) { backToName?.invoke() }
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
        title = title,
        problem = saves.problem,
        onChosen = { chosen ->
            val before = shown
            val chosenText = formatPickerDate(chosen)
            // Shown first, so a failure that answers at once still puts the saved date back.
            shown = chosenText
            val now = saves.setAnniversary(latest, parsePickerDate(before), chosen, newName = newName, revert = {
                if (shown == chosenText) shown = before
            })
            if (now != chosen) shown = now?.let(::formatPickerDate)
        },
        onRemoved = {
            saves.removeAnniversary(latest, parsePickerDate(shown))
            onRemoved()
        },
        onBack = backToName ?: onBack,
        onRemoveAsked = question::ask,
        onRename = { parsePickerDate(shown)?.let(onRename) },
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
 * The question before a date leaves (UX batch S5; answer 106), in the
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
 * «¿Quitar esta fecha especial?» (answer 106) over the date's page: a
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
 * account as its context line and the [title] (the birthday's question, a
 * date's name) at 24, wrapping, then the picker, which gives each complete choice to [onChosen] and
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
    title: String,
    problem: String?,
    onChosen: (MonthDay) -> Unit,
    onRemoved: () -> Unit,
    onBack: () -> Unit,
    onRemoveAsked: ((remove: () -> Unit) -> Unit)? = null,
    onRename: () -> Unit = {},
) {
    // The page fills the sheet (fillsSheet): the title stays, and the picker gets the height under
    // it, so the hero's action block ends 24 dp over the navigation bar, all of it at first view
    // (UX 1.1.0, item a). Only a picker taller than that room scrolls, under the title.
    Column(Modifier.fillMaxSize()) {
        PageHeader(title = title, onBack = onBack, backDescription = BACK_TO_ACCOUNT, context = ACCOUNT_TITLE)
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        ) {
            val room = maxHeight - Spacing.ActionBlockBottom
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
                    onRename = onRename,
                    height = room,
                )
                Spacer(Modifier.height(Spacing.ActionBlockBottom))
            }
        }
    }
}
