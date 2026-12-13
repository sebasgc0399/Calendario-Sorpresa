package com.calendariosorpresas.app.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.auth.rememberSignOut
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.ui.rememberMidnightSound
import com.calendariosorpresas.app.ui.PaletteChoice
import com.calendariosorpresas.app.ui.theme.paletteById
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.Source
import kotlinx.coroutines.launch
import java.time.YearMonth

/**
 * The calendar the person builds, for its colors (board Cuenta-Colores): its
 * [id], its [title], and the palette shown for it now ([paletteId], the
 * builder's last choice included).
 */
data class BuiltCalendar(val id: String, val title: String, val paletteId: String?)

/** The sheet's own pages; the colors and the sign-out question open over it. */
private enum class AccountPage { HOME, NOTICES }

/**
 * The header's round account button and the sheet it opens (board Cuenta-Hoja),
 * the single entry that replaces the header's «Álbum», «Avisos» and «Salir»
 * (L10). Put it where the header's buttons were; it shows in both roles and
 * before pairing, so signing out is always at hand.
 *
 * The sheet shows who is signed in ([user]) and, once paired, the partner's
 * email, read from the couple of [ledger]; then this phone's notices (board
 * Cuenta-Avisos, on the sheet); the colors of the calendar the person builds,
 * [built], when there is one (board Cuenta-Colores, a page over the sheet),
 * chosen through [colorChoice], shown at once and saved as `PaletteAction` did;
 * the album, which [onAlbum] opens once a month is kept (null until then, when
 * the entry only says that [albumMonth] goes there); and signing out, asked
 * first (board Cuenta-Salir).
 *
 * Once paired, «Cuenta y monto» (board Cuenta-Hoja) counts both X from
 * [ledger] and opens its page over the sheet (board Cuenta-Monto): the X
 * boxes, the amount and where [user] gets paid. It is the only way to those
 * settings: the calendar page no longer has its own button.
 *
 * Its state lives here, as long as the header: a sign-out finishes even if
 * the sheet closes. The colors' choice is the caller's ([colorChoice], from
 * `rememberPaletteChoice` for [built]): remember it where it outlives the
 * header too, so a save's answer, and a failure's message, still arrive when
 * something removes the page (on the calendar, an open day or the album).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAction(
    user: FirebaseUser,
    ledger: Ledger?,
    built: BuiltCalendar?,
    colorChoice: PaletteChoice?,
    albumMonth: YearMonth?,
    onAlbum: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(AccountPage.HOME) }
    var colorsOpen by rememberSaveable { mutableStateOf(false) }
    var ledgerOpen by rememberSaveable { mutableStateOf(false) }
    var askingSignOut by rememberSaveable { mutableStateOf(false) }
    val sound = rememberMidnightSound()
    val signOut = rememberSignOut()
    // The couple's document is on the phone already, through the ledger's listener, so its email
    // is read from there at once and the line is in place when the sheet opens; the server's
    // word comes when it opens. The last email known stays if a read fails.
    val coupleId = ledger?.coupleId
    var partnerEmail by remember(coupleId) { mutableStateOf<String?>(null) }
    LaunchedEffect(coupleId) {
        if (coupleId != null) loadPartnerEmail(coupleId, user.email, Source.CACHE)?.let { partnerEmail = it }
    }
    LaunchedEffect(coupleId, open) {
        if (coupleId != null && open) loadPartnerEmail(coupleId, user.email)?.let { partnerEmail = it }
    }
    val ledgerLine = ledgerSummary(ledger, user.uid)

    AccountButton(
        onClick = {
            sound.reload()
            page = AccountPage.HOME
            open = true
        },
        modifier = modifier,
    )

    if (open) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        // Slides the sheet away, then closes it and runs [then].
        val close: (then: () -> Unit) -> Unit = { then ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                open = false
                then()
            }
        }
        val colors = MaterialTheme.colorScheme
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            containerColor = colors.background,
            contentColor = colors.onBackground,
            tonalElevation = 0.dp,
            scrimColor = accountScrim(),
            dragHandle = null,
        ) {
            // On a page, back returns to the list; on the list, the sheet closes.
            BackHandler(enabled = page != AccountPage.HOME) { page = AccountPage.HOME }
            PaperTop(height = 14, handle = true)
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                when (page) {
                    AccountPage.HOME -> AccountHome(
                        email = user.email,
                        partnerEmail = partnerEmail,
                        entries = accountEntries(
                            builds = built != null,
                            paired = ledgerLine != null,
                            albumMonth = albumMonth,
                            albumOpens = onAlbum != null,
                        ),
                        soundOn = sound.on,
                        colors = built?.let { paletteById(it.paletteId) },
                        // Said on the colors page while it is open, here once it has closed.
                        colorsProblem = colorChoice?.message?.takeIf { !colorsOpen },
                        ledger = ledgerLine,
                        albumMonth = albumMonth,
                        onClose = { close {} },
                        onNotices = { page = AccountPage.NOTICES },
                        onColors = { colorsOpen = true },
                        onLedger = { ledgerOpen = true },
                        onAlbum = onAlbum?.let { openAlbum -> { close(openAlbum) } },
                        onSignOut = { askingSignOut = true },
                    )
                    AccountPage.NOTICES -> NoticesPage(sound = sound, onBack = { page = AccountPage.HOME })
                }
            }
        }
    }

    if (colorsOpen && built != null && colorChoice != null) {
        ColorsPage(
            calendarTitle = built.title,
            paletteId = built.paletteId,
            choice = colorChoice,
            onBack = { colorsOpen = false },
        )
    }
    if (ledgerOpen && ledgerLine != null && ledger != null) {
        LedgerPage(uid = user.uid, ledger = ledger, onBack = { ledgerOpen = false })
    }
    if (askingSignOut) {
        SignOutDialog(signOut = signOut, onCancel = { askingSignOut = false })
    }
}

/** The header's button (board Cuenta-Hoja): a person in an inked circle, 48 dp to touch. */
@Composable
private fun AccountButton(onClick: () -> Unit, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .border(1.5.dp, ink, CircleShape),
        ) {
            Icon(
                painter = painterResource(R.drawable.account_person),
                contentDescription = ACCOUNT_TITLE,
                tint = ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
