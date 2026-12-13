package com.calendariosorpresas.app.couple

import android.util.Log
import android.util.Patterns
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.MonthDay

private const val TAG = "CoupleSetup"

/** The filled buttons' shape on the boards Entrar-*. */
private val ActionShape = RoundedCornerShape(6.dp)

private sealed interface SetupState {
    data object Loading : SetupState
    data object Error : SetupState
    data class Ready(val status: CoupleStatus) : SetupState
}

/**
 * STOPGAP until T6 puts the birthday picker (T4, U2.4) on P1 and P4: the
 * choices the old screen offered. Each member now stores only their own
 * birthday (U2.1), and nothing else reads these dates.
 */
private val STOPGAP_BIRTHDAY_CHOICES = listOf(MonthDay.of(11, 3), MonthDay.of(4, 7))

/**
 * Pairing, shown while the user has no calendar: invite the partner by their
 * Google email, wait for them, or accept their invitation. [onPaired] runs
 * once the couple is complete, so the caller can load (and create) the
 * calendars.
 */
@Composable
fun CoupleSetup(
    user: FirebaseUser,
    onPaired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val birthdays = STOPGAP_BIRTHDAY_CHOICES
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

    // The boards' 20 from the edge, with the 16 the calendar screen already leaves.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 24.dp),
    ) {
        when (val current = state) {
            SetupState.Loading -> Unit
            SetupState.Error -> RetryLine("No se pudo comprobar si ya tienes pareja.", onRetry = { reloads++ })
            is SetupState.Ready -> when (val status = current.status) {
                CoupleStatus.Single -> InviteForm(user, birthdays, onInvited = { reloads++ })
                is CoupleStatus.Waiting -> WaitingForPartner(
                    couple = status.couple,
                    onJoined = reportPaired,
                    onCancelled = { reloads++ },
                )
                is CoupleStatus.Invited -> Invitations(user, status.invites, onJoined = reportPaired)
                // Paired, yet no calendar showed: creating them failed earlier.
                is CoupleStatus.Paired -> RetryLine(
                    "Ya están unidos, pero no se pudieron crear los calendarios.",
                    onRetry = onPaired,
                )
            }
        }
    }
}

/**
 * A screen's title in Alfa Slab One, a heading for the screen reader: 24 on
 * the boards for a title that names an email, 26 for «Para empezar».
 */
@Composable
private fun Title(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.headlineSmall) {
    Text(text = text, style = style, modifier = modifier.semantics { heading() })
}

/** Something that could not be done, with the way to try again beside it (board Entrar-Invitacion). */
@Composable
private fun RetryLine(text: String, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text("Reintentar") }
    }
}

/** A failure, after the circled mark, read out when it shows. */
@Composable
private fun ErrorText(text: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.error
    Row(modifier = modifier.fillMaxWidth()) {
        Icon(
            painter = painterResource(R.drawable.entrar_alert),
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** The boards' filled button: the whole width, in Alfa Slab One. */
@Composable
private fun MainAction(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Button(
        enabled = enabled,
        onClick = onClick,
        shape = ActionShape,
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = colors.surfaceVariant,
            disabledContentColor = colors.onSurfaceVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Board Entrar-Invitar. */
@Composable
private fun InviteForm(user: FirebaseUser, birthdays: List<MonthDay>, onInvited: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var birthday by rememberSaveable { mutableStateOf<MonthDay?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val partnerEmail = email.trim()
    val validEmail = Patterns.EMAIL_ADDRESS.matcher(partnerEmail).matches()
    val field = LocalPalette.current.almanac.notebook

    Title("Para empezar", style = MaterialTheme.typography.headlineMedium)
    Text(
        text = "Invita a tu pareja con el correo de su cuenta de Google.",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 8.dp),
    )
    OutlinedTextField(
        value = email,
        onValueChange = {
            email = it
            error = null
        },
        label = { Text("Correo de tu pareja") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = field,
            unfocusedContainerColor = field,
            errorContainerColor = field,
        ),
        modifier = Modifier
            .padding(top = 22.dp)
            .fillMaxWidth(),
    )
    Text(
        text = "¿Cuál es tu cumpleaños?",
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 26.dp),
    )
    BirthdayChoice(
        birthdays = birthdays,
        selected = birthday,
        onSelect = { birthday = it },
        modifier = Modifier.padding(top = 12.dp),
    )
    MainAction(
        text = if (busy) "Invitando…" else "Invitar",
        enabled = !busy && validEmail && birthday != null,
        onClick = {
            val myBirthday = birthday ?: return@MainAction
            if (partnerEmail.equals(user.email, ignoreCase = true)) {
                error = "Ese es tu propio correo."
                return@MainAction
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
        modifier = Modifier.padding(top = 26.dp),
    )
    error?.let { ErrorText(it, Modifier.padding(top = 16.dp)) }
}

/** Board Entrar-Espera. */
@Composable
private fun WaitingForPartner(
    couple: Couple,
    onJoined: () -> Unit,
    onCancelled: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val latestOnJoined by rememberUpdatedState(onJoined)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(couple.id) {
        val registration = listenForPartner(couple.id) { latestOnJoined() }
        onDispose { registration.remove() }
    }

    PairingPages(
        pages = pairingPages(couple),
        partnerJoined = false,
        modifier = Modifier.padding(top = 16.dp),
    )
    Title(waitingTitle(couple.invitedEmail), Modifier.padding(top = 40.dp))
    Text(
        text = WAITING_NEXT,
        style = MaterialTheme.typography.bodyLarge,
        // The board marks this line role="status": TalkBack reads it when the invitation goes out.
        modifier = Modifier
            .padding(top = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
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
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Text("Cambiar el correo")
    }
    error?.let { ErrorText(it, Modifier.padding(top = 16.dp)) }
}

/** Board Entrar-Invitacion: each invitation with its pages, its title and «Unirme». */
@Composable
private fun Invitations(user: FirebaseUser, invites: List<Couple>, onJoined: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    invites.forEach { invite ->
        PairingPages(
            pages = pairingPages(invite),
            partnerJoined = true,
            modifier = Modifier.padding(top = 16.dp),
        )
        Title(invitationTitle(invite.inviterEmail), Modifier.padding(top = 40.dp))
        MainAction(
            text = "Unirme",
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
            modifier = Modifier.padding(top = 28.dp),
        )
    }
    error?.let { ErrorText(it, Modifier.padding(top = 16.dp)) }
}
