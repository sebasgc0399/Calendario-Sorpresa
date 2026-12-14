package com.calendariosorpresas.app.couple

import android.util.Log
import com.calendariosorpresas.app.calendar.CoupleDates
import com.calendariosorpresas.app.calendar.Occasion
import com.calendariosorpresas.app.calendar.PersonalDay
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.MonthDay
import java.time.format.DateTimeParseException

private const val TAG = "CoupleRepository"

/**
 * A pair of users, stored in `couples/{id}`. One user creates it with only
 * their uid, their birthday and an invite code (U3); the partner joins by
 * adding their own uid and birthday. Calendars name their couple in
 * `coupleId`, and the rules let a builder create a calendar only for the other
 * member of a complete couple.
 *
 * [dates]: each member's own birthday and personal days and the couple's
 * anniversaries, which decide who builds which month ([com.calendariosorpresas.app.calendar.plannedCalendars]).
 * [inviteCode]: the pending invitation's code, while nobody has joined.
 */
data class Couple(
    val id: String,
    val memberUids: List<String>,
    val createdBy: String,
    val dates: CoupleDates = CoupleDates.NONE,
    val inviteCode: String? = null,
    /** Each member's own email by uid, written by that member (3ca0f7a): how the inviter sees who joined (U3.9). */
    val memberEmails: Map<String, String> = emptyMap(),
) {
    /** Two members: the app is for two people for now, and the rules allow no more. */
    val isComplete: Boolean get() = memberUids.size == 2

    fun partnerOf(uid: String): String? = memberUids.firstOrNull { it != uid }
}

/** Where a user stands in pairing, from their side. */
sealed interface CoupleStatus {
    data class Paired(val couple: Couple) : CoupleStatus

    /** The user invited someone who has not joined yet. */
    data class Waiting(val couple: Couple) : CoupleStatus

    data object Single : CoupleStatus
}

/** How many codes an invitation tries when the one drawn is someone's live code. */
private const val CODE_ATTEMPTS = 3

private fun couples(): CollectionReference = FirebaseFirestore.getInstance().collection("couples")

private fun invites(): CollectionReference = FirebaseFirestore.getInstance().collection("invites")

/**
 * The user's complete couple, or null when they are not paired yet.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadPairedCouple(uid: String): Couple? = myCouples(uid).firstOrNull { it.isComplete }

/**
 * Where [user] stands in pairing: paired, waiting on their own invitation, or
 * neither. An invitation to them comes by its code ([lookUpInvite]).
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadCoupleStatus(user: FirebaseUser): CoupleStatus {
    val mine = myCouples(user.uid)
    mine.firstOrNull { it.isComplete }?.let { return CoupleStatus.Paired(it) }
    mine.firstOrNull()?.let { return CoupleStatus.Waiting(it) }
    return CoupleStatus.Single
}

/**
 * Invites (P1 → P2, call sequence 1): one batch makes the couple with only
 * [user], their own [birthday] and a new code, and the code's invite. Returns
 * the couple as written.
 *
 * Throws [FirebaseException] when Firestore or the ID token's refresh fails or
 * the rules reject the batch, and [IllegalStateException] when [user] has no
 * email (a Google account always has one).
 */
suspend fun createCoupleWithInvite(user: FirebaseUser, birthday: MonthDay): Couple {
    val email = ownEmail(user)
    val name = signedInviterName(user)
    val coupleId = couples().document().id
    val code = withFreshCode { code -> commit(inviteBatch(coupleId, user.uid, email, birthday, code, name)) }
    return Couple(
        id = coupleId,
        memberUids = listOf(user.uid),
        createdBy = user.uid,
        dates = CoupleDates(mapOf(user.uid to birthday)),
        inviteCode = code,
        memberEmails = mapOf(user.uid to email),
    )
}

