package com.calendariosorpresas.app.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.calendariosorpresas.app.calendar.FillCache
import kotlinx.coroutines.launch

/** The sign-out button's words: "Saliendo…" while it signs out. */
internal fun signOutLabel(signingOut: Boolean): String = if (signingOut) "Saliendo…" else "Salir"

/**
 * Signing out, once. Clearing the credential state takes a few seconds, so
 * [signingOut] lets the button say "Saliendo…" and stay disabled meanwhile;
 * [start] runs the sign-out the first time only, since a second tap can arrive
 * before the disabled button is drawn. The busy state is never reset: the
 * sign-out removes the signed-in screens.
 */
@Stable
class SignOut internal constructor(private val run: () -> Unit) {
    var signingOut by mutableStateOf(false)
        private set

    fun start() {
        if (signingOut) return
        signingOut = true
        run()
    }
}

/**
 * A [SignOut] that runs [signOut] in this composition's scope. It signs out of
 * Firebase last: that last step removes the screen and cancels the scope, with
 * nothing left to do but forget the day fills the calendar page kept for the
 * process ([FillCache.clear]), which runs at once, before the screen goes, and
 * also if the sign-out fails or is cancelled. Remember it where it outlives the
 * button that starts it, so closing a dialog does not cancel a sign-out half
 * done.
 */
@Composable
fun rememberSignOut(): SignOut {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope) {
        SignOut {
            scope.launch {
                try {
                    signOut(context)
                } finally {
                    // Keying the readings by user does not free the old user's (L69, F1).
                    FillCache.process.clear()
                }
            }
        }
    }
}

/** "Salir" for the signed-in screens; the account sheet asks first (board Cuenta-Salir). */
@Composable
fun SignOutButton(modifier: Modifier = Modifier) {
    val signOut = rememberSignOut()
    TextButton(
        enabled = !signOut.signingOut,
        onClick = signOut::start,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(signOutLabel(signOut.signingOut))
    }
}
