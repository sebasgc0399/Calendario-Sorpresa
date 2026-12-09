package com.calendariosorpresas.app.couple

import android.util.Log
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
 * [inviterBirthday] is the birthday the creator picked as theirs; the one who
 * joins has the other one. It decides who builds each birthday calendar.
 */
data class Couple(
    val id: String,
    val memberUids: List<String>,
    val createdBy: String,
    val inviterEmail: String,
    val invitedEmail: String,
    val inviterBirthday: MonthDay?,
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
 * inviter's birthday.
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
            "inviterBirthday" to myBirthday.toString(),
            "createdAt" to FieldValue.serverTimestamp(),
        ),
    ).await()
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

private fun toCouple(doc: DocumentSnapshot): Couple? {
    val members = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: return null
    return Couple(
        id = doc.id,
        memberUids = members,
        createdBy = doc.getString("createdBy").orEmpty(),
        inviterEmail = doc.getString("inviterEmail").orEmpty(),
        invitedEmail = doc.getString("invitedEmail").orEmpty(),
        inviterBirthday = doc.getString("inviterBirthday")?.let(::parseMonthDay),
    )
}

private fun parseMonthDay(text: String): MonthDay? = try {
    MonthDay.parse(text)
} catch (e: DateTimeParseException) {
    Log.w(TAG, "Unreadable birthday $text", e)
    null
}
