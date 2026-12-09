package com.calendariosorpresas.app.surprises

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

data class Surprise(
    val type: String,
    val title: String,
    val body: String,
)

sealed interface SurpriseResult {
    data class Ready(val surprise: Surprise) : SurpriseResult

    /** The rules refused the read: the day has not opened yet on the server clock. */
    data object Locked : SurpriseResult
}

/**
 * Reads the surprise behind a day. The server decides whether the day is
 * open: a read before its `unlockAt` is rejected by `firestore.rules`, even
 * if the phone's clock says otherwise.
 *
 * Throws [FirebaseFirestoreException] for any other Firestore failure, and
 * [NoSuchElementException] when the day has no surprise stored.
 */
suspend fun fetchSurprise(calendarId: String, dayId: String): SurpriseResult {
    val snapshot = try {
        FirebaseFirestore.getInstance()
            .collection("calendars").document(calendarId)
            .collection("surprises").document(dayId)
            .get()
            .await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return SurpriseResult.Locked
        throw e
    }
    if (!snapshot.exists()) throw NoSuchElementException("Surprise $calendarId/$dayId not found")
    return SurpriseResult.Ready(
        Surprise(
            type = snapshot.getString("type").orEmpty(),
            title = snapshot.getString("title").orEmpty(),
            body = snapshot.getString("body").orEmpty(),
        ),
    )
}
