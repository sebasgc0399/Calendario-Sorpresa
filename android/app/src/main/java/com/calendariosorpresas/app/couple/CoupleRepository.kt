package com.calendariosorpresas.app.couple

import android.util.Log
import com.calendariosorpresas.app.calendar.CoupleDates
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import java.time.MonthDay
import java.time.format.DateTimeParseException

private const val TAG = "CoupleRepository"

/**
 * A pair of users, stored in `couples/{id}`. One user creates it with only
 * their uid and the partner's Google email; the partner joins by adding their
 * own uid. Calendars name their couple in `coupleId`, and the rules let a
 * builder create a calendar only for the other member of a complete couple.
 *
 * [dates]: each member's own birthday and the couple's anniversaries, which
 * decide who builds which month ([com.calendariosorpresas.app.calendar.plannedCalendars]).
 * [inviteCode]: the pending invitation's code, while nobody has joined.
 */
data class Couple(
    val id: String,
    val memberUids: List<String>,
    val createdBy: String,
    val dates: CoupleDates = CoupleDates.NONE,
    val inviteCode: String? = null,
    val inviterEmail: String = "",
    val invitedEmail: String = "",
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

    /** Someone invited this user's email; they join with one tap. */
    data class Invited(val invites: List<Couple>) : CoupleStatus

    data object Single : CoupleStatus
}

private fun couples(): CollectionReference = FirebaseFirestore.getInstance().collection("couples")

/**
 * The user's complete couple, or null when they are not paired yet.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadPairedCouple(uid: String): Couple? = myCouples(uid).firstOrNull { it.isComplete }

/**
 * Where [user] stands in pairing. An invitation to them comes before one of
 * their own that nobody accepted, so two people who invited each other end up
 * in a single couple.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadCoupleStatus(user: FirebaseUser): CoupleStatus {
    val mine = myCouples(user.uid)
    mine.firstOrNull { it.isComplete }?.let { return CoupleStatus.Paired(it) }
    val invites = invitesFor(user)
    if (invites.isNotEmpty()) return CoupleStatus.Invited(invites)
    mine.firstOrNull()?.let { return CoupleStatus.Waiting(it) }
    return CoupleStatus.Single
}

/**
 * Invites [partnerEmail], stored in lowercase, and records [myBirthday] as the
 * inviter's own birthday (U2.1: under their uid in `birthdays`).
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the write, and [IllegalStateException] when [user] has no email.
 */
suspend fun invitePartner(user: FirebaseUser, partnerEmail: String, myBirthday: MonthDay) {
    val myEmail = checkNotNull(user.email) { "A user without an email cannot invite" }
    couples().document().set(
        mapOf(
            "memberUids" to listOf(user.uid),
            "createdBy" to user.uid,
            "inviterEmail" to myEmail,
            "invitedEmail" to partnerEmail.trim().lowercase(),
            "birthdays" to mapOf(user.uid to myBirthday.toString()),
            "createdAt" to FieldValue.serverTimestamp(),
        ),
    ).await()
}

/** The most anniversaries a couple keeps (U2.6). */
const val MAX_ANNIVERSARIES = 2

/**
 * The «Tu cuenta» settings write (the contract's call sequence 6): any mix of
 * [uid]'s own pay account ([ledgerSettingsWrite]), their own birthday and the
 * couple's anniversaries, which either member edits (the last write wins), and
 * nothing else. A null leaves that field as it is; an empty [anniversaries]
 * clears them. Anniversaries are written distinct and ascending, as the rules
 * require.
 *
 * Throws [IllegalArgumentException] for more than [MAX_ANNIVERSARIES] distinct anniversaries.
 */
