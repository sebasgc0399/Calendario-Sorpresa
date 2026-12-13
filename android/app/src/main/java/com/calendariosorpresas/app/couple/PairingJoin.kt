package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.almanac.AccelerateEasing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.MonthDay

private const val TAG = "PairingJoin"

/**
 * P4, joining (U3.4; selector-cumple SPEC A16): «{Nombre} te invitó a armar
 * calendarios juntos.» with the invite's inviterName, the joiner's birthday
 * through the picker under «¿Cuál es tu cumpleaños?», and «Unirme» pinned at
 * the bottom (S9), which waits for the birthday and enables as a cut. It
 * runs [joinCouple] once, saying «Uniéndome…» meanwhile (text 93); after a
 * failure the same Primary says «Reintentar» ([joinButton]), with the
 * outcome directly above it. [onJoining] says when the join's writes start
 * and when they settle without joining, so nothing leaves P4 meanwhile. Once
 * joined, P4 fades out (the fade-through's first half, P5-A3) as the couple
 * is read, and [onJoined] gets its two pages for P5.
 */
@Composable
internal fun JoinPage(
    user: FirebaseUser,
    invite: StoredInvite,
    onJoining: (Boolean) -> Unit,
    onJoined: (List<MonthDay?>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = remember { animatorsEnabled() }
    var birthday by rememberSaveable(invite.code) { mutableStateOf<MonthDay?>(null) }
    var state by remember(invite.code) { mutableStateOf<JoinState>(JoinState.Choosing) }
    val shown = remember { Animatable(1f) }
    val latestJoining by rememberUpdatedState(onJoining)
    val latestJoined by rememberUpdatedState(onJoined)

    val join: () -> Unit = {
        val mine = birthday
        if (mine != null && state != JoinState.Joining) {
            state = JoinState.Joining
            latestJoining(true)
            scope.launch {
                state = try {
                    joinStateOf(joinCouple(user, invite, mine))
                } catch (e: FirebaseException) {
                    // Firestore's (the rules refused: used, revoked or expired meanwhile) and any other Firebase
                    // failure on the way, such as the ID token's.
                    Log.w(TAG, "Could not join couple ${invite.coupleId}", e)
                    JoinState.Failed
                }
                if (state != JoinState.Joined) {
                    latestJoining(false)
                    return@launch
                }
                val couple = coroutineScope {
                    // P4's half of the fade-through to P5: out in 90 ms ACC.
                    launch {
                        if (animate) {
                            shown.animateTo(0f, tween(TogetherTiming.OUT_MS, easing = AccelerateEasing))
                        } else {
                            shown.snapTo(0f)
                        }
                    }
                    // The couple as joined, for the inviter's birthday on their sheet.
                    try {
                        loadPairedCouple(user.uid)
                    } catch (e: FirebaseFirestoreException) {
                        Log.w(TAG, "Could not read the couple after joining", e)
                        null
                    }
                }
                latestJoined(joinerPages(couple, mine))
            }
        }
    }

    val button = joinButton(birthday, state)
    PinnedStep(
        modifier = Modifier.graphicsLayer { alpha = shown.value },
        actions = {
            // The outcome directly above the pinned block (F5).
            joinLine(state)?.let { line -> EditorStatus(line, failed = true, placement = StatusPlacement.ABOVE_ACTIONS) }
            PrimaryButton(
                text = button.text,
                onClick = join,
                enabled = button.enabled,
                busy = button.busy,
                busyText = JOINING,
            )
        },
    ) {
        Title(invitationTitle(invite.inviterName))
        QuestionLine(BIRTHDAY_QUESTION)
        BirthdayPicker(birthday = birthday, onChosen = { birthday = it })
    }
}
