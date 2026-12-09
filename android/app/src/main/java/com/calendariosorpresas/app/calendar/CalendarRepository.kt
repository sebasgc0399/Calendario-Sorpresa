package com.calendariosorpresas.app.calendar

import android.util.Log
import com.calendariosorpresas.app.couple.loadPairedCouple
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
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
 * The day documents of [calendar], by day number.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadStoredDays(calendar: Calendar): Map<Int, StoredDay> =
    FirebaseFirestore.getInstance()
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

/**
 * Loads the whole month of [calendar]: every day from 1 to 28-31, including the
 * days that have no day document yet (see [monthDays]). Front C's notices read
 * it; the screen loads [loadStoredDays] itself to repair missing days.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadMonth(calendar: Calendar): List<CalendarDay> = monthDays(calendar, loadStoredDays(calendar))

/**
 * The ids of the days of [calendarId] the recipient has seen: those with a seen
 * mark in `opens`. A member who owes their partner can still open only these.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadSeenDayIds(calendarId: String): Set<String> =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId).collection("opens")
        .get()
        .await()
        .documents
        .map { it.id }
        .toSet()

/**
 * For each role the user has, the calendar to show now (see [currentAt]) with
 * its whole month. A role without calendars is absent from the map.
 *
 * Once the user is paired, it first creates the calendars they build that do
 * not exist yet, and writes the day documents missing from the one they build
 * and see (a creation cut short). Those writes never block the load: a failure
 * is logged and the existing calendars still show.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * loading fails.
 */
suspend fun loadShownCalendars(uid: String, now: Instant): Map<Role, LoadedCalendar> = coroutineScope {
    val found = loadUserCalendars(uid)
    val calendars = found.copy(building = found.building + createOwnCalendars(uid, found.building, now))
    Role.entries
        .mapNotNull { role -> calendars.of(role).currentAt(now)?.let { role to it } }
        .map { (role, calendar) ->
            async {
                val stored = loadStoredDays(calendar)
                if (role == Role.BUILDER) writeMissingDays(calendar, stored)
                role to LoadedCalendar(calendar, monthDays(calendar, stored))
            }
        }
        .awaitAll()
        .toMap()
}

private suspend fun createOwnCalendars(uid: String, building: List<Calendar>, now: Instant): List<Calendar> =
    try {
        loadPairedCouple(uid)?.let { createMissingCalendars(uid, it, building, now) }.orEmpty()
    } catch (e: FirebaseFirestoreException) {
        Log.w("CalendarRepository", "Could not create the user's calendars", e)
        emptyList()
    }

private suspend fun writeMissingDays(calendar: Calendar, stored: Map<Int, StoredDay>) {
    val missing = monthOpenings(calendar.month(), calendar.timeZone)
        .filter { (date, _) -> date.dayOfMonth !in stored }
        .map { (date, opens) -> date.dayOfMonth to opens }
    if (missing.isEmpty()) return
    try {
        writeDays(calendar.id, missing)
    } catch (e: FirebaseFirestoreException) {
        Log.w("CalendarRepository", "Could not write the missing days of ${calendar.id}", e)
    }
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
