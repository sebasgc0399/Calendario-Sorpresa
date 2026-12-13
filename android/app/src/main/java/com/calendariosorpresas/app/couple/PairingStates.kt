package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.ui.StateKind
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant
import java.time.MonthDay

// The pairing screens' states and moves (U3.4, P1-P5), as data, so each
// screen's rules are checked without Compose or Firestore's reads.
// CoupleSetup.kt and the Pairing*.kt screens show them and run the writes.

// The pairing screen

/** The pairing screen's load of the user's couple. */
internal sealed interface SetupState {
    data object Loading : SetupState
    data object Error : SetupState

    /** Loaded: the home ([HomePage]) follows the user's couple and its pending invite. */
    data object Ready : SetupState
}

/** A [com.calendariosorpresas.app.ui.StateBlock] the pairing screen shows instead of a step. */
internal data class SetupBlock(val kind: StateKind, val message: String)

/**
 * The state block in [state] (S4), with the [home] and [entry] steps:
 * a centred progress while loading, the failed load, and, once paired with
 * no step to show, the calendars that could not be created. Null while a
 * step shows.
 */
internal fun setupBlock(state: SetupState, home: HomePage?, entry: EntryPage?): SetupBlock? = when (state) {
    SetupState.Loading -> SetupBlock(StateKind.LOADING, LOADING_TEXT)
    SetupState.Error -> SetupBlock(StateKind.ERROR, STATUS_FAILED)
    SetupState.Ready -> if (home == null && entry == null) SetupBlock(StateKind.ERROR, CALENDARS_FAILED) else null
}

// P1 «Para empezar»

/** «Invitar» stays disabled until the picker's choice is complete (A10), and enables as a cut. */
internal fun inviteEnabled(birthday: MonthDay?): Boolean = birthday != null

/** The unpaired home: P1 or P2. P3-P5 open over it. */
internal sealed interface HomePage {
    /** P1: no couple yet. */
    data object Start : HomePage

    /** P2 for [couple], the user's one-member couple (null while its first write runs), in [state]. */
    data class Invitation(val couple: Couple?, val state: InvitationState) : HomePage
}

/**
 * The home for [status] as loaded, with the pending [invite] its code names
 * (null when there is none) at [now]: P1 when single, P2 while waiting, none
 * once paired (the screen then offers the calendars' retry).
 */
internal fun homeOf(status: CoupleStatus, invite: StoredInvite?, now: Instant): HomePage? = when (status) {
    CoupleStatus.Single -> HomePage.Start
    is CoupleStatus.Waiting -> HomePage.Invitation(status.couple, invitationOf(invite, now))
    is CoupleStatus.Paired -> null
}

// P2 «Tu invitación»

/** P2's states (U3.4). */
internal sealed interface InvitationState {
    /** A write is making the code: the sheet shows its skeleton. */
    data object Creating : InvitationState

    /** [code] works until [expiresAt]: the QR, the code, the share and the copy. */
    data class Ready(val code: String, val expiresAt: Instant) : InvitationState

    /** No code works: it expired, or it was revoked or used. Only «Crear otra invitación». */
    data object Expired : InvitationState

    /** [request] failed: «Reintentar» runs it again. */
    data class Failed(val request: InvitationRequest) : InvitationState

    /** The partner joined (the couple's listener): P5 next. */
    data object Joined : InvitationState
}

/** P2's writes: the first invitation (P1's «Invitar»), or a new code («Crear otra invitación»). */
internal enum class InvitationRequest { CREATE, RENEW }

/** The couple's pending [invite] at [now]: ready until it expires; expired when it has, or when there is none. */
internal fun invitationOf(invite: StoredInvite?, now: Instant): InvitationState =
    if (invite == null || isInviteExpired(invite.createdAt, now)) {
        InvitationState.Expired
    } else {
        InvitationState.Ready(invite.code, invite.createdAt.plus(INVITE_LIFETIME))
    }

/** A code written at [now]: the server's createdAt is the request's time, so it works for 7 days from now. */
internal fun invitationWritten(code: String, now: Instant): InvitationState =
    InvitationState.Ready(code, now.plus(INVITE_LIFETIME))

/** [state] at [now]: a ready code expires at its time, as the rules start refusing its join; nothing else moves. */
internal fun invitationAt(state: InvitationState, now: Instant): InvitationState =
    if (state is InvitationState.Ready && !now.isBefore(state.expiresAt)) InvitationState.Expired else state

/** «Compartir enlace» and «Copiar código» need a code that works. */
internal fun canShare(state: InvitationState): Boolean = state is InvitationState.Ready

