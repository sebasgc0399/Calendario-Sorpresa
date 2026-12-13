package com.calendariosorpresas.app.couple

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.StateBlock
import com.calendariosorpresas.app.ui.StateKind
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.MonthDay

private const val TAG = "CoupleSetup"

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

    // The calendar screen already leaves the 20 dp side margin (F7); each step lays out its own height.
    Column(modifier.fillMaxSize()) {
        val block = setupBlock(state, home, entry)
        if (block != null) {
            StateBlock(
                kind = block.kind,
                message = block.message,
                // A failure is read out when it shows, as its line was.
                modifier = Modifier
                    .weight(1f)
                    .then(if (block.kind == StateKind.ERROR) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                onAction = when (state) {
                    SetupState.Error -> ({ reloads += 1 })
                    // Paired, yet no calendar showed: creating them failed earlier.
                    SetupState.Ready -> onPaired
                    SetupState.Loading -> null
                },
            )
        } else {
            when (val page = entry) {
                is EntryPage.Together -> TogetherPage(
                    pages = page.pages,
                    arrival = page.arrival,
                    onStart = {
                        moments.markSeen(page.coupleId)
                        latestMoment()
                    },
                    onDone = reportPaired,
                    waitingCopy = page.waiting?.let { waiting ->
                        { InvitationPage(state = waiting, coupleCode = null, onRenew = {}, onRetry = {}, onHaveInvitation = {}) }
                    },
                )
                // A newer link's code starts the field afresh.
                is EntryPage.Code -> key(page.prefill) {
                    CodePage(
                        user = user,
                        prefill = page.prefill,
                        onValid = { entry = EntryPage.Join(it) },
                        // The header's arrow goes where the system's back goes.
                        onBack = { if (backLeavesEntry(joining)) entry = null },
                        headerModifier = Modifier.bleed(Spacing.Side),
                    )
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
                    // Paired, yet no calendar showed: [setupBlock]'s state block is up instead.
                    null -> Unit
                    HomePage.Start -> StartPage(
                        birthday = birthday,
                        onBirthday = { birthday = it },
                        onInvite = { write(InvitationRequest.CREATE) },
                        onHaveInvitation = { entry = EntryPage.Code(null) },
                    )
                    is HomePage.Invitation -> InvitationPage(
                        // While the joined couple is read, P2 keeps what it showed.
                        state = shown.state.takeUnless { it == InvitationState.Joined } ?: waitingShown ?: shown.state,
                        coupleCode = shown.couple?.inviteCode,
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
 * SPEC's P1 layout): the picker under «¿Cuál es tu cumpleaños?», then the
 * pinned block (S9): «Invitar», disabled until a birthday is chosen, and
 * «Tengo una invitación», which opens P3, under it. «Invitar» stays where it
 * is when the grid collapses (D3).
 */
@Composable
private fun StartPage(
    birthday: MonthDay?,
    onBirthday: (MonthDay) -> Unit,
    onInvite: () -> Unit,
    onHaveInvitation: () -> Unit,
) {
    PinnedStep(
        actions = {
            ButtonStack {
                PrimaryButton(text = INVITE, onClick = onInvite, enabled = inviteEnabled(birthday))
                SecondaryButton(text = HAVE_INVITATION, onClick = onHaveInvitation)
            }
        },
    ) {
        Title(START_TITLE)
        QuestionLine(BIRTHDAY_QUESTION)
        BirthdayPicker(birthday = birthday, onChosen = onBirthday)
    }
}

/**
 * A pairing step whose actions are pinned at the bottom (S9, F8): the
 * [content] top-aligned under the header, scrolling on a short phone, and
 * the [actions] block at the navigation bar + 24 dp. The calendar screen
 * around the steps already leaves the 20 dp sides, so the block adds only
 * its bottom ([com.calendariosorpresas.app.ui.PinnedActions] would add the
 * sides again).
 */
@Composable
internal fun PinnedStep(
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = Spacing.Section),
            content = content,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(bottom = Spacing.ActionBlockBottom),
            content = actions,
        )
    }
}

/**
 * Lets a full-width part (a [com.calendariosorpresas.app.ui.PageHeader])
 * reach [side] past each side of the margin its parent already leaves.
 */
internal fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = (side * 2).roundToPx()
    val wide = constraints.copy(
        minWidth = constraints.minWidth + extra,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
    )
    val placeable = measurable.measure(wide)
    layout(placeable.width - extra, placeable.height) { placeable.place(-side.roundToPx(), 0) }
}

/** A screen's title in Alfa Slab One at 24 (the title role, F6), a heading for the screen reader. */
@Composable
internal fun Title(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.headlineSmall, modifier = modifier.semantics { heading() })
}

/** The question line over the picker, 8 dp under the title (F7). */
@Composable
internal fun QuestionLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = Spacing.TitleToText),
    )
}

