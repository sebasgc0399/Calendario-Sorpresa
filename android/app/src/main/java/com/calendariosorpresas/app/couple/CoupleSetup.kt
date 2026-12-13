package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.MonthDay

private const val TAG = "CoupleSetup"

/** The filled buttons' shape on the boards Entrar-*. */
private val ActionShape = RoundedCornerShape(6.dp)

private sealed interface SetupState {
    data object Loading : SetupState
    data object Error : SetupState

    /** Loaded: the home ([HomePage]) follows the user's couple and its pending invite. */
    data object Ready : SetupState
}

/** P3 and P4 through a rotation, with a link's code and the invite ([savedEntry]). */
private val EntrySaver = Saver<EntryPage?, ArrayList<String?>>(
    save = { savedEntry(it) },
    restore = { restoredEntry(it) },
)

/**
 * Pairing (U3.4), shown while the user has no calendar: P1 «Para empezar» or
 * P2 «Tu invitación» as the unpaired home, P3 (the code) and P4 (joining)
 * over it, from «Tengo una invitación» or from a link's code
 * ([LocalInviteLinkInbox]), and P5 on both phones once the couple is
 * complete, once per couple ([PairedMoments]). [onPaired] runs once P5 has
 * shown, so the caller can load (and create) the calendars. [onMoment] runs
 * at P5's t0, so the caller keeps this screen up until [onPaired]
 * ([holdsPairingScreen]); [onUnavailable], when given, runs if the couple
 * can't be loaded, so a caller holding this screen can let it go.
 */
