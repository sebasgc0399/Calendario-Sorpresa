package com.calendariosorpresas.app.calendar

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * A calendar as stored in `calendars/{id}`.
 *
 * [timeZone] is the zone whose midnights open the days. It comes from the
 * optional IANA id stored on the calendar and falls back to the phone's zone
 * when the field is missing or unknown. [palette] is the optional id of the
 * colors the builder picked; front C owns the palettes, this front only reads it.
 */
data class Calendar(
    val id: String,
    val title: String,
    val occasion: String,
    val builderUid: String,
    val recipientUid: String,
    val targetDate: Instant,
    val timeZone: ZoneId,
    val palette: String?,
)

/** One day of the month grid. [id] is the two-digit day number, "01" to "31". */
data class CalendarDay(
    val id: String,
    val number: Int,
    val date: LocalDate,
    val unlockAt: Instant,
)

data class LoadedCalendar(
    val calendar: Calendar,
    val days: List<CalendarDay>,
)

/** The two sides of a user: the calendars they build and the ones they open. */
enum class Role { BUILDER, RECIPIENT }

data class UserCalendars(
    val building: List<Calendar>,
    val opening: List<Calendar>,
) {
    fun of(role: Role): List<Calendar> = when (role) {
        Role.BUILDER -> building
        Role.RECIPIENT -> opening
    }
}

/**
 * Loads every calendar the user belongs to, split by role.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadUserCalendars(uid: String): UserCalendars {
    val calendars = FirebaseFirestore.getInstance().collection("calendars")
        .whereArrayContains("memberUids", uid)
        .get()
        .await()
        .documents
        .mapNotNull(::toCalendar)
    val (building, opening) = calendars.partition { it.builderUid == uid }
    return UserCalendars(building = building, opening = opening)
}

/**
 * Loads the whole month of [calendar]: every day from 1 to 28-31, including the
 * days that have no day document yet (see [monthDays]).
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadMonth(calendar: Calendar): List<CalendarDay> {
    val stored = FirebaseFirestore.getInstance()
        .collection("calendars").document(calendar.id).collection("days")
        .get()
        .await()
        .documents
        .mapNotNull { day ->
            val number = day.getLong("number")?.toInt() ?: return@mapNotNull null
            val unlockAt = day.getTimestamp("unlockAt")?.toInstant() ?: return@mapNotNull null
            number to StoredDay(id = day.id, unlockAt = unlockAt)
        }
        .toMap()
    return monthDays(calendar, stored)
}

/**
 * For each role the user has, the calendar to show now (see [currentAt]) with
 * its whole month. A role without calendars is absent from the map.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadShownCalendars(uid: String, now: Instant): Map<Role, LoadedCalendar> = coroutineScope {
    val calendars = loadUserCalendars(uid)
    Role.entries
        .mapNotNull { role -> calendars.of(role).currentAt(now)?.let { role to it } }
        .map { (role, calendar) -> async { role to LoadedCalendar(calendar, loadMonth(calendar)) } }
        .awaitAll()
        .toMap()
}

private fun toCalendar(doc: DocumentSnapshot): Calendar? {
    // Without a target date there is no month to draw.
    val targetDate = doc.getTimestamp("targetDate")?.toInstant() ?: run {
        Log.w("CalendarRepository", "Calendar ${doc.id} has no targetDate; skipped")
        return null
    }
    return Calendar(
        id = doc.id,
        title = doc.getString("title").orEmpty(),
        occasion = doc.getString("occasion").orEmpty(),
        builderUid = doc.getString("builderUid").orEmpty(),
        recipientUid = doc.getString("recipientUid").orEmpty(),
        targetDate = targetDate,
        timeZone = zoneOrSystem(doc.getString("timeZone")),
        palette = doc.getString("palette"),
    )
}

private fun zoneOrSystem(id: String?): ZoneId {
    if (id.isNullOrBlank()) return ZoneId.systemDefault()
    return try {
        ZoneId.of(id)
    } catch (e: DateTimeException) {
        Log.w("CalendarRepository", "Unknown time zone $id; using the phone's zone", e)
        ZoneId.systemDefault()
    }
}
