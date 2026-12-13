package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException

private const val TAG = "PairingCode"

/** What the field keeps of each edit: [codeFieldText] of the whole text. */
private val CodeInput = InputTransformation {
    val typed = asCharSequence().toString()
    val kept = codeFieldText(typed)
    if (kept != typed) replace(0, length, kept)
}

/** How the field shows its code: in two halves around [CODE_SEPARATOR] ([separatorAt]). */
private val CodeOutput = OutputTransformation {
    separatorAt(length)?.let { insert(it, CODE_SEPARATOR.toString()) }
}

/**
 * P3, the code (U3.4), from «Tengo una invitación» or with a link's code
 * ([prefill]): the page header «Escribe el código», whose arrow runs
 * [onBack] ([headerModifier] lets it reach the screen's edges), and the
 * field «Código» (text 91), centred, which uppercases, accepts a paste (a
 * code, with or without its separator, or the invitation's link) and checks
 * the code by itself once it has 8 characters: meanwhile it takes nothing
 * and «Comprobando…» shows (text 92). Each lookup's outcome is the status
 * line under the field, with «Reintentar» after a failed read; a valid one
 * goes on to P4 ([onValid]). The caller keys it by [prefill], so a newer
 * link's code starts afresh.
 */
@Composable
internal fun CodePage(
    user: FirebaseUser,
    prefill: String?,
    onValid: (StoredInvite) -> Unit,
    onBack: () -> Unit,
    headerModifier: Modifier = Modifier,
) {
    val field = rememberTextFieldState(prefill?.let(::codeFieldText).orEmpty())
    val text = field.text.toString()
    var state by remember { mutableStateOf(codeEntryFor(text)) }
    // «Reintentar» checks the same text again.
    var attempts by remember { mutableIntStateOf(0) }
    val latestValid by rememberUpdatedState(onValid)

    LaunchedEffect(text, attempts) {
        val entry = codeEntryFor(text)
        state = entry
        if (entry !is CodeEntryState.Checking) return@LaunchedEffect
        state = try {
            codeEntryOf(lookUpInvite(user, entry.code))
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not look the code up", e)
            CodeEntryState.Failed
        }
        (state as? CodeEntryState.Valid)?.let { latestValid(it.invite) }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(title = TYPE_THE_CODE, onBack = onBack, backDescription = BACK_HOME, modifier = headerModifier)
        // A single-purpose step: the field centred in the space under the header (E1).
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            OutlinedTextField(
                state = field,
                // While it checks, the code stays as typed and takes nothing (text 92): read-only, not
                // disabled, so it keeps its focus and its look (UX answer 2).
                readOnly = codeChecks(state),
                lineLimits = TextFieldLineLimits.SingleLine,
                label = { Text(CODE_LABEL) },
                textStyle = MaterialTheme.typography.headlineSmall,
                inputTransformation = CodeInput,
                outputTransformation = CodeOutput,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (codeChecks(state)) CheckingLine(Modifier.padding(top = Spacing.ControlToStatus))
            codeEntryLine(state)?.let { line ->
                EditorStatus(line, failed = true, placement = StatusPlacement.UNDER_CONTROL)
                if (codeEntryRetries(state)) {
                    SecondaryButton(
                        text = RETRY,
                        onClick = { attempts++ },
                        compact = true,
                        modifier = Modifier.padding(top = Spacing.TextToControl),
                    )
                }
            }
        }
    }
}

/** «Comprobando…» (text 92) after a small progress, 8 dp under the field, as the status line sits. */
@Composable
private fun CheckingLine(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        Text(text = CHECKING_CODE, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