@Composable
fun CoupleSetup(
    user: FirebaseUser,
    onPaired: () -> Unit,
    modifier: Modifier = Modifier,
    onMoment: () -> Unit = {},
    onUnavailable: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val moments = remember { PairedMoments.of(context) }
    val latestMoment by rememberUpdatedState(onMoment)
    val latestUnavailable by rememberUpdatedState(onUnavailable)
    var state by remember(user.uid) { mutableStateOf<SetupState>(SetupState.Loading) }
    var reloads by remember { mutableIntStateOf(0) }
    var home by remember(user.uid) { mutableStateOf<HomePage?>(null) }
    var entry by rememberSaveable(user.uid, stateSaver = EntrySaver) { mutableStateOf<EntryPage?>(null) }
    // «Unirme» is running: back and a new link wait until it settles.
    var joining by remember(user.uid) { mutableStateOf(false) }
    // P1's choice, kept while P2's first write runs, or after it fails and the user goes back.
    var birthday by rememberSaveable(user.uid) { mutableStateOf<MonthDay?>(null) }
    val scope = rememberCoroutineScope()
    val inbox = LocalInviteLinkInbox.current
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
            val status = loadCoupleStatus(user)
            val invite = (status as? CoupleStatus.Waiting)?.couple?.inviteCode?.let { code ->
                pendingInviteFor(code, fromServer = ::readInvite, fromCache = ::readCachedInvite)
            }
            home = homeOf(status, invite, Instant.now())
            // P5-A2: the partner joined while this phone was away from P2.
            val couple = (status as? CoupleStatus.Paired)?.couple
            if (couple != null && moments.playsOnStart(couple.id)) {
                entry = EntryPage.Together(pairingPages(couple), TogetherArrival.INVITER, couple.id)
            }
            SetupState.Ready
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not load the couple", e)
            latestUnavailable?.invoke()
            SetupState.Error
        }
    }

    // A link's code opens P3 filled in, over P1 or P2, unless the couple is complete
    // (a paired user's link is answered by PairedInviteLink) or «Unirme» is running.
    val linkCode = inbox?.code
    LaunchedEffect(home, linkCode, joining) {
        if (linkCode != null && linkOpensCode(home, together = entry is EntryPage.Together, joining = joining)) {
            inbox.take()
            entry = EntryPage.Code(linkCode)
        }
    }

    // P2 → P5 on this phone: the snapshot listener on the user's own couple (call sequence 5).
    // What P2 showed until then, for its copy to leave at J1.
    var waitingShown by remember { mutableStateOf<InvitationState?>(null) }
    val partnerJoined: () -> Unit = {
        val waiting = home as? HomePage.Invitation
        if (waiting != null && waiting.state != InvitationState.Joined) {
            waitingShown = waiting.state
            home = waiting.copy(state = InvitationState.Joined)
            scope.launch {
                // The couple as joined, for the partner's birthday on their sheet.
                val couple = try {
                    loadPairedCouple(user.uid)
                } catch (e: FirebaseFirestoreException) {
                    Log.w(TAG, "Could not read the couple after the partner joined", e)
                    null
                }
                // The listener only runs on a written couple, so the one P2 showed is there to fall back on.
                val known = couple ?: waiting.couple
                if (known != null && moments.plays(known.id)) {
                    entry = EntryPage.Together(pairingPages(known), TogetherArrival.INVITER, known.id, waiting.state)
                } else {
                    reportPaired()
                }
            }
        }
    }
    val latestJoined by rememberUpdatedState(partnerJoined)
    val listened = listenedCouple(home)
    DisposableEffect(listened) {
        // This phone waits on that couple: a start after the partner joins plays P5 (P5-A2).
        listened?.let(moments::markAwaited)
        val registration = listened?.let { id -> listenForPartner(id) { latestJoined() } }
        onDispose { registration?.remove() }
    }

    // A ready code expires while P2 shows it, as the rules start refusing its join.
    val ready = (home as? HomePage.Invitation)?.state as? InvitationState.Ready
    LaunchedEffect(ready) {
        if (ready == null) return@LaunchedEffect
        delay(Duration.between(Instant.now(), ready.expiresAt).toMillis().coerceAtLeast(0))
        (home as? HomePage.Invitation)?.let { home = it.copy(state = invitationAt(it.state, Instant.now())) }
    }

    // P2's writes: the first invitation, or a new code that cancels the old one.
    val write: (InvitationRequest) -> Unit = { request ->
        val couple = (home as? HomePage.Invitation)?.couple
        home = HomePage.Invitation(couple, InvitationState.Creating)
        scope.launch {
            val written = try {
                when (request) {
                    InvitationRequest.CREATE -> {
                        val made = createCoupleWithInvite(user, checkNotNull(birthday) { "«Invitar» waits for a birthday" })
                        HomePage.Invitation(made, invitationWritten(checkNotNull(made.inviteCode), Instant.now()))
                    }
                    InvitationRequest.RENEW -> {
                        val current = checkNotNull(couple) { "A new code needs the couple" }
                        val code = newInvitation(user, current.id)
                        HomePage.Invitation(current.copy(inviteCode = code), invitationWritten(code, Instant.now()))
                    }
                }
            } catch (e: FirebaseException) {
                // Firestore's, and the ID token's refresh (offline with an expired token).
                Log.w(TAG, "Could not write the invitation", e)
                HomePage.Invitation(couple, InvitationState.Failed(request))
            }
            // A partner who joined meanwhile wins: P5 is already on its way.
            if ((home as? HomePage.Invitation)?.state != InvitationState.Joined) home = written
        }
    }

    // Back from P3 or P4 returns home, once «Unirme» settles; back from a first invitation that failed returns to P1.
    BackHandler(enabled = entry is EntryPage.Code || entry is EntryPage.Join) {
        if (backLeavesEntry(joining)) entry = null
    }
    val firstWriteFailed = (home as? HomePage.Invitation)?.let { it.couple == null && it.state is InvitationState.Failed } == true
    BackHandler(enabled = entry == null && firstWriteFailed) { home = HomePage.Start }

    // The boards' 20 from the edge, with the 16 the calendar screen already leaves.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 24.dp),
    ) {
        when (state) {
            SetupState.Loading -> Unit
            SetupState.Error -> RetryLine(STATUS_FAILED, onRetry = { reloads++ })
            SetupState.Ready -> when (val page = entry) {
                is EntryPage.Together -> TogetherPage(
                    pages = page.pages,
                    arrival = page.arrival,
                    onStart = {
                        moments.markSeen(page.coupleId)
                        latestMoment()
                    },
                    onDone = reportPaired,
                    waitingCopy = page.waiting?.let { waiting ->
                        { InvitationPage(state = waiting, onRenew = {}, onRetry = {}, onHaveInvitation = {}) }
                    },
                )
                // A newer link's code starts the field afresh.
                is EntryPage.Code -> key(page.prefill) {
                    CodePage(user = user, prefill = page.prefill, onValid = { entry = EntryPage.Join(it) })
                }
                is EntryPage.Join -> JoinPage(
                    user = user,
                    invite = page.invite,
                    onJoining = { joining = it },
                    onJoined = { pages ->
                        joining = false
                        val coupleId = page.invite.coupleId
                        if (moments.plays(coupleId)) {
                            entry = EntryPage.Together(pages, TogetherArrival.JOINER, coupleId)
                        } else {
                            reportPaired()
                        }
                    },
                )
                null -> when (val shown = home) {
                    // Paired, yet no calendar showed: creating them failed earlier.
                    null -> RetryLine(CALENDARS_FAILED, onRetry = onPaired)
                    HomePage.Start -> StartPage(
                        birthday = birthday,
                        onBirthday = { birthday = it },
                        onInvite = { write(InvitationRequest.CREATE) },
                        onHaveInvitation = { entry = EntryPage.Code(null) },
                    )
                    is HomePage.Invitation -> InvitationPage(
                        // While the joined couple is read, P2 keeps what it showed.
                        state = shown.state.takeUnless { it == InvitationState.Joined } ?: waitingShown ?: shown.state,
                        onRenew = { write(InvitationRequest.RENEW) },
                        onRetry = { (shown.state as? InvitationState.Failed)?.let { write(it.request) } },
                        onHaveInvitation = { entry = EntryPage.Code(null) },
                    )
                }
            }
        }
    }
}