/** «Crear otra invitación» needs a settled invitation: one that works, or one that expired. */
internal fun canRenew(state: InvitationState): Boolean = state is InvitationState.Ready || state == InvitationState.Expired

/** P2's buttons (UX batch S3). */
internal enum class InvitationButton { SHARE, COPY, RENEW, RETRY, HAVE_INVITATION }

/** P2's pinned block in a state: its [primary] on top, the [secondaries] under it; [busy] while a code is written. */
internal data class InvitationActions(
    val primary: InvitationButton,
    val secondaries: List<InvitationButton>,
    val busy: Boolean = false,
)

/**
 * P2's pinned buttons in [state] (S3): with a code, or while one is written
 * (busy), «Compartir enlace» on top, then «Copiar código» and «Crear otra
 * invitación»; once it no longer works, «Crear otra invitación» on top with
 * no share and no copy; after a failed write, «Reintentar». «Tengo una
 * invitación» is never pinned: it is a compact Secondary in the content,
 * under the status line (UX answer 1).
 */
internal fun invitationActions(state: InvitationState): InvitationActions {
    val code = listOf(InvitationButton.COPY, InvitationButton.RENEW)
    return when (state) {
        is InvitationState.Ready, InvitationState.Joined -> InvitationActions(InvitationButton.SHARE, code)
        InvitationState.Creating -> InvitationActions(InvitationButton.SHARE, code, busy = true)
        InvitationState.Expired -> InvitationActions(InvitationButton.RENEW, emptyList())
        is InvitationState.Failed -> InvitationActions(InvitationButton.RETRY, emptyList())
    }
}

/** Whether P2's status line in [state] is still waiting (a code that works): no mark, muted (UX answer 3). */
internal fun invitationLineWaits(state: InvitationState): Boolean = state is InvitationState.Ready

/** Whether [button] takes a tap in [state]: share and copy need a code that works, a new code a settled one. */
internal fun invitationButtonEnabled(button: InvitationButton, state: InvitationState): Boolean = when (button) {
    InvitationButton.SHARE, InvitationButton.COPY -> canShare(state)
    InvitationButton.RENEW -> canRenew(state)
    InvitationButton.RETRY -> state is InvitationState.Failed
    InvitationButton.HAVE_INVITATION -> true
}

/** «Crear otra invitación» asks first (text 95) only while the code it replaces still works. */
internal fun renewAsks(state: InvitationState): Boolean = state is InvitationState.Ready

/** «Código copiado» (text 94) shows only below Android 13, whose own confirmation of a copy is missing. */
internal fun confirmsCopy(sdkInt: Int): Boolean = sdkInt < ANDROID_13

private const val ANDROID_13 = 33

/** What P2's sheet shows (S4): never a skeleton for good. */
internal enum class InviteSheet {
    /** The QR and the code that works. */
    CODE,

    /** The QR's and the code's places, while a code is written. */
    SKELETON,

    /** The old code, muted and struck through, with no QR: it no longer works. */
    STRUCK_CODE,

    /** The failed write's state block in the sheet's place. */
    FAILURE,
}

/** P2's sheet in [state], [coupleCode] being the couple's last code; null for no sheet (no code to show). */
internal fun inviteSheet(state: InvitationState, coupleCode: String?): InviteSheet? = when (state) {
    is InvitationState.Ready -> InviteSheet.CODE
    InvitationState.Creating -> InviteSheet.SKELETON
    InvitationState.Expired -> coupleCode?.let { InviteSheet.STRUCK_CODE }
    is InvitationState.Failed -> InviteSheet.FAILURE
    InvitationState.Joined -> null
}

/**
 * The couple whose join P2 listens for (the snapshot listener, call sequence
 * 5): the user's own couple once written, until the partner joins.
 */
internal fun listenedCouple(home: HomePage?): String? =
    (home as? HomePage.Invitation)?.takeIf { it.state != InvitationState.Joined }?.couple?.id

// P3, the code

/** P3's states, from [lookUpInvite] (U3.4). */
internal sealed interface CodeEntryState {
    /** Fewer than 8 characters. */
    data object Typing : CodeEntryState

    /** [code] is being looked up. */
    data class Checking(val code: String) : CodeEntryState

    /** Not a code, or one used, revoked or expired: one text for all (79 A). */
    data object Unusable : CodeEntryState

    /** The user's own code (U3.3). */
    data object Own : CodeEntryState

    /** The user is already in a couple of two (U3.2). */
    data object AlreadyPaired : CodeEntryState