/**
 * «Crear otra invitación» (call sequence 2): a new code for [coupleId], the
 * user's one-member couple, whose old invite stops working in the same batch.
 * Returns the new code.
 *
 * Throws [FirebaseException] when Firestore or the ID token's refresh fails or
 * the rules reject the batch (someone joined meanwhile), and
 * [IllegalStateException] when the token has neither a name nor an email.
 */
suspend fun newInvitation(user: FirebaseUser, coupleId: String): String {
    val name = signedInviterName(user)
    val old = pendingInvite(coupleId)
    return withFreshCode { code -> commit(newInvitationBatch(coupleId, user.uid, old, code, name)) }
}

/**
 * Revokes the pending invitation of [coupleId] and leaves the couple with no
 * code (call sequence 3).
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the batch.
 */
suspend fun revokeInvitation(coupleId: String) {
    commit(revokeBatch(coupleId, pendingInvite(coupleId)))
}

/**
 * Reads `invites/[code]` from the server: null when there is none (used,
 * revoked or never made) or it lacks a field. Any user signed in may read one
 * by its code; nobody may list them.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails, offline included.
 */
suspend fun readInvite(code: String): StoredInvite? =
    invites().document(code).get(Source.SERVER).await().data?.let { inviteFrom(code, it) }

/**
 * Reads `invites/[code]` from this phone's cache only, for P2 offline: null
 * when the cache knows it is gone or it lacks a field. A createdAt still
 * pending on the server reads as the local estimate.
 *
 * Throws [FirebaseFirestoreException] when the cache does not hold it.
 */
suspend fun readCachedInvite(code: String): StoredInvite? =
    invites().document(code).get(Source.CACHE).await()
        .getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?.let { inviteFrom(code, it) }

/**
 * What [typed] (a code typed, pasted, or brought by a link) leads to for
 * [user] at [now] (P3): not a code, missing, expired, their own, already
 * paired, or valid with the inviter's name.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun lookUpInvite(user: FirebaseUser, typed: String, now: Instant = Instant.now()): InviteLookup {
    val code = parseInviteCode(typed) ?: return InviteLookup.Invalid
    val verdict = inviteVerdict(readInvite(code), user.uid, now)
    if (verdict is InviteLookup.Valid && loadPairedCouple(user.uid) != null) return InviteLookup.AlreadyPaired
    return verdict
}

/** The most anniversaries a couple keeps (U2.6). */
const val MAX_ANNIVERSARIES = 2

/** The most characters (code points, as the rules count them) a date's name keeps (answer 102). */
const val MAX_ANNIVERSARY_NAME = 30

/** Every line break the rules refuse in a name: \n, \r, U+000B, U+000C, U+0085, U+2028, U+2029. */
private val LineBreak = Regex("[\\n\\r\\u000B\\u000C\\u0085\\u2028\\u2029]")

/** A run of whitespace, Unicode separators (\p{Z}) or line breaks. */
private val SpaceRun = Regex("[\\s\\p{Z}\\u0085]+")

/** Whitespace and Unicode separators only, or nothing. */
private val OnlySpaces = Regex("[\\s\\p{Z}\\u0085]*")

/**
 * [typed] as a date's name is stored (answer 104 and its UX spec): every
 * line break reads as a space, a run of spaces or Unicode separators as one
 * space, and the ends are trimmed. Null, no entry, when nothing is left or it
 * reads «Aniversario» in any case: the date is then named «Aniversario»
 * ([CoupleDates.anniversaryName]).
 */
internal fun anniversaryNameOf(typed: String): String? =
    typed.replace(SpaceRun, " ").trim().takeUnless { it.isEmpty() || it.equals(Occasion.ANNIVERSARY.title, ignoreCase = true) }

/**
 * Whether the rules keep [name] (their isDayName): 1 to
 * [MAX_ANNIVERSARY_NAME] code points, no line break of any kind, and not only
 * whitespace or Unicode separators. A non-breaking space between words is
 * allowed.
 */
private fun isRulesName(name: String): Boolean =
    name.codePointCount(0, name.length) <= MAX_ANNIVERSARY_NAME &&
        !LineBreak.containsMatchIn(name) &&
        !OnlySpaces.matches(name)