internal fun coupleSettingsWrite(
    uid: String,
    account: String? = null,
    birthday: MonthDay? = null,
    anniversaries: List<MonthDay>? = null,
): Map<String, Any> = buildMap {
    account?.let { putAll(ledgerSettingsWrite(uid, it)) }
    // Firebase Auth uids hold no dots, so "birthdays.<uid>" names one map entry.
    birthday?.let { put("birthdays.$uid", it.toString()) }
    anniversaries?.let { days ->
        val stored = days.distinct().sorted()
        require(stored.size <= MAX_ANNIVERSARIES) { "A couple keeps at most $MAX_ANNIVERSARIES anniversaries" }
        put("anniversaries", stored.map(MonthDay::toString))
    }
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
    anniversaries: List<MonthDay>? = null,
) {
    val write = coupleSettingsWrite(uid, account, birthday, anniversaries)
    if (write.isNotEmpty()) couples().document(coupleId).update(write).await()
}

/**
 * Joins [couple] by adding the user's uid, then withdraws the user's own
 * invitations that nobody accepted.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the join.
 */
suspend fun joinCouple(user: FirebaseUser, couple: Couple) {
    couples().document(couple.id).update("memberUids", FieldValue.arrayUnion(user.uid)).await()
    try {
        myCouples(user.uid)
            .filter { !it.isComplete && it.createdBy == user.uid }
            .forEach { cancelInvite(it) }
    } catch (e: FirebaseFirestoreException) {
        // The join already happened; a leftover invitation of their own is harmless.
        Log.w(TAG, "Could not withdraw the user's own invitations", e)
    }
}

/**
 * Withdraws an invitation nobody accepted yet.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * the delete.
 */
suspend fun cancelInvite(couple: Couple) {
    couples().document(couple.id).delete().await()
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

private suspend fun invitesFor(user: FirebaseUser): List<Couple> {
    val email = user.email?.lowercase() ?: return emptyList()
    val found = try {
        couples().whereEqualTo("invitedEmail", email).get().await().documents
    } catch (e: FirebaseFirestoreException) {
        // The rules refuse this query to an email that is not verified: nobody
        // can claim an invitation with it.
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return emptyList()
        throw e
    }
    return found.mapNotNull(::toCouple).filter { it.memberUids.size == 1 && user.uid !in it.memberUids }
}

private fun toCouple(doc: DocumentSnapshot): Couple? = doc.data?.let { coupleFrom(doc.id, it) }

/** The couple stored as [data] under [id]; null without its members. */
internal fun coupleFrom(id: String, data: Map<String, Any?>): Couple? {
    val members = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: return null
    return Couple(
        id = id,
        memberUids = members,
        createdBy = data["createdBy"] as? String ?: "",
        dates = coupleDatesFrom(data["birthdays"], data["anniversaries"]),
        inviteCode = data["inviteCode"] as? String,
        inviterEmail = data["inviterEmail"] as? String ?: "",
        invitedEmail = data["invitedEmail"] as? String ?: "",
    )
}

/**
 * The couple's dates from its stored `birthdays` (uid → "--MM-DD") and
 * `anniversaries` (a list of "--MM-DD"): an entry that is not a real day of
 * the year (--02-30, --04-31) or not text is left out; 29 February is a day.
 * The anniversaries read distinct and ascending, at most [MAX_ANNIVERSARIES].
 */
internal fun coupleDatesFrom(birthdays: Any?, anniversaries: Any?): CoupleDates = CoupleDates(
    birthdays = (birthdays as? Map<*, *>).orEmpty().entries
        .mapNotNull { (uid, day) -> (uid as? String)?.let { key -> monthDayOf(day)?.let { key to it } } }
        .toMap(),
    anniversaries = (anniversaries as? List<*>).orEmpty()
        .mapNotNull(::monthDayOf)
        .distinct()
        .sorted()
        .take(MAX_ANNIVERSARIES),
)

/** "--MM-DD" ([MonthDay.toString]) as a day of the year; null for anything else. */
private fun monthDayOf(value: Any?): MonthDay? = (value as? String)?.let { text ->
    try {
        MonthDay.parse(text)
    } catch (e: DateTimeParseException) {
        null
    }
}
