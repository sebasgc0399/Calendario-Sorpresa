package com.calendariosorpresas.app.couple

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.time.MonthDay
import java.util.Locale
import java.util.Random

// Pairing by code (U3.1-U3.3, the contract's S4-S6): the code, an invitation's
// states, and the batches of the contract's call sequences, built as data so
// they can be checked key by key. CoupleRepository.kt commits them.

/** Crockford's base32 (the contract's S4): the digits and the letters but I, L, O and U. */
internal const val CODE_ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

/** A code's length: 8 characters of 5 bits, so 40 random bits (U3.1, the contract's S4). */
internal const val CODE_LENGTH = 8

/** What splits a shown code in its two halves (K7P4·QX2M); a stored code has none. */
const val CODE_SEPARATOR = '·'

/** A stored code, as the rules check the invite's id: uppercase, no separator. */
private val STORED_CODE = Regex("[0-9A-HJKMNP-TV-Z]{$CODE_LENGTH}")

/** How long an invitation lasts: it expires 7 days after its createdAt (U3.1). */
val INVITE_LIFETIME: Duration = Duration.ofDays(7)

/** The code for the 40 bits of [bits] (5 bytes, in order), 5 bits per character, the highest first. */
internal fun inviteCodeOf(bits: ByteArray): String {
    require(bits.size * 8 == CODE_LENGTH * 5) { "A code holds ${CODE_LENGTH * 5} bits" }
    val value = bits.fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xFF) }
    return buildString(CODE_LENGTH) {
        for (index in CODE_LENGTH - 1 downTo 0) append(CODE_ALPHABET[((value shr (5 * index)) and 31).toInt()])
    }
}

/** A new code: 40 bits from [random], a [SecureRandom] unless a test hands another. */
fun newInviteCode(random: Random = SecureRandom()): String =
    inviteCodeOf(ByteArray(CODE_LENGTH * 5 / 8).also(random::nextBytes))

/** [code] as the screens show it: its two halves around [CODE_SEPARATOR], K7P4·QX2M. */
fun displayCode(code: String): String = code.take(CODE_LENGTH / 2) + CODE_SEPARATOR + code.drop(CODE_LENGTH / 2)

/** What the code field (P3) holds for [typed] or pasted text: uppercase, without the separator or spaces. */
fun codeInput(typed: String): String =
    typed.uppercase(Locale.ROOT).filterNot { it == CODE_SEPARATOR || it.isWhitespace() }

/** The stored code [typed] names; null when it is none: the wrong length, or a character the alphabet lacks. */
fun parseInviteCode(typed: String): String? = codeInput(typed).takeIf(STORED_CODE::matches)

/**
 * Whether an invitation made at [createdAt] has expired at [now]: from
 * createdAt + 7 days on, the instant the rules start refusing its join.
 */
fun isInviteExpired(createdAt: Instant, now: Instant): Boolean = !now.isBefore(createdAt.plus(INVITE_LIFETIME))

/**
 * A pending invitation, `invites/{code}`: the inviter's one-member couple,
 * the inviter, their name as the joiner sees it (P4), and when it was made.
 */
data class StoredInvite(
    val code: String,
    val coupleId: String,
    val inviterUid: String,
    val inviterName: String,
    val createdAt: Instant,
)

/** The invite stored as [data] under [code]; null when a field is missing. */
internal fun inviteFrom(code: String, data: Map<String, Any?>): StoredInvite? = StoredInvite(
    code = code,
    coupleId = data["coupleId"] as? String ?: return null,
    inviterUid = data["inviterUid"] as? String ?: return null,
    inviterName = data["inviterName"] as? String ?: return null,
    createdAt = (data["createdAt"] as? Timestamp)?.toInstant() ?: return null,
)

/** What a code typed, pasted or brought by a link leads to (P3), for the screens to show. */
sealed interface InviteLookup {
    /** Not a code: the wrong length, or a character the alphabet lacks. */
    data object Invalid : InviteLookup