/** Whether [name] is one this app writes: a name the rules keep, trimmed. */
private fun isStoredName(name: String): Boolean = isRulesName(name) && name == name.trim()

/**
 * The couple's own dates as one write: [dates] and their [names], always
 * together, since the rules check the names' keys against the dates written
 * with them (special-day-names S3).
 */
data class Anniversaries(val dates: List<MonthDay>, val names: Map<MonthDay, String>)

/**
 * The «Tu cuenta» settings write (the contract's call sequence 6): any mix of
 * [uid]'s own pay account ([ledgerSettingsWrite]), their own birthday, the
 * couple's anniversaries, which either member edits (the last write wins), and
 * [uid]'s own personal days, and nothing else. A null leaves that field as it
 * is; empty [anniversaries] or [personalDays] clear them. Anniversaries are
 * written distinct and ascending, as the rules require, and with them the
 * whole `anniversaryNames` map: one entry per named date among them, so a
 * removed date's name goes in the same write. Personal days are written as
 * [uid]'s whole list of ids, distinct and in [PersonalDay]'s order, under
 * `personalDays.<uid>` (special-day-names S9).
 *
 * Throws [IllegalArgumentException] for more than [MAX_ANNIVERSARIES] distinct
 * anniversaries, or a name the rules refuse (see [anniversaryNameOf]).
 */
internal fun coupleSettingsWrite(
    uid: String,
    account: String? = null,
    birthday: MonthDay? = null,
    anniversaries: Anniversaries? = null,
    personalDays: List<PersonalDay>? = null,
): Map<String, Any> = buildMap {
    account?.let { putAll(ledgerSettingsWrite(uid, it)) }
    // Firebase Auth uids hold no dots, so "birthdays.<uid>" names one map entry.
    birthday?.let { put("birthdays.$uid", it.toString()) }
    anniversaries?.let { (days, names) ->
        val stored = days.distinct().sorted()
        require(stored.size <= MAX_ANNIVERSARIES) { "A couple keeps at most $MAX_ANNIVERSARIES anniversaries" }
        val named = stored.mapNotNull { day -> names[day]?.let { day to it } }
        require(named.all { (_, name) -> isStoredName(name) }) { "A date's name is 1 to $MAX_ANNIVERSARY_NAME characters on one line" }
        put("anniversaries", stored.map(MonthDay::toString))
        // The whole map, never "anniversaryNames.--MM-DD" paths.
        put("anniversaryNames", named.associate { (day, name) -> day.toString() to name })
    }
    // Like "birthdays.<uid>": one member's entry, their whole list.
    personalDays?.let { days -> put("personalDays.$uid", days.distinct().sorted().map(PersonalDay::id)) }
}

/**
 * Saves [uid]'s settings on the couple ([coupleSettingsWrite]); nothing is
 * written when every one is null. A birthday or anniversary changed here
 * applies to the calendars not made yet (U2.5, U2.6).
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the write, and [IllegalArgumentException] for more than [MAX_ANNIVERSARIES]
 * anniversaries.
 */
suspend fun saveCoupleSettings(
    coupleId: String,
    uid: String,
    account: String? = null,
    birthday: MonthDay? = null,
    anniversaries: Anniversaries? = null,
    personalDays: List<PersonalDay>? = null,
) {
    val write = coupleSettingsWrite(uid, account, birthday, anniversaries, personalDays)
    if (write.isNotEmpty()) couples().document(coupleId).update(write).await()
}

/**
 * «Unirme» (P4, call sequence 4): [user] joins the couple of [invite] with
 * their own [birthday]. Refused before any write when the invitation is their
 * own or they are already in a couple of two (the rules cannot see that).
 * Otherwise their own invitations nobody accepted are withdrawn first, as
 * joining did before, and then one batch joins and deletes the invite.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the join (the invitation expired, was used or revoked meanwhile), and
 * [IllegalStateException] when [user] has no email (a Google account always has one).
 */
