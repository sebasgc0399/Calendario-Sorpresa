package com.calendariosorpresas.app.account

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.auth.rememberSignOut
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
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

/** «Quitar»'s close (A17): the anniversary page leaves in 90 ms (abrir-dia's A2)… */
private const val QUITAR_OUT_MS = 90

/** …then «Tu cuenta» returns over 210 ms (abrir-dia's A4), a fade-through with no shared element. */
private const val QUITAR_IN_MS = 210

/** What leaves: `CubicBezierEasing(0.3f, 0f, 1f, 1f)` (ACC). */
private val Leave = CubicBezierEasing(0.3f, 0f, 1f, 1f)

/** What returns: `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)` (DEC). */
private val Return = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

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
 * the entry only says that [albumMonth] goes there); and signing out, at once
 * (UX window 2, item 3: leaving is reversible, so nothing asks first).
 *
 * Once paired, «Cuenta y monto» (board Cuenta-Hoja) counts both X from
 * [ledger] and opens its page over the sheet (board Cuenta-Monto): the X
 * boxes, the amount and where [user] gets paid. It is the only way to those
 * settings: the calendar page no longer has its own button.
 *
 * Once paired, the list opens with the dates (U2.5, U2.6, A19): «Tu
 * cumpleaños», «Días que celebras» (answer 110), each of the couple's dates by
 * its name and «Agregar fecha especial», read from the couple that [ledger]'s
 * listener already holds. Each opens its page in place, the dates' with the
 * month-day picker; a choice saves at once, and «Quitar» deletes the date and
 * fades back to the list (A17). «Días que celebras» has its switches instead,
 * each saved at once.
 * «Agregar fecha especial» asks the date's name first, on its own page over
 * the sheet (answer 104), and the day after it: the date and its name are
 * written together once the day is chosen.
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
    var pageSaved by rememberSaveable { mutableStateOf(pageKey(AccountPage.Home)) }
    // A date page needs the couple of two the ledger is for; without it, the list.
    val page = shownPage(pageFromKey(pageSaved), paired = ledger != null)
    val go: (AccountPage) -> Unit = { pageSaved = pageKey(it) }
    var colorsOpen by rememberSaveable { mutableStateOf(false) }
    var ledgerOpen by rememberSaveable { mutableStateOf(false) }
    val sound = rememberMidnightSound()
    val signOut = rememberSignOut()
    // The couple's document is on the phone already, through the ledger's listener, so its email
    // is read from there at once and the line is in place when the sheet opens; the server's
    // word comes when it opens. The last email known stays if a read fails.
    val coupleId = ledger?.coupleId
    var partnerEmail by remember(coupleId) { mutableStateOf<String?>(null) }
    LaunchedEffect(coupleId) {
        if (coupleId != null) loadPartnerEmail(coupleId, user.uid, Source.CACHE)?.let { partnerEmail = it }
    }
    LaunchedEffect(coupleId, open) {
        if (coupleId != null && open) loadPartnerEmail(coupleId, user.uid)?.let { partnerEmail = it }
    }
    val ledgerLine = ledgerSummary(ledger, user.uid)
    // The dates' saves and «Quitar»'s close live as long as the header, as a sign-out does.
    val actions = rememberCoroutineScope()
    val dateSaves = remember(user.uid) { DateSaves(actions, user.uid) }
    val pageAlpha = remember { Animatable(1f) }
    var closing by remember { mutableStateOf(false) }
    // «Quitar» (A17, Q2-Q4): the page fades out, then the list fades in with the anniversary gone;
    // nothing takes touches until it rests. A cut with «Quitar animaciones».
    val closeToList: () -> Unit = {
        closing = true
        actions.launch {
            try {
                val animate = animatorsEnabled()
                if (animate) pageAlpha.animateTo(0f, tween(QUITAR_OUT_MS, easing = Leave))
                go(AccountPage.Home)
                if (animate) pageAlpha.animateTo(1f, tween(QUITAR_IN_MS, easing = Return))
            } finally {
                closing = false
            }
        }
    }
    // The name page (answer 104), over the sheet as the ledger's is, and the name typed while adding a
    // date: it outlives the page, so a back from the picker finds it again.
    var namingSaved by rememberSaveable { mutableStateOf<String?>(null) }
    var addName by rememberSaveable { mutableStateOf("") }
    val openNaming: (DateNaming?) -> Unit = { namingSaved = it?.let(::namingKey) }
    val openDate: (DateRow) -> Unit = { row ->
        dateSaves.clear()
        if (row == DateRow.AddAnniversary) {
            // «Agregar fecha especial» asks the name first, then the day (answer 104).
            addName = ""
            openNaming(DateNaming.Add)
        } else {
            pageOf(row)?.let(go)
        }
    }

    AccountButton(
        onClick = {
            sound.reload()
            go(AccountPage.Home)
            openNaming(null)
            actions.launch { pageAlpha.snapTo(1f) }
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
            BackHandler(enabled = page != AccountPage.Home) { go(AccountPage.Home) }
            PaperTop(height = 14, handle = true)
            // Every page, the list included, fills the sheet, so it opens at one height, expanded,
            // whatever its content (UX window 2, item 4); a taller page scrolls inside it. A date
            // page scrolls itself under its title, so its action block can end the sheet (item a).
            val pageScroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(if (fillsSheet(page)) Modifier else Modifier.verticalScroll(pageScroll))
                    .graphicsLayer { alpha = pageAlpha.value }
                    .then(if (closing) Modifier.pointerInput(Unit) { swallowTouches() } else Modifier),
            ) {
                when (page) {
                    AccountPage.Home -> AccountHome(
                        email = user.email,
                        partnerEmail = partnerEmail,
                        dates = dateRows(ledger, user.uid),
                        datesProblem = dateSaves.problem,
                        onDate = openDate,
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
                        onNotices = { go(AccountPage.Notices) },
                        onColors = { colorsOpen = true },
                        onLedger = { ledgerOpen = true },
                        onAlbum = onAlbum?.let { openAlbum -> { close(openAlbum) } },
                        signingOut = signOut.signingOut,
                        onSignOut = signOut::start,
                    )
                    AccountPage.Notices -> NoticesPage(sound = sound, onBack = { go(AccountPage.Home) })
                    // shownPage keeps the date pages for a couple of two, so the ledger is there.
                    AccountPage.Birthday -> ledger?.let {
                        BirthdayPage(uid = user.uid, ledger = it, saves = dateSaves, onBack = { go(AccountPage.Home) })
                    }
                    AccountPage.CelebratedDays -> ledger?.let {
                        CelebratedDaysPage(uid = user.uid, ledger = it, saves = dateSaves, onBack = { go(AccountPage.Home) })
                    }
                    is AccountPage.Anniversary -> ledger?.let {
                        // Its own state per anniversary: the picker reads its date once, as it first shows.
                        key(pageSaved) {
                            AnniversaryPage(
                                opened = page.opened,
                                ledger = it,
                                saves = dateSaves,
                                onRemoved = closeToList,
                                onBack = { go(AccountPage.Home) },
                                newName = addName,
                                // Back from the picker, before a day is chosen: the name page, its name kept.
                                onBackToName = {
                                    go(AccountPage.Home)
                                    openNaming(DateNaming.Add)
                                },
                                // «Cambiar nombre»: the name page over the date's page, which a save returns to.
                                onRename = { date -> openNaming(DateNaming.Rename(date)) },
                            )
                        }
                    }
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
    val naming = namingFromKey(namingSaved)
    if (open && naming != null && ledger != null) {
        key(namingSaved) {
            DateNamePage(
                naming = naming,
                initial = when (naming) {
                    DateNaming.Add -> addName
                    is DateNaming.Rename -> renameInitial(ledger.dates, naming.date)
                },
                ledger = ledger,
                saves = dateSaves,
                // The day next, on the picker's month grid; nothing is written until it is chosen.
                onChooseDay = { typed ->
                    addName = typed
                    openNaming(null)
                    go(AccountPage.Anniversary(null))
                },
                onBack = {
                    // Backing out of the add writes nothing and forgets the name.
                    if (naming == DateNaming.Add) addName = ""
                    openNaming(null)
                },
            )
        }
    }
}

/** Takes every touch and lets none through: the sheet while «Quitar»'s close runs. */
private suspend fun PointerInputScope.swallowTouches() {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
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
