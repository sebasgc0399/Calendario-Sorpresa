package com.calendariosorpresas.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.calendariosorpresas.app.calendar.dayId
import com.calendariosorpresas.app.calendar.loadUserCalendars
import com.calendariosorpresas.app.calendar.month
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.fetchSurprise
import com.calendariosorpresas.app.surprises.ideas.dayIdeas
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

private const val TAG = "NoticeAlarmReceiver"

/**
 * A receiver has about 10 seconds; each Firestore check gets at most this
 * long, and the notice goes out with its neutral text after it.
 */
private const val CHECK_TIMEOUT_MS = 7_000L

/**
 * Posts a planned notice when its alarm goes off, then arms the next notices
 * of the saved plan. Not exported: only this app's alarms reach it.
 */
class NoticeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notice = noticeFrom(intent) ?: return
        val app = context.applicationContext
        val pending = goAsync()
        // An unexpected failure is logged instead of crashing the app in the background.
        val logFailure = CoroutineExceptionHandler { _, e -> Log.e(TAG, "Could not deliver ${notice.key}", e) }
        // Main thread, like the app's own rescheduling, so the two never
        // touch the saved plan at the same time.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + logFailure).launch {
            try {
                deliver(app, notice)
            } finally {
                // Whatever happened above, the next notices stay armed.
                try {
                    armSavedNotices(app)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

/**
 * Posts [notice] if the user who planned it is still signed in; a reminder
 * only while days ahead are empty. With none left, the calendar's remaining
 * reminders are dropped instead. The evening reminder also shows the rescue's
 * stored idea, when there is one ([rescueIdeaFor]).
 */
private suspend fun deliver(context: Context, notice: Notice) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null || uid != plannedUid(context)) return
    when (notice.kind) {
        NoticeKind.SURPRISE_WAITING -> postSurpriseNotice(context, notice, surpriseReady(notice))
        NoticeKind.FILL_REMINDER, NoticeKind.FILL_HEADS_UP -> deliverFillReminder(
            count = { countEmptyDays(uid, notice.calendarId) },
            rescue = { rescueIdeaFor(uid, notice) },
            post = { emptyDays, idea -> postFillReminder(context, notice, emptyDays, idea) },
            drop = { dropFillReminders(context, notice.calendarId) },
        )
    }
}

/**
 * A reminder's or heads-up's delivery: [post]s it with the [count] of empty
 * days and the [rescue]'s idea, or, with no empty day left, [drop]s the
 * calendar's reminders instead and cancels the rescue. The two start together,
 * each within CHECK_TIMEOUT_MS, so the idea's read never takes the reminder
 * past the count's own limit.
 */
internal suspend fun deliverFillReminder(
    count: suspend () -> Int?,
    rescue: suspend () -> RescueIdea?,
    post: (emptyDays: Int?, idea: RescueIdea?) -> Unit,
    drop: () -> Unit,
) = coroutineScope {
    val idea = async { rescue() }
    val emptyDays = count()
    if (emptyDays == 0) {
        idea.cancel()
        drop()
    } else {
        post(emptyDays, idea.await())
    }
}

/**
 * The rescue before midnight (AI point 2) for the evening reminder [notice]:
 * one idea the server already stored for the empty day that opens at the
 * coming midnight. A read of what is stored, never a call to the AI. Null for
 * a heads-up (weeks before the month, its midnight opens no day), and when the
 * read fails, is denied (the rules for the ideas not deployed yet) or does not
 * answer within [CHECK_TIMEOUT_MS].
 */
private suspend fun rescueIdeaFor(uid: String, notice: Notice): RescueIdea? {
    if (notice.kind != NoticeKind.FILL_REMINDER) return null
    val now = Instant.now()
    return rescueWithin(CHECK_TIMEOUT_MS, onFailure = { Log.w(TAG, "Could not read the rescue idea of ${notice.key}", it) }) {
        val calendar = loadUserCalendars(uid).building.firstOrNull { it.id == notice.calendarId }
        val number = calendar?.let { rescueDayNumber(it.month(), it.timeZone, now) }
        if (number == null) {
            null
        } else {
            val day = dayId(number)
            readRescueIdea(number, { fetchSurprise(notice.calendarId, day) }, { dayIdeas(notice.calendarId, day) })
        }
    }
}

/**
 * Whether the recipient can read the opened day's surprise now. False when
 * the rules deny it (a day still locked on the server clock, or a day with
 * no surprise), when Firestore fails, or after [CHECK_TIMEOUT_MS].
 */
private suspend fun surpriseReady(notice: Notice): Boolean {
    val number = notice.dayNumber ?: return false
    return try {
        withTimeoutOrNull(CHECK_TIMEOUT_MS) { fetchSurprise(notice.calendarId, dayId(number)) } is SurpriseResult.Ready
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "Could not read the surprise of ${notice.key}", e)
        false
    }
}

/**
 * The days of the builder's calendar still empty and ahead: 0 when the
 * calendar is gone, null when Firestore fails or does not answer in time.
 */
private suspend fun countEmptyDays(uid: String, calendarId: String): Int? = try {
    withTimeoutOrNull(CHECK_TIMEOUT_MS) {
        val calendar = loadUserCalendars(uid).building.firstOrNull { it.id == calendarId }
        if (calendar == null) 0 else emptyDaysAhead(calendar, Instant.now())
    }
} catch (e: FirebaseFirestoreException) {
    Log.w(TAG, "Could not count the empty days of $calendarId", e)
    null
}