suspend fun joinCouple(user: FirebaseUser, invite: StoredInvite, birthday: MonthDay): JoinResult {
    val email = ownEmail(user)
    val mine = myCouples(user.uid)
    joinRefusal(user.uid, invite, mine)?.let { return it }
    try {
        ownPendingCouples(user.uid, mine).forEach { cancelInvite(it) }
    } catch (e: FirebaseFirestoreException) {
        // A leftover invitation of their own is harmless: it never opens their new couple.
        Log.w(TAG, "Could not withdraw the user's own invitations", e)
    }
    commit(joinBatch(invite, user.uid, email, birthday))
    return JoinResult.Joined
}

/**
 * [user]'s email for their own `memberEmails` entry: the rules compare it with
 * the ID token's email, which is this one.
 */
private fun ownEmail(user: FirebaseUser): String =
    checkNotNull(user.email) { "A user without an email cannot be a couple's member" }

/**
 * Withdraws an invitation nobody accepted yet: the one-member [couple] and its
 * pending invite, in one batch (call sequence 3).
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the batch.
 */
suspend fun cancelInvite(couple: Couple) {
    commit(withdrawBatch(couple.id, pendingInvite(couple.id)))
}

/**
 * The pending invite of [coupleId] as the server has it now: the invite its
 * current `inviteCode` names, read, so a batch deletes only an invite it read;
 * null when the couple has no code or its invite is gone.
 */
private suspend fun pendingInvite(coupleId: String): StoredInvite? {
    val code = couples().document(coupleId).get(Source.SERVER).await().getString("inviteCode") ?: return null
    return readInvite(code)
}

/**
 * The name the rules require on [user]'s invite ([inviterName]), read from
 * the ID token's own claims, after refreshing the token when its name is not
 * the one on this phone: the batch then carries the token it is checked against.
 *
 * Throws [FirebaseException] when the token cannot be read or refreshed
 * (offline with an expired token).
 */
private suspend fun signedInviterName(user: FirebaseUser): String {
    var claims = user.getIdToken(false).await().claims
    if (tokenNeedsRefresh(claims["name"], user.displayName)) claims = user.getIdToken(true).await().claims
    return checkNotNull(inviterName(claims["name"], claims["email"])) { "A token with neither a name nor an email cannot invite" }
}

/**
 * Runs [write] with a new code and returns it. A code someone already holds
 * fails the batch (a create on a live invite), so another one is drawn (call
 * sequence 1), up to [CODE_ATTEMPTS] codes.
 */
private suspend fun withFreshCode(write: suspend (code: String) -> Unit): String {
    var attempt = 1
    while (true) {
        val code = newInviteCode()
        try {
            write(code)
            return code
        } catch (e: FirebaseFirestoreException) {
            val taken = e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && inviteExists(code)
            if (!taken || attempt == CODE_ATTEMPTS) throw e
        }
        attempt++
    }
}

private suspend fun inviteExists(code: String): Boolean = invites().document(code).get(Source.SERVER).await().exists()

/** Commits [writes] as one batch: all of them, or none. */
private suspend fun commit(writes: List<BatchWrite>) {
    val db = FirebaseFirestore.getInstance()
    val batch = db.batch()
    for (write in writes) {
        val document = db.document(write.path)
        when (write) {
            is BatchWrite.Set -> batch.set(document, write.fields.mapValues { firestoreValue(it.value) })
            is BatchWrite.Update -> batch.update(document, write.fields.mapValues { firestoreValue(it.value) })
            is BatchWrite.Delete -> batch.delete(document)
        }
    }
    batch.commit().await()
}

/**
 * Calls [onJoined] when the couple gets its second member. Remove the returned
 * registration to stop listening.
 */
