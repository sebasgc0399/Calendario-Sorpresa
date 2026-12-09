package com.calendariosorpresas.app.calendar

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Instant

data class Calendar(
    val id: String,
    val title: String,
    val occasion: String,
    val builderUid: String,
    val recipientUid: String,
)

data class CalendarDay(
    val id: String,
    val number: Int,
    val unlockAt: Instant,
)

data class LoadedCalendar(
    val calendar: Calendar,
    val days: List<CalendarDay>,
)

/**
 * Loads the first calendar the user belongs to, with its days in order, or
 * null when there is none. The skeleton shows a single calendar; showing both
 * calendars of each user belongs to front A.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadFirstCalendar(uid: String): LoadedCalendar? {
    val db = FirebaseFirestore.getInstance()
    val first = db.collection("calendars")
        .whereArrayContains("memberUids", uid)
        .get()
        .await()
        .documents
        .firstOrNull()
        ?: return null

    val calendar = Calendar(
        id = first.id,
        title = first.getString("title").orEmpty(),
        occasion = first.getString("occasion").orEmpty(),
        builderUid = first.getString("builderUid").orEmpty(),
        recipientUid = first.getString("recipientUid").orEmpty(),
    )

    val days = db.collection("calendars").document(first.id).collection("days")
        .orderBy("number")
        .get()
        .await()
        .documents
        .mapNotNull { day ->
            val number = day.getLong("number") ?: return@mapNotNull null
            val unlockAt = day.getTimestamp("unlockAt") ?: return@mapNotNull null
            CalendarDay(id = day.id, number = number.toInt(), unlockAt = unlockAt.toInstant())
        }

    return LoadedCalendar(calendar, days)
}