/**
 * P1 «Para empezar» (board Entrar-Invitar after 75 A and 7817; selector-cumple
 * SPEC's P1 layout): the picker under «¿Cuál es tu cumpleaños?», and
 * «Invitar» 26 dp under the picker's region, riding its height; disabled
 * until a birthday is chosen, it enables as a cut. «Tengo una invitación»
 * opens P3.
 */
@Composable
private fun StartPage(
    birthday: MonthDay?,
    onBirthday: (MonthDay) -> Unit,
    onInvite: () -> Unit,
    onHaveInvitation: () -> Unit,
) {
    Title(START_TITLE, style = MaterialTheme.typography.headlineMedium)
    QuestionLine(BIRTHDAY_QUESTION)
    BirthdayPicker(birthday = birthday, onChosen = onBirthday)
    MainAction(
        text = INVITE,
        enabled = inviteEnabled(birthday),
        onClick = onInvite,
        modifier = Modifier.padding(top = 26.dp),
    )
    SecondaryLink(HAVE_INVITATION, onClick = onHaveInvitation, modifier = Modifier.padding(top = 12.dp))
}

/**
 * A screen's title in Alfa Slab One, a heading for the screen reader: 24 on
 * the boards for most titles, 26 for «Para empezar».
 */
@Composable
internal fun Title(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.headlineSmall) {
    Text(text = text, style = style, modifier = modifier.semantics { heading() })
}

/** The question line over the picker, 26 dp under the title (selector-cumple SPEC, P1's layout). */
@Composable
internal fun QuestionLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 26.dp),
    )
}

/** Something that could not be done, with «Reintentar» beside it (board Entrar-Invitacion). */
@Composable
internal fun RetryLine(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(onClick = onRetry) { Text(RETRY) }
    }
}

/** A failure, after the circled mark, read out when it shows. */
@Composable
internal fun ErrorText(text: String, modifier: Modifier = Modifier) {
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

/** A line under a screen's action: [retries] adds «Reintentar», otherwise it reads as a failure. */
@Composable
internal fun OutcomeLine(text: String, retries: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (retries) RetryLine(text, onRetry, modifier) else ErrorText(text, modifier)
}

/** The boards' filled button: the whole width, in Alfa Slab One. */
@Composable
internal fun MainAction(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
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

/** The filled button's outlined companion, in the same shape and size. */
@Composable
internal fun SecondaryAction(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        enabled = enabled,
        onClick = onClick,
        shape = ActionShape,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

/** A text button for the way elsewhere («Tengo una invitación», «Crear otra invitación»). */
@Composable
internal fun SecondaryLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(enabled = enabled, onClick = onClick, modifier = modifier) { Text(text) }
}
