package com.calendariosorpresas.app.couple

import android.util.Log
import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TAG = "CoupleSetup"

private val birthdayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

private sealed interface SetupState {
    data object Loading : SetupState
    data object Error : SetupState
    data class Ready(val status: CoupleStatus) : SetupState
}

/**
 * Pairing, shown while the user has no calendar: invite the partner by their
 * Google email, wait for them, or accept their invitation. [birthdays] are the
 * two birthdays the inviter picks theirs from. [onPaired] runs once the couple
 * is complete, so the caller can load (and create) the calendars.
 */
@Composable
fun CoupleSetup(
    user: FirebaseUser,
    birthdays: List<MonthDay>,
    onPaired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var state by remember(user.uid) { mutableStateOf<SetupState>(SetupState.Loading) }
    var reloads by remember { mutableIntStateOf(0) }
    // The partner's join can arrive more than once; report it once.
    var paired by remember { mutableStateOf(false) }
    val reportPaired = {
        if (!paired) {
            paired = true
            onPaired()
        }
    }

    LaunchedEffect(user.uid, reloads) {
        state = try {
            SetupState.Ready(loadCoupleStatus(user))
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not load the couple", e)
            SetupState.Error
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (val current = state) {
            SetupState.Loading -> Unit
            SetupState.Error -> {
                Message("No se pudo comprobar si ya tienes pareja.")
                TextButton(onClick = { reloads++ }) { Text("Reintentar") }
            }
            is SetupState.Ready -> when (val status = current.status) {
                CoupleStatus.Single -> InviteForm(user, birthdays, onInvited = { reloads++ })
                is CoupleStatus.Waiting -> WaitingForPartner(
                    couple = status.couple,
                    onJoined = reportPaired,
                    onCancelled = { reloads++ },
                )
                is CoupleStatus.Invited -> Invitations(user, status.invites, onJoined = reportPaired)
                // Paired, yet no calendar showed: creating them failed earlier.
                is CoupleStatus.Paired -> {
                    Message("Ya están unidos, pero no se pudieron crear los calendarios.")
                    Button(onClick = onPaired) { Text("Reintentar") }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text = text, textAlign = TextAlign.Center)
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun InviteForm(user: FirebaseUser, birthdays: List<MonthDay>, onInvited: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var birthday by rememberSaveable { mutableStateOf<MonthDay?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val partnerEmail = email.trim()
    val validEmail = Patterns.EMAIL_ADDRESS.matcher(partnerEmail).matches()

    Message("Para empezar, invita a tu pareja con el correo de su cuenta de Google.")
    OutlinedTextField(
        value = email,
        onValueChange = {
            email = it
            error = null
        },
        label = { Text("Correo de tu pareja") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    Text(text = "¿Cuál es tu cumpleaños?", style = MaterialTheme.typography.labelLarge)
    SingleChoiceSegmentedButtonRow {
        birthdays.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == birthday,
                onClick = { birthday = option },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = birthdays.size),
            ) {
                Text(birthdayFormat.format(option))
            }
        }
    }
    error?.let { ErrorText(it) }
    Button(
        enabled = !busy && validEmail && birthday != null,
        onClick = {
            val myBirthday = birthday ?: return@Button
            if (partnerEmail.equals(user.email, ignoreCase = true)) {
                error = "Ese es tu propio correo."
                return@Button
            }
            scope.launch {
                busy = true
                error = null
                try {
                    invitePartner(user, partnerEmail, myBirthday)
                    onInvited()
                } catch (e: FirebaseFirestoreException) {
                    Log.w(TAG, "Could not invite", e)
                    error = "No se pudo enviar la invitación. Inténtalo de nuevo."
                } finally {
                    busy = false
                }
            }
        },
    ) {
        Text(if (busy) "Invitando…" else "Invitar")
    }
}

@Composable
private fun WaitingForPartner(couple: Couple, onJoined: () -> Unit, onCancelled: () -> Unit) {
    val scope = rememberCoroutineScope()
    val latestOnJoined by rememberUpdatedState(onJoined)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(couple.id) {
        val registration = listenForPartner(couple.id) { latestOnJoined() }
        onDispose { registration.remove() }
    }

    Message(
        "Invitaste a ${couple.invitedEmail}. Cuando entre en la app con esa cuenta " +
            "de Google y acepte, se crearán los calendarios de los dos.",
    )
    error?.let { ErrorText(it) }
    TextButton(
        enabled = !busy,
        onClick = {
            scope.launch {
                busy = true
                error = null
                try {
                    cancelInvite(couple)
                    onCancelled()
                } catch (e: FirebaseFirestoreException) {
                    Log.w(TAG, "Could not cancel the invitation", e)
                    error = "No se pudo cancelar la invitación. Inténtalo de nuevo."
                } finally {
                    busy = false
                }
            }
        },
    ) {
        Text("Cambiar el correo")
    }
}

@Composable
private fun Invitations(user: FirebaseUser, invites: List<Couple>, onJoined: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    invites.forEach { invite ->
        Message("${invite.inviterEmail} te invitó a armar calendarios juntos.")
        Button(
            enabled = !busy,
            onClick = {
                scope.launch {
                    busy = true
                    error = null
                    try {
                        joinCouple(user, invite)
                        onJoined()
                    } catch (e: FirebaseFirestoreException) {
                        Log.w(TAG, "Could not join couple ${invite.id}", e)
                        error = "No se pudo aceptar la invitación. Inténtalo de nuevo."
                    } finally {
                        busy = false
                    }
                }
            },
        ) {
            Text("Unirme")
        }
    }
    error?.let { ErrorText(it) }
}
