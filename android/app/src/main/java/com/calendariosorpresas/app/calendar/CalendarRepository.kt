package com.calendariosorpresas.app.calendar

import android.util.Log
import com.calendariosorpresas.app.couple.loadPairedCouple
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.storedSurprise
import com.calendariosorpresas.app.surprises.surpriseRef
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
 * [createdAt]: when the calendar was made, as the app wrote it; null while that
 * write is pending or on a calendar without it. Only what the grid shows reads
 * it, since its builder may rewrite it: the server trusts its own creation time.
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
    val createdAt: Instant? = null,
)

/**
 * One day of the month grid. [id] is the two-digit day number, "01" to "31".
 * [emptyAt]: set when the day was left empty for good, at the cost of an X to
 * its builder (answer 29); null for every other day. [grace]: it was left
 * empty in a grace month, so it cost no X (see [StoredDay.grace]).
 * [beforeCalendar]: it opened before its calendar was made, in a calendar made
 * in the middle of its month, so it could never hold a surprise (the rules'
 * mayFillDay) and the midnight job never judges it (emptyDays' isDue).
 */
data class CalendarDay(
    val id: String,
    val number: Int,
    val date: LocalDate,
    val unlockAt: Instant,
    val emptyAt: Instant? = null,
    val grace: Boolean = false,
    val beforeCalendar: Boolean = false,
) {
    /** The day cost its builder an X: left empty for good outside a grace month. */
    val costAnX: Boolean get() = emptyAt != null && !grace

    /** Left empty for good: by the midnight job ([emptyAt]), or by opening before its calendar existed. */
    val leftEmpty: Boolean get() = emptyAt != null || beforeCalendar
}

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
suspend fun loadUserCalendars(uid: String): UserCalendars =
    splitByRole(
        uid,
        FirebaseFirestore.getInstance().collection("calendars")
            .whereArrayContains("memberUids", uid)
            .get()
            .await()
            .documents
            .mapNotNull(::toCalendar),
    )

/** [calendars] of [uid], split into the ones they build and the ones they open. */
internal fun splitByRole(uid: String, calendars: List<Calendar>): UserCalendars {
    val (building, opening) = calendars.partition { it.builderUid == uid }
    return UserCalendars(building = building, opening = opening)
}

/**
 * The day documents of [calendar], by day number. [source] [Source.CACHE]
 * answers at once from the phone, without waiting for the network.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails.
 */
suspend fun loadStoredDays(calendar: Calendar, source: Source = Source.DEFAULT): Map<Int, StoredDay> =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendar.id).collection("days")
        .get(source)
        .await()
        .documents
        .mapNotNull { day ->
            val number = day.getLong("number")?.toInt() ?: return@mapNotNull null
            val unlockAt = day.getTimestamp("unlockAt")?.toInstant() ?: return@mapNotNull null
            number to storedDay(
                id = day.id,
                unlockAt = unlockAt,
                emptyAt = day.getTimestamp("emptyAt")?.toInstant(),
                grace = day.get("grace"),
            )
        }
        .toMap()

/**
 * A day document's fields as the grid reads them. [grace] is the raw `grace`
 * field: only `true` marks a grace month's day; absent, it reads as false. It is
 * compared, not read as a Boolean, so a stray value cannot throw and fail the month.
 */
internal fun storedDay(id: String, unlockAt: Instant, emptyAt: Instant?, grace: Any?): StoredDay =
    StoredDay(id = id, unlockAt = unlockAt, emptyAt = emptyAt, grace = grace == true)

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
 * A day's surprise as a grid shows it: the [type] the roulette drew (or the
 * builder picked), and whether it is [filled], by the app's own rule for a
 * complete surprise ([Surprise.isFilled]: a photo, a file for video and audio, a
 * body for the rest), the one the builder's day uses to trade the editor for
 * the surprise as sent. The builder's grid reads it as «Sorteado» or «Lleno»;
 * a day with no [DayFill] is «Por llenar».
 */
data class DayFill(val type: SurpriseType, val filled: Boolean)

/** A day's fill state from its stored surprise [data], null when there is none or its type is unknown. */
internal fun dayFill(data: Map<String, Any?>?): DayFill? {
    val surprise = storedSurprise(data ?: return null)
    val type = surprise.type ?: return null
    return DayFill(type, surprise.isFilled)
}

/** How many surprises [loadDayFills] reads at once. */
private const val DAY_FILL_READS = 6

/**
 * The surprise behind each of [dayIds] in [calendarId], read from
 * `calendars/{calendarId}/surprises/{dayId}` and parsed as the app stores it
 * ([storedSurprise]): its type and whether it is filled ([DayFill]). The album's
 * month shows the type under each day and counts it in «Lo que guardó …»; the
 * calendar shows the type on the days already seen, and the builder's grid the
 * fill state. Read only: it writes nothing, marks nothing seen and downloads no file.
 *
 * Pass only days that can hold a surprise: a day the midnight job left empty
 * ([CalendarDay.emptyAt]) has none, so leave it out.
 *
 * Who may read which day is `firestore.rules`' call (`surprises/{dayId}`): the
 * builder reads every day; the recipient reads a day only once its surprise
 * exists and its `unlockAt` has passed on the server's clock, and, while they owe
 * their partner, only a day they have opened (`opens/{dayId}`). A day with no
 * surprise, with a type the app does not know, or whose read fails or is denied
 * is absent from the map: a missing day never fails the caller, and the map
 * cannot tell a failed read from a day with no surprise ([loadDayFillReading] can).
 *
 * The reads run concurrently, at most [DAY_FILL_READS] at a time. Never throws,
 * except [kotlinx.coroutines.CancellationException] when the caller is cancelled.
 */
