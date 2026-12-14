package com.calendariosorpresas.app.calendar

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * One look at the user's calendars. [fromCache] marks a snapshot the server has
 * not confirmed: the phone's cache holds only what it read before, so it may
 * miss a calendar (the partner's, created since). [unconfirmed] holds the ids of
 * the calendars with a write of this phone the server has not acknowledged yet:
 * one just created may not be on the server at all.
 */
data class CalendarsUpdate(
    val calendars: UserCalendars,
    val fromCache: Boolean,
    val unconfirmed: Set<String> = emptySet(),
)

/**
 * What the screen does with an update.
 *
 * On a cold start Firestore waits for Google Play services before it can reach
 * the server, and after 10 seconds a plain `get()` answers from the cache as if
 * it were complete. A listener answers from the cache at once and again when
 * the server confirms, so the screen shows the cache right away, marked as
 * provisional, and the complete set when it comes. [mayWrite]: creating the
 * missing calendars and repairing missing days decide from what is absent, so
 * they wait for the server's word.
 */
enum class LoadVerdict(val mayWrite: Boolean) {
    /** Nothing in the cache: "no calendars" would be a guess, so keep loading. */
    KEEP_LOADING(mayWrite = false),

    /** Calendars from the cache: shown, with a hint that it is still updating. */
    PROVISIONAL(mayWrite = false),

    /** The server's answer, whatever it holds. */
    COMPLETE(mayWrite = true),
}

fun loadVerdict(calendarsFound: Boolean, fromCache: Boolean): LoadVerdict = when {
    !fromCache -> LoadVerdict.COMPLETE
    calendarsFound -> LoadVerdict.PROVISIONAL
    else -> LoadVerdict.KEEP_LOADING
}

/**
 * Whether the days of [calendarId] come from the server: only on the server's
 * word, and never while the calendar is in [unconfirmed]. The rules read the
 * calendar on the server to let its days be read, so the days of a calendar this
 * phone is still creating would be refused, and the first load would fail. Its
 * days come from the cache until the server acknowledges it; the listener then
 * sends the update again without it.
 */
fun readsServerDays(verdict: LoadVerdict, calendarId: String, unconfirmed: Set<String>): Boolean =
    verdict.mayWrite && calendarId !in unconfirmed

/**
 * The calendars [uid] belongs to, split by role: first from the cache, then
 * each time the server confirms or something changes (the partner creates a
 * calendar, or this phone does). Repeats of the same update are dropped.
 *
 * The flow fails with [com.google.firebase.firestore.FirebaseFirestoreException]
 * when the listener does (for example, the rules refuse it).
 */
fun userCalendarUpdates(uid: String): Flow<CalendarsUpdate> = callbackFlow {
    val registration = FirebaseFirestore.getInstance().collection("calendars")
        .whereArrayContains("memberUids", uid)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val calendars = splitByRole(uid, snapshot.documents.mapNotNull(::toCalendar))
                val unconfirmed = snapshot.documents.filter { it.metadata.hasPendingWrites() }.mapTo(mutableSetOf()) { it.id }
                trySend(CalendarsUpdate(calendars, snapshot.metadata.isFromCache, unconfirmed))
            }
        }
    awaitClose { registration.remove() }
}.distinctUntilChanged()