    /** No invitation has this code: it was used, revoked, or never made. */
    data object Missing : InviteLookup

    /** The invitation is 7 days old or more ([isInviteExpired]). */
    data object Expired : InviteLookup

    /** The user's own invitation (U3.3). */
    data object Own : InviteLookup

    /** The user is already in a couple of two, so joining another is refused (U3.2). */
    data object AlreadyPaired : InviteLookup

    /** An invitation the user may accept, from [StoredInvite.inviterName] (P4). */
    data class Valid(val invite: StoredInvite) : InviteLookup
}

/**
 * What [invite] (null when there is none) means to [myUid] at [now], in the
 * contract's order: missing, expired, the user's own, else valid. Whether the
 * user is already paired is asked only of a valid one.
 */
internal fun inviteVerdict(invite: StoredInvite?, myUid: String, now: Instant): InviteLookup = when {
    invite == null -> InviteLookup.Missing
    isInviteExpired(invite.createdAt, now) -> InviteLookup.Expired
    invite.inviterUid == myUid -> InviteLookup.Own
    else -> InviteLookup.Valid(invite)
}

/** How «Unirme» ended (P4). */
sealed interface JoinResult {
    data object Joined : JoinResult

    /** Refused before any write: the invitation is the user's own. */
    data object Own : JoinResult

    /** Refused before any write: the user is already in a couple of two (the rules cannot see it). */
    data object AlreadyPaired : JoinResult
}

/** Why [myUid], whose couples are [myCouples], may not join through [invite]; null when they may. */
internal fun joinRefusal(myUid: String, invite: StoredInvite, myCouples: List<Couple>): JoinResult? = when {
    invite.inviterUid == myUid -> JoinResult.Own
    myCouples.any { it.isComplete } -> JoinResult.AlreadyPaired
    else -> null
}

/** [uid]'s own invitations nobody accepted: the one-member couples they created, withdrawn when they join another. */
internal fun ownPendingCouples(uid: String, myCouples: List<Couple>): List<Couple> =
    myCouples.filter { !it.isComplete && it.createdBy == uid }

/**
 * The inviter's name the rules require on an invite, read from the ID token's
 * claims as the rules read them (`token.get('name', token.email)`): the
 * [tokenName] claim, which is the Google display name, or the [tokenEmail]
 * claim when there is no name. A claim that is not text counts as missing.
 */
internal fun inviterName(tokenName: Any?, tokenEmail: Any?): String? = tokenName as? String ?: tokenEmail as? String

/**
 * Whether the ID token must be refreshed before inviting: the name on it is
 * not the one this phone has, as after a name changed here since sign-in.
 */
internal fun tokenNeedsRefresh(tokenName: Any?, displayName: String?): Boolean = tokenName != displayName

/** A value the server writes in a [BatchWrite]: Firestore's FieldValue sentinels, which tests cannot compare. */
internal sealed interface FieldOp {
    /** `FieldValue.serverTimestamp()`. */
    data object ServerTime : FieldOp

    /** `FieldValue.delete()`. */
    data object Remove : FieldOp

    /** `FieldValue.arrayUnion(item)`. */
    data class AddToList(val item: String) : FieldOp
}

/** [value] as Firestore writes it: a [FieldOp] as its sentinel, anything else as it is. */
internal fun firestoreValue(value: Any): Any = when (value) {
    FieldOp.ServerTime -> FieldValue.serverTimestamp()
    FieldOp.Remove -> FieldValue.delete()
    is FieldOp.AddToList -> FieldValue.arrayUnion(value.item)
    else -> value
}

/** One write of a batch, by its document's path. */
internal sealed interface BatchWrite {
    val path: String

    /** A new document (the rules refuse it on an existing invite, which takes no update). */
    data class Set(override val path: String, val fields: Map<String, Any>) : BatchWrite

    /** Changes [fields] only; a dotted key names one map entry ("birthdays.<uid>"). */
    data class Update(override val path: String, val fields: Map<String, Any>) : BatchWrite

