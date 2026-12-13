package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.MonthDay

private const val TAG = "PairingJoin"

/**
 * P4, joining (U3.4; selector-cumple SPEC A16): «{Nombre} te invitó a armar
 * calendarios juntos.» with the invite's inviterName, the joiner's birthday
 * through the picker under «¿Cuál es tu cumpleaños?», and «Unirme», which
 * waits for the birthday and enables as a cut. It runs [joinCouple] once; a
 * failure offers «Reintentar». Once joined, [onJoined] gets the couple's two
 * pages for P5.
 */
@Composable
internal fun JoinPage(user: FirebaseUser, invite: StoredInvite, onJoined: (List<MonthDay?>) -> Unit) {
    val scope = rememberCoroutineScope()
    var birthday by rememberSaveable(invite.code) { mutableStateOf<MonthDay?>(null) }
    var state by remember(invite.code) { mutableStateOf<JoinState>(JoinState.Choosing) }
    val latestJoined by rememberUpdatedState(onJoined)

    val join: () -> Unit = {
        val mine = birthday
        if (mine != null && state != JoinState.Joining) {
            state = JoinState.Joining
            scope.launch {
                state = try {
                    joinStateOf(joinCouple(user, invite, mine))
                } catch (e: FirebaseException) {
                    // Firestore's (the rules refused: used, revoked or expired meanwhile) and any other Firebase
                    // failure on the way, such as the ID token's.
                    Log.w(TAG, "Could not join couple ${invite.coupleId}", e)
                    JoinState.Failed
                }
                if (state == JoinState.Joined) {
                    // The couple as joined, for the inviter's birthday on their sheet.
                    val couple = try {
                        loadPairedCouple(user.uid)
                    } catch (e: FirebaseFirestoreException) {
                        Log.w(TAG, "Could not read the couple after joining", e)
                        null
                    }
                    latestJoined(joinerPages(couple, mine))
                }
            }
        }
    }

    Title(invitationTitle(invite.inviterName))
    QuestionLine(BIRTHDAY_QUESTION)
    BirthdayPicker(birthday = birthday, onChosen = { birthday = it })
    MainAction(
        text = JOIN,
        enabled = joinEnabled(birthday, state),
        onClick = join,
        modifier = Modifier.padding(top = 26.dp),
    )
    joinLine(state)?.let { line ->
        OutcomeLine(
            text = line,
            retries = joinRetries(state),
            onRetry = join,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