fun listenForPartner(coupleId: String, onJoined: () -> Unit): ListenerRegistration =
    couples().document(coupleId).addSnapshotListener { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Stopped listening to couple $coupleId", error)
            return@addSnapshotListener
        }
        if (snapshot != null && snapshot.exists() && toCouple(snapshot)?.isComplete == true) onJoined()
    }

private suspend fun myCouples(uid: String): List<Couple> =
    couples().whereArrayContains("memberUids", uid).get().await().documents.mapNotNull(::toCouple)

private fun toCouple(doc: DocumentSnapshot): Couple? = doc.data?.let { coupleFrom(doc.id, it) }

/**
 * The couple stored as [data] under [id]; null without its members. The email
 * invitation's fields of a couple stored before (`inviterEmail`,
 * `invitedEmail`, `inviterBirthday`) are not read (answer 75 A, U2.1).
 */
internal fun coupleFrom(id: String, data: Map<String, Any?>): Couple? {
    val members = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: return null
    return Couple(
        id = id,
        memberUids = members,
        createdBy = data["createdBy"] as? String ?: "",
        dates = coupleDatesFrom(data["birthdays"], data["anniversaries"], data["anniversaryNames"], data["personalDays"]),
        inviteCode = data["inviteCode"] as? String,
        memberEmails = (data["memberEmails"] as? Map<*, *>).orEmpty().entries
            .mapNotNull { (uid, email) -> (uid as? String)?.let { key -> (email as? String)?.let { key to it } } }
            .toMap(),
    )
}

/**
 * The couple's dates from its stored `birthdays` (uid → "--MM-DD") and
 * `anniversaries` (a list of "--MM-DD"): an entry that is not a real day of
 * the year (--02-30, --04-31) or not text is left out; 29 February is a day.
 * The anniversaries read distinct and ascending, at most [MAX_ANNIVERSARIES].
 * Their `anniversaryNames` ("--MM-DD" → name) keep only the names of those
 * dates that read as the rules store them. Each member's `personalDays` (uid →
 * a list of ids) keeps the ids this version knows, distinct and in
 * [PersonalDay]'s order; an entry that is not a list, or keeps none, is left out.
 */
internal fun coupleDatesFrom(
    birthdays: Any?,
    anniversaries: Any?,
    anniversaryNames: Any? = null,
    personalDays: Any? = null,
): CoupleDates {
    val days = (anniversaries as? List<*>).orEmpty()
        .mapNotNull(::monthDayOf)
        .distinct()
        .sorted()
        .take(MAX_ANNIVERSARIES)
    return CoupleDates(
        birthdays = (birthdays as? Map<*, *>).orEmpty().entries
            .mapNotNull { (uid, day) -> (uid as? String)?.let { key -> monthDayOf(day)?.let { key to it } } }
            .toMap(),
        anniversaries = days,
        anniversaryNames = (anniversaryNames as? Map<*, *>).orEmpty().entries
            .mapNotNull { (day, name) -> monthDayOf(day)?.takeIf { it in days }?.let { key -> (name as? String)?.let { key to it } } }
            .filter { (_, name) -> isRulesName(name) }
            .toMap(),
        personalDays = (personalDays as? Map<*, *>).orEmpty().entries
            .mapNotNull { (uid, ids) -> (uid as? String)?.let { key -> personalDaysOf(ids)?.let { key to it } } }
            .toMap(),
    )
}

/** A stored list of personal day ids: the known ones, distinct, in [PersonalDay]'s order; null for no list or none known. */
private fun personalDaysOf(value: Any?): List<PersonalDay>? =
    (value as? List<*>)?.mapNotNull { id -> (id as? String)?.let(PersonalDay::fromId) }
        ?.distinct()
        ?.sorted()
        ?.takeIf { it.isNotEmpty() }

/** "--MM-DD" ([MonthDay.toString]) as a day of the year; null for anything else. */
private fun monthDayOf(value: Any?): MonthDay? = (value as? String)?.let { text ->
    try {
        MonthDay.parse(text)
    } catch (e: DateTimeParseException) {
        null
    }
}