    data class Delete(override val path: String) : BatchWrite
}

private fun couplePath(coupleId: String) = "couples/$coupleId"

private fun invitePath(code: String) = "invites/$code"

/** `invites/{code}`: exactly the four keys the rules accept. */
private fun inviteDocument(coupleId: String, uid: String, inviterName: String): Map<String, Any> = mapOf(
    "coupleId" to coupleId,
    "inviterUid" to uid,
    "inviterName" to inviterName,
    "createdAt" to FieldOp.ServerTime,
)

/**
 * The old invite's delete, only when it was read ([old]) and still names this
 * couple: one remade by another couple is theirs, and deleting a missing one
 * is refused (30432b6).
 */
private fun deleteOwnInvite(coupleId: String, old: StoredInvite?): List<BatchWrite> =
    listOfNotNull(old?.takeIf { it.coupleId == coupleId }?.let { BatchWrite.Delete(invitePath(it.code)) })

/**
 * Inviting (call sequence 1, P1 → P2): the couple with only [uid], their own
 * birthday, [code] and their own [email] (the token's, 3ca0f7a), and its
 * invite, in one batch.
 */
internal fun inviteBatch(
    coupleId: String,
    uid: String,
    email: String,
    birthday: MonthDay,
    code: String,
    inviterName: String,
): List<BatchWrite> = listOf(
    BatchWrite.Set(
        couplePath(coupleId),
        mapOf(
            "memberUids" to listOf(uid),
            "createdBy" to uid,
            "createdAt" to FieldOp.ServerTime,
            "birthdays" to mapOf(uid to birthday.toString()),
            "inviteCode" to code,
            "memberEmails" to mapOf(uid to email),
        ),
    ),
    BatchWrite.Set(invitePath(code), inviteDocument(coupleId, uid, inviterName)),
)

/**
 * «Crear otra invitación» (call sequence 2): the [old] invite goes
 * ([deleteOwnInvite]), the one for [code] comes, and the couple names it.
 */
internal fun newInvitationBatch(
    coupleId: String,
    uid: String,
    old: StoredInvite?,
    code: String,
    inviterName: String,
): List<BatchWrite> = deleteOwnInvite(coupleId, old) +
    BatchWrite.Set(invitePath(code), inviteDocument(coupleId, uid, inviterName)) +
    BatchWrite.Update(couplePath(coupleId), mapOf("inviteCode" to code))

/** Revoking with no new code (call sequence 3): the [old] invite goes and the couple keeps no code. */
internal fun revokeBatch(coupleId: String, old: StoredInvite?): List<BatchWrite> =
    deleteOwnInvite(coupleId, old) + BatchWrite.Update(couplePath(coupleId), mapOf("inviteCode" to FieldOp.Remove))

/** Withdrawing the whole invitation (call sequence 3): the [old] invite and the one-member couple go. */
internal fun withdrawBatch(coupleId: String, old: StoredInvite?): List<BatchWrite> =
    deleteOwnInvite(coupleId, old) + BatchWrite.Delete(couplePath(coupleId))

/**
 * «Unirme» (call sequence 4): the couple gains only [uid], their own
 * [birthday] and their own [email] (the token's: nobody joins unseen, U3.9 and
 * 3ca0f7a) and loses its code, and the invite goes; nothing else changes.
 */
internal fun joinBatch(invite: StoredInvite, uid: String, email: String, birthday: MonthDay): List<BatchWrite> = listOf(
    BatchWrite.Update(
        couplePath(invite.coupleId),
        mapOf(
            "memberUids" to FieldOp.AddToList(uid),
            // Firebase Auth uids hold no dots, so "birthdays.<uid>" names one map entry.
            "birthdays.$uid" to birthday.toString(),
            "inviteCode" to FieldOp.Remove,
            "memberEmails.$uid" to email,
        ),
    ),
    BatchWrite.Delete(invitePath(invite.code)),
)
