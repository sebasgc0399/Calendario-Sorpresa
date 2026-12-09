package com.calendariosorpresas.app.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.launch

/**
 * "Salir" for the signed-in screens. Clearing the credential state takes a
 * few seconds, so the button says "Saliendo…" and stays disabled meanwhile.
 *
 * [signOut] runs in this screen's scope and signs out of Firebase last: that
 * last step removes the screen and cancels the scope, with nothing left to do.
 * For the same reason the busy state is never reset.
 */
@Composable
fun SignOutButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var signingOut by remember { mutableStateOf(false) }

    TextButton(
        enabled = !signingOut,
        onClick = {
            // The flag is checked here too: a second tap can arrive before the
            // disabled button is drawn.
            if (!signingOut) {
                signingOut = true
                scope.launch { signOut(context) }
            }
        },
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(if (signingOut) "Saliendo…" else "Salir")
    }
}
