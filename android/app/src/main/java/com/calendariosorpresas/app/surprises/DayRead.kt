package com.calendariosorpresas.app.surprises

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * One read per day, shared by everything that shows it (U1.1-U1.5; abrir-dia
 * §4, "The read"). It starts at the touch-down on the day's cell (W0), runs
 * on if the tap is cancelled so an open in the next 30 s finds it, and is joined by the
 * day's screen instead of a second read. The waiting sheet hands over the
 * surprise it already read. A revisit shows what was read before at once and
 * refreshes it from the server behind it. The surprise, the empty mark and the
 * seen mark are read together, not one after another.
 */

/** Which day's read: the same day for its builder and for its recipient are two reads. */
internal data class DayReadKey(val calendarId: String, val dayId: String, val isBuilder: Boolean)

/** The recipient's seen mark as the builder reads it: read ([open] null: not seen yet), or not readable. */
internal sealed interface SeenState {
    data object Error : SeenState
    data class Loaded(val open: DayOpen?) : SeenState
}

/** Whether the seen mark was read and is there. */
internal val SeenState.isSeen: Boolean
    get() = (this as? SeenState.Loaded)?.open != null

/**
 * What one day's read found: its [surprise], the server's empty [mark] (null:
 * none, or not readable) and the recipient's [seen] mark. [markUnread]: the
 * role's day needed the empty mark and it couldn't be read, so the day's own
 * screen can't tell what the day is ([recipientState], [builderState] say it
 * could not be opened), while the album, which never needed it, shows the
 * day as read.
 */
internal data class DayContent(
    val surprise: SurpriseResult,
    val mark: EmptyMark?,
    val seen: SeenState,
    val markUnread: Boolean = false,
)

/**
 * The day's content from its three reads, for the builder ([isBuilder]) or
 * the recipient; null when the [surprise] itself failed. The empty [mark] is
 * needed by the recipient for a day with nothing filled to show, and by the
 * builder unless the day is filled and seen: only then is it final whatever
 * its midnight did; a needed mark that can't be read is
 * [DayContent.markUnread]. A [seen] mark that can't be read is the builder's
 * [SeenState.Error], never a failure. The rules always let the builder read,
 * so a denial ([SurpriseResult.Locked]) is a failure for them.
 */
internal fun dayContentOf(
    isBuilder: Boolean,
    surprise: SurpriseResult,
    mark: Result<EmptyMark?>,
    seen: Result<DayOpen?>,
): DayContent? {
    if (isBuilder && surprise == SurpriseResult.Locked) return null
    val seenState = seen.fold(onSuccess = { SeenState.Loaded(it) }, onFailure = { SeenState.Error })
    val filled = (surprise as? SurpriseResult.Ready)?.surprise?.isFilled == true
    val needsMark = if (isBuilder) !(filled && seenState.isSeen) else !filled
    return DayContent(surprise, mark.getOrNull(), seenState, markUnread = needsMark && mark.isFailure)
}

/**
 * How long a result no open has shown yet (a cancelled tap's) is kept, from
 * the end of its read. Past it, the day may have changed on the server (the
 * builder filled it, the recipient saw it), so it is dropped, not shown.
 */
internal const val UNCLAIMED_KEEP_MS = 30_000L

/** Whether a result read at [readAt], and shown by no open yet, is still served at [now]. */
internal fun keepsUnclaimed(readAt: Long, now: Long): Boolean = now - readAt < UNCLAIMED_KEEP_MS

/**
 * The day the waiting sheet found, as its recipient's read: the sheet read
 * its filled [surprise] and found no seen mark, and the midnight job never
 * marks a filled day empty, so nothing is left to read (U1.1).
 */
internal fun sheetContent(surprise: Surprise): DayContent =
    DayContent(SurpriseResult.Ready(surprise), mark = null, seen = SeenState.Loaded(null))

/** What a day's read shows: nothing yet, the value read, or a failure with nothing read before it. */
internal sealed interface DayReadState<out T> {
    data object Waiting : DayReadState<Nothing>
    data class Ready<T>(val value: T) : DayReadState<T>
    data object Failed : DayReadState<Nothing>
}

/**
 * One key's read, kept by [DayReads]. Its [state] is the last value read once
 * there is one (a refresh that fails keeps it), else waiting or failed.
 */
@Stable
internal class DayRead<T : Any> internal constructor(private val start: (DayRead<T>) -> Unit) {
    var state: DayReadState<T> by mutableStateOf(DayReadState.Waiting)
        private set

    internal var value: T? = null

    /** When [value]'s read ended, or the sheet handed it over. */
    internal var readAt = 0L
    internal var inFlight = false
    internal var failed = false
    internal var job: Job? = null
    internal var generation = 0

    /** Whether a day screen has shown it since it was read or handed over: the next open refreshes it. */
    internal var claimed = false

    /** «Reintentar»: the read starts again from nothing, and whatever the one it replaces answers is dropped. */
    fun restart() = start(this)

    internal fun publish() {
        state = value?.let { DayReadState.Ready(it) } ?: if (!inFlight && failed) DayReadState.Failed else DayReadState.Waiting
    }
}

