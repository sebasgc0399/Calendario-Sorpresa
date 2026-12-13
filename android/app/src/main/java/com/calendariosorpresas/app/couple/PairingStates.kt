package com.calendariosorpresas.app.couple

import java.time.Instant
import java.time.MonthDay

// The pairing screens' states and moves (U3.4, P1-P5), as data, so each
// screen's rules are checked without Compose or Firestore. CoupleSetup.kt and
// the Pairing*.kt screens show them and run the writes.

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

/**
 * What the code field holds for [typed] text: the code of a pasted
 * invitation link, or the text through the shared normaliser ([codeInput]:
 * uppercase, no separator, no spaces), at most 8 characters.
 */
internal fun codeFieldText(typed: String): String =
    inviteCodeFromLink(typed) ?: codeInput(typed).take(CODE_LENGTH)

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

// P5, together

/**
 * P5's timeline, from when it shows: the partner's dashed sheet fills in
 * after [FILL_START_MS] over [FILL_MS] (STD), CONFIRM fires when it is full,
 * and «¡Ya están juntos!» holds [HOLD_MS] before the calendars load. The
 * author's: the board has no timing.
 */
internal object TogetherTiming {
    const val FILL_START_MS = 300L
    const val FILL_MS = 400
    const val HOLD_MS = 2000L
}

/** When the partner's sheet is full and CONFIRM fires: at once with «Quitar animaciones». */
internal fun togetherFilledAtMs(animate: Boolean): Long =
    if (animate) TogetherTiming.FILL_START_MS + TogetherTiming.FILL_MS else 0L

/** When P5 hands over to the calendars: the hold is reading time, so it stays with «Quitar animaciones». */
internal fun togetherDoneAtMs(animate: Boolean): Long = togetherFilledAtMs(animate) + TogetherTiming.HOLD_MS

/**
 * The joiner's two pages on P5: the [couple]'s as read after joining, or,
 * when that read failed, an empty page for the inviter and the joiner's own
 * [birthday].
 */
internal fun joinerPages(couple: Couple?, birthday: MonthDay): List<MonthDay?> =
    couple?.let(::pairingPages) ?: listOf(null, birthday)