    /** The lookup failed (offline): «Reintentar». */
    data object Failed : CodeEntryState

    /** An invitation the user may accept: P4 next. */
    data class Valid(val invite: StoredInvite) : CodeEntryState
}

/** An invitation link anywhere in a text, up to its code (and a closing slash): what P3 looks for in a paste. */
private val LINK_IN_TEXT = Regex("""https://${Regex.escape(INVITE_LINK_HOST)}/i/[0-9A-Za-z]+/?""", RegexOption.IGNORE_CASE)

/** The code after «código», as [inviteShareMessage] writes it: its two halves, split or not. */
private val CODE_IN_TEXT = Regex("""c[óo]digo\s+([0-9A-Za-z]{4})\s*[·-]?\s*([0-9A-Za-z]{4})""", RegexOption.IGNORE_CASE)

/** A code's halves may also be split by a hyphen (K7P4-QX2M), as by [CODE_SEPARATOR]. */
private const val CODE_HYPHEN = '-'

/**
 * The code a pasted text carries: its invitation link's, anywhere in it, or
 * else the one after «código». So the whole message «Compartir enlace» sends
 * fills in its own code. Null when it carries neither.
 */
internal fun inviteCodeInText(text: String): String? =
    LINK_IN_TEXT.findAll(text).firstNotNullOfOrNull { inviteCodeFromLink(it.value) }
        ?: CODE_IN_TEXT.findAll(text).firstNotNullOfOrNull { parseInviteCode(it.groupValues[1] + it.groupValues[2]) }

/**
 * What the code field holds for [typed] text: the code a pasted text
 * carries ([inviteCodeInText]), or the text through the shared normaliser
 * ([codeInput]: uppercase, no separator, no spaces) without hyphens, at most
 * 8 characters.
 */
internal fun codeFieldText(typed: String): String =
    inviteCodeInText(typed) ?: codeInput(typed.filterNot { it == CODE_HYPHEN }).take(CODE_LENGTH)

/** While P3 checks a code it says «Comprobando…» (text 92) and the field takes no typing. */
internal fun codeChecks(state: CodeEntryState): Boolean = state is CodeEntryState.Checking

/** P3 for the field's [text]: typing until it has 8 characters, then checking it. */
internal fun codeEntryFor(text: String): CodeEntryState =
    if (text.length < CODE_LENGTH) CodeEntryState.Typing else CodeEntryState.Checking(text)

/** P3 after [lookup]. */
internal fun codeEntryOf(lookup: InviteLookup): CodeEntryState = when (lookup) {
    InviteLookup.Invalid, InviteLookup.Missing, InviteLookup.Expired -> CodeEntryState.Unusable
    InviteLookup.Own -> CodeEntryState.Own
    InviteLookup.AlreadyPaired -> CodeEntryState.AlreadyPaired
    is InviteLookup.Valid -> CodeEntryState.Valid(lookup.invite)
}

/**
 * Where the field shows [CODE_SEPARATOR] in a code [length] characters long,
 * so it reads in its two halves as a code is shown (K7P4·QX2M): after the
 * first half, once the text passes it; null before. The field holds no
 * separator.
 */
internal fun separatorAt(length: Int): Int? = (CODE_LENGTH / 2).takeIf { length > it }

// P4, joining

/** P4's states (U3.4). */
internal sealed interface JoinState {
    /** «Unirme» waits for the joiner's birthday. */
    data object Choosing : JoinState

    /** The join's writes are running. */
    data object Joining : JoinState

    /** The join failed: «Reintentar». */
    data object Failed : JoinState

    /** Refused before any write: the user's own invitation. */
    data object Own : JoinState

    /** Refused before any write: the user is already in a couple of two. */
    data object AlreadyPaired : JoinState

    /** Joined: P5 next. */
    data object Joined : JoinState
}

/** P4 after [joinCouple]'s [result]. */
internal fun joinStateOf(result: JoinResult): JoinState = when (result) {
    JoinResult.Joined -> JoinState.Joined
    JoinResult.Own -> JoinState.Own
    JoinResult.AlreadyPaired -> JoinState.AlreadyPaired
}

/** «Unirme» needs a complete birthday, and runs once: a failure retries with «Reintentar». */
internal fun joinEnabled(birthday: MonthDay?, state: JoinState): Boolean = birthday != null && state == JoinState.Choosing

/** P4's Primary: its [text], whether it takes a tap, and whether it shows «Uniéndome…» ([busy]). */
internal data class JoinButton(val text: String, val enabled: Boolean, val busy: Boolean)

