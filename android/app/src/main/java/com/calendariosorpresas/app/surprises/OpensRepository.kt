package com.calendariosorpresas.app.surprises

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * The recipient's "seen" mark of a day. The reaction it used to hold gave way
 * to the day's conversation (`DayConversation`); an older document may still
 * have one, which the app no longer reads.
 */
data class DayOpen(
    /** Null while the server timestamp of a fresh mark is still pending. */
    val seenAt: Instant?,
)

private fun opensRef(calendarId: String, dayId: String): DocumentReference =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId)
        .collection("opens").document(dayId)

private fun DocumentSnapshot.toDayOpen(): DayOpen = DayOpen(seenAt = getTimestamp("seenAt")?.toInstant())

/**
 * Reads the "seen" mark of a day, or null when the recipient has not opened
 * it yet. Throws [com.google.firebase.firestore.FirebaseFirestoreException].
 */
suspend fun fetchOpen(calendarId: String, dayId: String): DayOpen? {
    val snapshot = opensRef(calendarId, dayId).get().await()
    return if (snapshot.exists()) snapshot.toDayOpen() else null
}

/**
 * Marks a day as seen by the recipient, once: `seenAt` is the server time of
 * the first opening, and the rules refuse to change it. Returns the stored
 * mark.
 *
 * It runs as a transaction, which reads from the server and retries when the
 * document changes before the commit: a second phone that marks the day at
 * the same time makes this one return that mark, and a stale cached read can
 * never turn the create into an overwrite. Should the rules still refuse the
 * write (they see an existing mark as an update), the stored mark is read
 * again and returned.
 *
 * Throws [FirebaseFirestoreException], also without a connection
 * (transactions need the server).
 */
suspend fun markSeen(calendarId: String, dayId: String): DayOpen {
    val ref = opensRef(calendarId, dayId)
    return try {
        FirebaseFirestore.getInstance().runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            if (snapshot.exists()) {
                snapshot.toDayOpen()
            } else {
                transaction.set(ref, mapOf("seenAt" to FieldValue.serverTimestamp()))
                DayOpen(seenAt = null)
            }
        }.await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
        val stored = ref.get(Source.SERVER).await()
        if (!stored.exists()) throw e
        stored.toDayOpen()
    }
}
