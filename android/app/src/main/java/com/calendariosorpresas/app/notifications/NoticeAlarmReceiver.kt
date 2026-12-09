package com.calendariosorpresas.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.calendariosorpresas.app.calendar.loadUserCalendars
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

private const val TAG = "NoticeAlarmReceiver"

/**
 * A receiver has about 10 seconds; the empty-days check of a reminder gets
 * at most this long, and the reminder goes out without a count after it.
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
        // Main thread, like the app's own rescheduling, so the two never
        // touch the saved plan at the same time.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                deliver(app, notice)
                armSavedNotices(app)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Posts [notice] if the user who planned it is still signed in; a reminder only while days are empty. */
private suspend fun deliver(context: Context, notice: Notice) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null || uid != plannedUid(context)) return
    when (notice.kind) {
        NoticeKind.SURPRISE_WAITING -> postNotice(context, notice, emptyDays = null)
        NoticeKind.FILL_REMINDER -> {
            val emptyDays = countEmptyDays(uid, notice.calendarId)
            if (emptyDays != 0) postNotice(context, notice, emptyDays)
        }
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
