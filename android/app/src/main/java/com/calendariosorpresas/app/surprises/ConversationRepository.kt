package com.calendariosorpresas.app.surprises

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * The id of the recipient's first reply. `firestore.rules` gives it 100 to
 * 200 characters and lets the recipient write nothing else before it.
 */
const val FIRST_REPLY_ID = "firstReply"

/** One message of a day's conversation. */
data class DayMessage(
    val id: String,
    val authorUid: String,
    val text: String,
    /** The server time; for a message still on its way, the phone's estimate. */
    val sentAt: Instant?,
)

private fun messagesRef(calendarId: String, dayId: String): CollectionReference =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId)
        .collection("opens").document(dayId)
        .collection("messages")

private fun DocumentSnapshot.toDayMessage(): DayMessage? {
    val authorUid = getString("authorUid") ?: return null
    return DayMessage(
        id = id,
        authorUid = authorUid,
        text = getString("text").orEmpty(),
        sentAt = getTimestamp("sentAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toInstant(),
    )
}

/**
 * The conversation of a day, oldest first, updated as messages arrive. The
 * flow ends with a [com.google.firebase.firestore.FirebaseFirestoreException]
 * when the listener fails (for example, a rules denial).
 */
fun dayMessages(calendarId: String, dayId: String): Flow<List<DayMessage>> = callbackFlow {
    val registration = messagesRef(calendarId, dayId).addSnapshotListener { snapshot, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        val messages = snapshot?.documents.orEmpty().mapNotNull { it.toDayMessage() }
        // Sorted here rather than by the query, so a message still on its way
        // (its server time pending) takes its place by the estimate.
        trySend(messages.sortedBy { it.sentAt ?: Instant.MAX })
    }
    awaitClose { registration.remove() }
}

/**
 * Sends a message as [authorUid]. The recipient's first reply goes to
 * [FIRST_REPLY_ID]; any other message gets a new id. Throws
 * [com.google.firebase.firestore.FirebaseFirestoreException]: the rules refuse
 * it outside the day, before the recipient opened it, or with a wrong length.
 */
suspend fun sendMessage(calendarId: String, dayId: String, authorUid: String, text: String, isFirstReply: Boolean) {
    val messages = messagesRef(calendarId, dayId)
    val ref = if (isFirstReply) messages.document(FIRST_REPLY_ID) else messages.document()
    ref.set(mapOf("authorUid" to authorUid, "text" to text, "sentAt" to FieldValue.serverTimestamp())).await()
}
