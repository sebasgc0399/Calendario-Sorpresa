package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
 * ([prefill]): «Escribe el código» and the field, which uppercases, accepts a
 * paste (a code, with or without its separator, or the invitation's link)
 * and checks the code by itself once it has 8 characters. Each lookup's
 * outcome shows under the field; a valid one goes on to P4 ([onValid]).
 * The caller keys it by [prefill], so a newer link's code starts afresh.
 */
@Composable
internal fun CodePage(user: FirebaseUser, prefill: String?, onValid: (StoredInvite) -> Unit) {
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

    Title(TYPE_THE_CODE)
    OutlinedTextField(
        state = field,
        // While it checks, the code stays as typed.
        readOnly = state is CodeEntryState.Checking,
        lineLimits = TextFieldLineLimits.SingleLine,
        label = { Text(TYPE_THE_CODE) },
        textStyle = MaterialTheme.typography.headlineSmall,
        inputTransformation = CodeInput,
        outputTransformation = CodeOutput,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
    )
    codeEntryLine(state)?.let { line ->
        OutcomeLine(
            text = line,
            retries = codeEntryRetries(state),
            onRetry = { attempts++ },
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