/**
 * P4's Primary in [state] (S4): «Unirme» once a [birthday] is chosen, busy
 * as «Uniéndome…» while the join runs and until P5 takes over, «Reintentar»
 * after a failure, and off after a refusal.
 */
internal fun joinButton(birthday: MonthDay?, state: JoinState): JoinButton = when (state) {
    JoinState.Choosing -> JoinButton(JOIN, enabled = joinEnabled(birthday, state), busy = false)
    JoinState.Joining, JoinState.Joined -> JoinButton(JOIN, enabled = true, busy = true)
    JoinState.Failed -> JoinButton(RETRY, enabled = birthday != null, busy = false)
    JoinState.Own, JoinState.AlreadyPaired -> JoinButton(JOIN, enabled = false, busy = false)
}

// P3-P5 over the home

/** P3-P5, which open over the unpaired home ([HomePage]). */
internal sealed interface EntryPage {
    /** P3, with a code a link brought ([prefill]) or none. */
    data class Code(val prefill: String?) : EntryPage

    /** P4 for [invite]. */
    data class Join(val invite: StoredInvite) : EntryPage

    /**
     * P5 for [coupleId] with the couple's two [pages], opened as [arrival]
     * says. On the inviter's phone, [waiting] is the P2 state whose copy
     * leaves at J1 (none on a start that finds the couple complete).
     */
    data class Together(
        val pages: List<MonthDay?>,
        val arrival: TogetherArrival,
        val coupleId: String,
        val waiting: InvitationState? = null,
    ) : EntryPage
}

private const val SAVED_CODE = "code"
private const val SAVED_JOIN = "join"

/**
 * [entry] as a rotation keeps it, in strings a Bundle holds: P3 with its
 * link's code, P4 with its invite. P5 is not kept: its flag is set at t0, so
 * it would not play again, and the reload after a rotation finds the couple
 * paired.
 */
internal fun savedEntry(entry: EntryPage?): ArrayList<String?>? = when (entry) {
    is EntryPage.Code -> arrayListOf(SAVED_CODE, entry.prefill)
    is EntryPage.Join -> with(entry.invite) {
        arrayListOf(SAVED_JOIN, code, coupleId, inviterUid, inviterName, createdAt.toString())
    }
    is EntryPage.Together, null -> null
}

/** The page [savedEntry] kept; null for none, or for anything it does not read. */
internal fun restoredEntry(saved: List<String?>?): EntryPage? = when (saved?.firstOrNull()) {
    SAVED_CODE -> EntryPage.Code(saved.getOrNull(1))
    SAVED_JOIN -> runCatching {
        val (code, coupleId, inviterUid, inviterName, createdAt) = saved.drop(1).map { checkNotNull(it) }
        EntryPage.Join(StoredInvite(code, coupleId, inviterUid, inviterName, Instant.parse(createdAt)))
    }.getOrNull()
    else -> null
}

/**
 * Whether a link's code may open P3 now: over an unpaired [home], not during
 * P5 ([together]), and not while «Unirme» runs ([joining]): leaving P4 then
 * would cancel the join's writes mid-flight. A code that waits opens P3 once
 * the join settles, unless it paired the user.
 */
internal fun linkOpensCode(home: HomePage?, together: Boolean, joining: Boolean): Boolean =
    home != null && (home as? HomePage.Invitation)?.state != InvitationState.Joined && !together && !joining

/** Back from P3 or P4 returns home, but not while «Unirme» runs: it waits for the join to settle. */
internal fun backLeavesEntry(joining: Boolean): Boolean = !joining

/**
 * The pending invite P2 shows for [code]: the server's, or, when that read
 * fails (offline: [serverFailed], Firestore's failure), the one this phone
 * cached, as P2 showed from the cache before. It throws only when neither can
 * be read, or on any other failure.
 */
internal suspend fun pendingInviteFor(
    code: String,
    fromServer: suspend (String) -> StoredInvite?,
    fromCache: suspend (String) -> StoredInvite?,
    serverFailed: (Exception) -> Boolean = { it is FirebaseFirestoreException },
): StoredInvite? = try {
    fromServer(code)
} catch (e: Exception) {
    if (!serverFailed(e)) throw e
    fromCache(code)
}

// P5, together

/**
 * The joiner's two pages on P5 (P5-A3): the inviter's from the [couple] as
 * read after joining (an empty page when that read failed), then the
 * joiner's own, the [birthday] they just picked on P4.
 */
internal fun joinerPages(couple: Couple?, birthday: MonthDay): List<MonthDay?> =
    listOf(couple?.let(::pairingPages)?.first(), birthday)