/**
 * The days' reads by key, run in [scope] with [load] (null: the read failed).
 * One read per key is in flight at a time. [now] is the phone's clock in ms.
 *
 * - [prefetch], the touch-down (W0): starts the key's read, unless one is in
 *   flight or a result is waiting for its open (a cancelled tap's, O1c, for
 *   [UNCLAIMED_KEEP_MS]; past it, the result is dropped and read again).
 * - [open], the day's screen: joins the read in flight, or takes the result
 *   waiting for it; a result already shown is shown again and refreshed from
 *   the server behind it (U1.3), and with nothing kept it reads.
 * - [handOver], the waiting sheet: the value it already read, for the open
 *   to take with no read of its own (U1.1).
 *
 * A failure is never kept: the next touch-down or open reads again. An
 * answer that isn't [complete] (a part the day needs couldn't be read) shows
 * only while nothing complete was read: it never replaces a complete one.
 */
internal class DayReads<K, T : Any>(
    private val scope: CoroutineScope,
    private val load: suspend (K) -> T?,
    private val complete: (T) -> Boolean = { true },
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private val reads = HashMap<K, DayRead<T>>()

    private fun readOf(key: K): DayRead<T> = reads.getOrPut(key) { DayRead { start(key, it, fresh = true) } }

    /** Whether the [read] holds a result no open has shown yet and still served, or one on its way. */
    private fun waitsForOpen(read: DayRead<T>) =
        read.inFlight || (read.value != null && !read.claimed && keepsUnclaimed(read.readAt, now()))

    fun prefetch(key: K) {
        val read = readOf(key)
        if (!waitsForOpen(read)) start(key, read)
    }

    fun open(key: K): DayRead<T> {
        val read = readOf(key)
        if (!waitsForOpen(read)) start(key, read)
        read.claimed = true
        return read
    }

    fun handOver(key: K, value: T) {
        val read = readOf(key)
        read.job?.cancel()
        read.generation++
        read.inFlight = false
        read.failed = false
        read.value = value
        read.readAt = now()
        read.claimed = false
        read.publish()
    }

    /** Drops [key]'s read: its next open reads from nothing (a builder's day changed on this phone). */
    fun forget(key: K) {
        reads.remove(key)?.job?.cancel()
    }

    /** Drops every read: another person signed in. */
    fun clear() {
        reads.values.forEach { it.job?.cancel() }
        reads.clear()
    }

    /**
     * Reads [key] again. Only a result an open already showed stays on screen
     * while it refreshes (U1.3); one no open showed in time, or one
     * «Reintentar» replaces ([fresh]), is dropped, so the day waits on its
     * skeleton instead of changing under the person.
     */
    private fun start(key: K, read: DayRead<T>, fresh: Boolean = false) {
        read.job?.cancel()
        val generation = ++read.generation
        if (fresh || !read.claimed) read.value = null
        read.inFlight = true
        read.failed = false
        read.claimed = false
        read.publish()
        read.job = scope.launch {
            val result = load(key)
            // A newer read, a hand-over or a forget took over: this answer is stale.
            if (generation != read.generation) return@launch
            read.inFlight = false
            when {
                result == null -> read.failed = true
                complete(result) || read.value?.let(complete) != true -> {
                    read.value = result
                    read.readAt = now()
                }
                // An incomplete answer never replaces a complete one: the day shows what it showed.
                else -> Unit
            }
            read.publish()
        }
    }
}

/**
 * The gate the recipient's messages pass (U1.5): `firestore.rules` take a
 * message only once the day's seen mark exists, while reading the
 * conversation needs none. So the conversation shows at once, and a send
 * waits for the mark ([mark], `markSeen`): the one in flight, or a new try
 * when it failed. A mark that went through is never written again.
 */
internal class SeenGate(private val mark: suspend () -> Unit) {
    private val lock = Mutex()
    private var passed = false

    /** Returns once the mark is stored; throws what the mark threw. */
    suspend fun pass() = lock.withLock {
        if (!passed) {
            mark()
            passed = true
        }
    }
}

private const val TAG = "DayRead"

/** [read], with a Firestore failure as a failed [Result] (logged as [what]). */
private suspend fun <T> firestoreResult(what: String, read: suspend () -> T): Result<T> =
    try {
        Result.success(read())
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "Could not read $what", e)
        Result.failure(e)
    }

/**
 * The day's three reads, together (U1.4, U1.5): the surprise, the server's
 * empty mark and the recipient's seen mark, made into [key]'s role's content
 * ([dayContentOf]); null when a read it needs failed.
 */
internal suspend fun readDay(key: DayReadKey): DayContent? = coroutineScope {
    val mark = async { firestoreResult("the empty mark of ${key.dayId}") { readEmptyMark(key.calendarId, key.dayId) } }
    val seen = async { firestoreResult("the seen mark of ${key.dayId}") { fetchOpen(key.calendarId, key.dayId) } }
    val surprise = firestoreResult("surprise ${key.dayId}") { fetchSurprise(key.calendarId, key.dayId) }
    surprise.getOrNull()?.let { dayContentOf(key.isBuilder, it, mark.await(), seen.await()) }
}

/**
 * This app process's day reads, for the person signed in: the calendar page
 * names them ([signedIn]) before any day shows, so another person's reads are
 * gone before theirs start. Run on the main thread, which every caller is on.
 */
internal object DayReadCache {
    private var person: String? = null

    // The clock counts the phone's sleep: a morning's cancelled tap is old by the afternoon.
    val reads: DayReads<DayReadKey, DayContent> = DayReads(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        load = ::readDay,
        complete = { !it.markUnread },
        now = SystemClock::elapsedRealtime,
    )

    /** The reads for [uid], forgetting any other person's. */
    fun signedIn(uid: String): DayReads<DayReadKey, DayContent> {
        if (uid != person) {
            reads.clear()
            person = uid
        }
        return reads
    }
}