suspend fun loadDayFills(calendarId: String, dayIds: Collection<String>): Map<String, DayFill> =
    loadDayFillReading(calendarId, dayIds).fills

/**
 * What [loadDayFills] read: each day's [fills], and whether every read went
 * through ([complete]). A reading is partial when a read failed or was denied:
 * offline, or a member who owes their partner, who may read only the days they
 * opened. A day with no surprise, or one whose type the app does not know, still
 * leaves it complete. A count over the whole month needs a complete reading.
 */
data class DayFillReading(val fills: Map<String, DayFill>, val complete: Boolean)

/** [loadDayFills], also saying whether the reading is [DayFillReading.complete]. */
suspend fun loadDayFillReading(calendarId: String, dayIds: Collection<String>): DayFillReading =
    readDayFills(
        dayIds,
        maxConcurrent = DAY_FILL_READS,
        onFailure = { dayId, e ->
            if ((e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Log.d("CalendarRepository", "The surprise of day $dayId of $calendarId is not readable")
            } else {
                Log.w("CalendarRepository", "Could not read the surprise of day $dayId of $calendarId", e)
            }
        },
    ) { dayId -> surpriseRef(calendarId, dayId).get().await().data }

/**
 * [loadDayFills]' rule, apart from Firestore: [readSurprise] returns a day's raw
 * stored surprise (null when there is none), at most [maxConcurrent] at a time; a
 * read that throws goes to [onFailure], leaves its day out and makes the reading
 * partial; a surprise [dayFill] gives no state only leaves its day out.
 */
internal suspend fun readDayFills(
    dayIds: Collection<String>,
    maxConcurrent: Int,
    onFailure: (dayId: String, error: Exception) -> Unit,
    readSurprise: suspend (dayId: String) -> Map<String, Any?>?,
): DayFillReading = coroutineScope {
    val permits = Semaphore(maxConcurrent)
    // Each day's fill, null when it has none; the whole entry is null when its read failed.
    val reads = dayIds.distinct()
        .map { dayId ->
            async {
                val data = try {
                    permits.withPermit { readSurprise(dayId) }
                } catch (e: Exception) {
                    // Only the caller's cancellation goes up; any other failure, a cancelled
                    // Firestore task included, leaves this one day out.
                    currentCoroutineContext().ensureActive()
                    onFailure(dayId, e)
                    return@async null
                }
                dayId to dayFill(data)
            }
        }
        .awaitAll()
    DayFillReading(
        fills = reads.mapNotNull { read -> read?.second?.let { read.first to it } }.toMap(),
        complete = reads.none { it == null },
    )
}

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
 * For each role in [calendars], the calendar to show now (see [currentAt]) with
 * its whole month. A role without calendars is absent from the map.
 *
 * [verdict] says where [calendars] came from (see [loadVerdict]). Until the
 * server has confirmed them, the days come from the cache alone, so this never
 * waits for the network; a day the cache lacks shows with its cosmetic opening
 * time. Only with the server's word does it read the days from the server and
 * write the day documents missing from the calendar the user builds (a
 * creation cut short): a write never fails the load, it is logged. A calendar
 * in [unconfirmed] keeps reading the cache (see [readsServerDays]).
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when the
 * server's days fail to load.
 */
suspend fun loadShownCalendars(
    calendars: UserCalendars,
    now: Instant,
    verdict: LoadVerdict,
    unconfirmed: Set<String> = emptySet(),
): Map<Role, LoadedCalendar> = coroutineScope {
    Role.entries
        .mapNotNull { role -> calendars.of(role).currentAt(now)?.let { role to it } }
        .map { (role, calendar) ->
            async {
                val stored = if (readsServerDays(verdict, calendar.id, unconfirmed)) {
                    loadStoredDays(calendar).also { if (role == Role.BUILDER) writeMissingDays(calendar, it) }
                } else {
                    cachedDays(calendar)
                }
                role to LoadedCalendar(calendar, monthDays(calendar, stored))
            }
        }
        .awaitAll()
        .toMap()
}

private suspend fun cachedDays(calendar: Calendar): Map<Int, StoredDay> = try {
    loadStoredDays(calendar, Source.CACHE)
} catch (e: FirebaseFirestoreException) {
    Log.w("CalendarRepository", "No cached days for ${calendar.id}", e)
    emptyMap()
}

/**
 * Once the user is paired, creates the calendars they build that do not exist
 * yet ([building] must be the server's complete list: anything missing from it
 * is created). A failure is logged, never thrown: the screen shows each new
 * calendar through its listener as it is written.
 */
suspend fun createOwnCalendars(uid: String, building: List<Calendar>, now: Instant): List<Calendar> =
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

/**
 * The calendar stored in [doc], or null when it has none to show: no target date,
 * or a scratch calendar (`scratch: true`), one `npm run check:lock` writes and
 * deletes, which the app never shows nor counts as one of the user's calendars.
 */
internal fun toCalendar(doc: DocumentSnapshot): Calendar? {
    // The mark is compared, not read as a Boolean, so a stray value cannot throw.
    if (doc.get("scratch") == true) return null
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
        // A field of another type reads as none rather than throwing.
        createdAt = runCatching { doc.getTimestamp("createdAt") }.getOrNull()?.toInstant(),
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
