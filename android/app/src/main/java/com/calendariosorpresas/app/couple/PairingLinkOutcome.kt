package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.calendariosorpresas.app.account.PaperDialog
import com.calendariosorpresas.app.ui.PrimaryButton
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException

private const val TAG = "PairingLinkOutcome"

/**
 * A link opened by a user who is already in a couple of two: its code is
 * taken and the already-paired outcome shows, over whatever screen is up
 * (U3.5). An unpaired user's code is left for the pairing screens
 * ([CoupleSetup]), which open P3 with it.
 */
@Composable
fun PairedInviteLink(user: FirebaseUser) {
    val inbox = LocalInviteLinkInbox.current ?: return
    val code = inbox.code
    var shown by rememberSaveable(user.uid) { mutableStateOf(false) }

    LaunchedEffect(user.uid, code) {
        if (code == null) return@LaunchedEffect
        val paired = try {
            loadPairedCouple(user.uid) != null
        } catch (e: FirebaseFirestoreException) {
            // Offline: the code waits; the pairing screens take it if the user turns out unpaired.
            Log.w(TAG, "Could not check the couple for a link", e)
            false
        }
        // Only the code this check was for: the pairing screens may have taken it meanwhile.
        if (paired && inbox.code == code) {
            inbox.take()
            shown = true
        }
    }

    // The app's dialog chrome (F9), titled with text 88, and one Primary «Listo».
    if (shown) {
        PaperDialog(title = ALREADY_PAIRED, text = null, onDismissRequest = { shown = false }) {
            PrimaryButton(text = DONE, onClick = { shown = false })
        }
    }
}
