package com.calendariosorpresas.app.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.theme.LocalPalette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the name field keeps of each edit ([nameFieldEdit]): one line, at most 30 code points. */
private val NameInput = InputTransformation {
    val typed = asCharSequence().toString()
    val edit = nameFieldEdit(originalText.toString(), typed)
    if (edit.text != typed) {
        replace(0, length, edit.text)
        placeCursorBeforeCharAt(edit.cursor)
    }
}

/**
 * The name page of one of the couple's dates (answer 104; special-day-names
 * S6), a whole page over the sheet as the ledger's is: the header back to
 * «Tu cuenta y ajustes», «Fecha especial», its question, and the one-line
 * field, focused as it opens with the keyboard up, its placeholder the
 * default name, with the helper and the «N/30» counter 8 dp under it, and its
 * buttons 24 dp under those, in the flow (UX 1.1.0, item c). [initial] is the
 * text it opens with, the cursor at its end.
 *
 * Adding ([DateNaming.Add]): «Elegir el día», always enabled, and the
 * keyboard's action give the typed name to [onChooseDay]; nothing is written
 * until the day is chosen. Renaming ([DateNaming.Rename]): «Guardar» is
 * enabled only when the saved name would change ([renameSaves]); it saves
 * through [saves], waits for it as the ledger page does, and returns with
 * [onBack], or shows [RENAME_FAILED] under the field. «Cancelar», the arrow
 * and the system's back run [onBack], except while saving.
 */
@Composable
internal fun DateNamePage(
    naming: DateNaming,
    initial: String,
    ledger: Ledger,
    saves: DateSaves,
    onChooseDay: (String) -> Unit,
    onBack: () -> Unit,
) {
    val field = rememberTextFieldState(initial, initialSelection = TextRange(initial.length))
    val typed = field.text.toString()
    val latest by rememberUpdatedState(ledger)
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val renamed = (naming as? DateNaming.Rename)?.date
    val canSave = renamed != null && renameSaves(ledger.dates, renamed, typed)

    fun primary() {
        if (renamed == null) {
            onChooseDay(field.text.toString())
            return
        }
        if (saving || !renameSaves(latest.dates, renamed, field.text.toString())) return
        saving = true
        failed = false
        scope.launch {
            val saved = saves.rename(latest, renamed, field.text.toString())
            saving = false
            if (saved) onBack() else failed = true
        }
    }

    val leave = { if (!saving) onBack() }
    val side = Modifier.padding(horizontal = Spacing.Side)
    FullPage(onDismissRequest = leave) {
        val scroll = rememberScrollState()
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .verticalScroll(scroll),
        ) {
            PageHeader(
                title = DATE_NAME_TITLE,
                onBack = leave,
                backDescription = BACK_TO_ACCOUNT,
                context = ACCOUNT_TITLE,
                backEnabled = !saving,
            )
            Text(text = DATE_NAME_QUESTION, style = pageTextStyle(), modifier = side.padding(top = Spacing.TitleToText))
            NameField(
                field = field,
                readOnly = saving,
                imeAction = if (renamed == null) ImeAction.Next else ImeAction.Done,
                onAction = { default -> if (renamed == null || canSave) primary() else default() },
                modifier = side.padding(top = Spacing.TextToControl),
            )
            NameNotes(typed, side.padding(top = 8.dp))
            if (failed) EditorStatus(RENAME_FAILED, failed = true, modifier = side, placement = StatusPlacement.UNDER_CONTROL)
            // In the flow, 24 dp under the notes (UX 1.1.0, item c): the field and its action stay together
            // and the page stays top-aligned, so nothing moves when the keyboard closes.
            ButtonStack(side.padding(top = Spacing.Section)) {
                if (renamed == null) {
                    PrimaryButton(text = CHOOSE_DAY, onClick = ::primary)
                } else {
                    PrimaryButton(text = RENAME_SAVE, onClick = ::primary, enabled = canSave, busy = saving, busyText = RENAME_SAVING)
                    SecondaryButton(text = CANCEL_TEXT, onClick = onBack, enabled = !saving)
                }
            }
            Spacer(Modifier.height(Spacing.Section))
        }
    }
}

/**
 * The name's field, on the notebook's paper with an inked edge as the ledger
 * page's field: one line, «Aniversario» as its muted placeholder, the input
 * kept by [NameInput]. It takes the focus once its page's window has it, with
 * the keyboard up. [onAction] is the keyboard's action, given its default.
 */
@Composable
private fun NameField(
    field: TextFieldState,
    readOnly: Boolean,
    imeAction: ImeAction,
    onAction: (default: () -> Unit) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val paper = LocalPalette.current.almanac.notebook
    val muted = LocalPalette.current.muted
    val focus = remember { FocusRequester() }
    val window = LocalWindowInfo.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focus) {
        // The page is its own window: the field can take the focus once that window has it.
        snapshotFlow { window.isWindowFocused }.first { it }
        focus.requestFocus()
        keyboard?.show()
    }
    OutlinedTextField(
        state = field,
        readOnly = readOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        placeholder = { Text(DATE_NAME_PLACEHOLDER, color = muted) },
        textStyle = MaterialTheme.typography.bodyLarge,
        inputTransformation = NameInput,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        onKeyboardAction = { default -> onAction(default) },
        shape = RoundedCornerShape(6.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.onBackground,
            unfocusedBorderColor = colors.onBackground,
            focusedContainerColor = paper,
            unfocusedContainerColor = paper,
            disabledContainerColor = paper,
        ),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus),
    )
}

/** Under the field: the helper on the left, which may wrap, and the «N/30» counter on the right, both small and muted. */
@Composable
private fun NameNotes(typed: String, modifier: Modifier) {
    val style = MaterialTheme.typography.bodySmall
    val muted = LocalPalette.current.muted
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        Text(text = DATE_NAME_HELPER, style = style, color = muted, modifier = Modifier.weight(1f))
        Text(text = nameCounter(typed), style = style, color = muted)
    }
}
