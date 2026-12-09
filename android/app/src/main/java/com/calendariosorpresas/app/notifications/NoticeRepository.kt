package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.Calendar
import com.calendariosorpresas.app.calendar.loadMonth
import com.calendariosorpresas.app.calendar.loadUserCalendars
import com.calendariosorpresas.app.calendar.month
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.ZoneId

/**
 * The ids of the days of [calendarId] that already hold a surprise. Only the
 * builder may read them all: the rules let the recipient read a surprise only
 * once its day has opened.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadFilledDayIds(calendarId: String): Set<String> =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId).collection("surprises")
        .get()
        .await()
        .documents
        .map { it.id }
        .toSet()

/**
 * How many days of the builder's [calendar] open after [now] and still have
 * no surprise.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun emptyDaysAhead(calendar: Calendar, now: Instant): Int = coroutineScope {
    val filled = async { loadFilledDayIds(calendar.id) }
    val days = loadMonth(calendar)
    days.count { it.unlockAt.isAfter(now) && it.id !in filled.await() }
}

/**
 * Every local notice ahead for [uid], in time order: the notices of the days
 * that open in the calendars they open, and the evening reminders and
 * heads-ups ([fillReminders]), in [zone], of the calendars they build that
 * still have empty days ahead.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadNotices(uid: String, now: Instant, zone: ZoneId): List<Notice> = coroutineScope {
    val calendars = loadUserCalendars(uid)
    // A month that has ended has no days ahead: skip its Firestore reads.
    val waiting = calendars.opening.filterNot { it.endedBefore(now) }.map { calendar ->
        async { surpriseNotices(calendar, loadMonth(calendar), now) }
    }
    val reminders = calendars.building.map { calendar ->
        async {
            // Without evenings ahead there is nothing to check in Firestore.
            val evenings = fillReminders(calendar, now, zone)
            if (evenings.isNotEmpty() && emptyDaysAhead(calendar, now) > 0) evenings else emptyList()
        }
    }
    (waiting + reminders).awaitAll().flatten().sortedBy { it.at }
}

/** Whether the calendar's month ended before the day [now] falls on, in its zone. */
private fun Calendar.endedBefore(now: Instant): Boolean =
    month().atEndOfMonth().isBefore(now.atZone(timeZone).toLocalDate())
