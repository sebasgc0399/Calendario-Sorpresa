package com.calendariosorpresas.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

private const val TAG = "NoticeScheduler"
private const val PREFS = "notices"
private const val KEY_UID = "uid"
private const val KEY_PLAN = "plan"

/**
 * At most this many alarms are armed at once; the later notices wait in the
 * saved plan and are armed as earlier ones go off.
 */
private const val MAX_ARMED = 64

private const val EXTRA_KIND = "kind"
private const val EXTRA_CALENDAR_ID = "calendarId"
private const val EXTRA_TITLE = "title"
private const val EXTRA_DAY = "day"
private const val EXTRA_AT = "at"

/**
 * Loads every notice ahead for [uid] from Firestore and makes it the saved
 * plan, replacing the alarms of the previous one. Call it on each app start:
 * the plan follows the calendars as they change.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails; the previous plan stays armed then.
 */
suspend fun rescheduleNotices(context: Context, uid: String) {
    val notices = loadNotices(uid, Instant.now(), ZoneId.systemDefault())
    cancelNotices(context)
    prefs(context).edit {
        putString(KEY_UID, uid)
        putString(KEY_PLAN, encode(notices))
    }
    armSavedNotices(context)
}

/**
 * Arms the earliest notices of the saved plan that are still ahead, with
 * inexact alarms that may go off a few minutes late, even in Doze. Needs no
 * network: it runs after a reboot, which clears every alarm, and after each
 * notice, to arm the next ones.
 */
fun armSavedNotices(context: Context) {
    val now = Instant.now()
    val alarms = context.getSystemService(AlarmManager::class.java)
    savedPlan(context)
        .filter { it.at.isAfter(now) }
        .take(MAX_ARMED)
        .forEach { notice ->
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, notice.at.toEpochMilli(), newAlarm(context, notice))
        }
}

/** Cancels every alarm of the saved plan and forgets it: on sign-out and before a new plan. */
fun cancelNotices(context: Context) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    savedPlan(context).forEach { notice ->
        existingAlarm(context, notice)?.let { pending ->
            alarms.cancel(pending)
            pending.cancel()
        }
    }
    prefs(context).edit { clear() }
}

/** The user the saved plan belongs to, or null when there is none. */
fun plannedUid(context: Context): String? = prefs(context).getString(KEY_UID, null)

/** The notice an alarm carries, or null when [intent] is not one of ours. */
fun noticeFrom(intent: Intent): Notice? {
    val kind = intent.getStringExtra(EXTRA_KIND)?.let { name ->
        NoticeKind.entries.firstOrNull { it.name == name }
    } ?: return null
    val calendarId = intent.getStringExtra(EXTRA_CALENDAR_ID) ?: return null
    return Notice(
        kind = kind,
        calendarId = calendarId,
        calendarTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
        dayNumber = intent.getIntExtra(EXTRA_DAY, 0).takeIf { it > 0 },
        at = Instant.ofEpochMilli(intent.getLongExtra(EXTRA_AT, 0)),
    )
}

/** The PendingIntent of [notice]'s alarm, created, or updated if it exists. */
private fun newAlarm(context: Context, notice: Notice): PendingIntent = checkNotNull(
    PendingIntent.getBroadcast(
        context,
        0,
        alarmBroadcast(context, notice),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    ),
)

/** The PendingIntent of [notice]'s alarm, or null when it was never armed. */
private fun existingAlarm(context: Context, notice: Notice): PendingIntent? = PendingIntent.getBroadcast(
    context,
    0,
    alarmBroadcast(context, notice),
    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
)

/**
 * The broadcast an alarm sends to [NoticeAlarmReceiver]. The data URI holds
 * the notice's key, so each notice gets its own PendingIntent: extras do not
 * tell PendingIntents apart.
 */
private fun alarmBroadcast(context: Context, notice: Notice): Intent =
    Intent(context, NoticeAlarmReceiver::class.java)
        .setData(Uri.fromParts("notice", notice.key, null))
        .putExtra(EXTRA_KIND, notice.kind.name)
        .putExtra(EXTRA_CALENDAR_ID, notice.calendarId)
        .putExtra(EXTRA_TITLE, notice.calendarTitle)
        .putExtra(EXTRA_DAY, notice.dayNumber ?: 0)
        .putExtra(EXTRA_AT, notice.at.toEpochMilli())

private fun prefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private fun savedPlan(context: Context): List<Notice> =
    prefs(context).getString(KEY_PLAN, null)?.let(::decode).orEmpty()

private fun encode(notices: List<Notice>): String {
    val plan = JSONArray()
    notices.forEach { notice ->
        plan.put(
            JSONObject()
                .put(EXTRA_KIND, notice.kind.name)
                .put(EXTRA_CALENDAR_ID, notice.calendarId)
                .put(EXTRA_TITLE, notice.calendarTitle)
                .put(EXTRA_DAY, notice.dayNumber ?: 0)
                .put(EXTRA_AT, notice.at.toEpochMilli()),
        )
    }
    return plan.toString()
}

private fun decode(json: String): List<Notice> = try {
    val plan = JSONArray(json)
    (0 until plan.length()).mapNotNull { index ->
        val item = plan.getJSONObject(index)
        val kind = NoticeKind.entries.firstOrNull { it.name == item.optString(EXTRA_KIND) }
            ?: return@mapNotNull null
        Notice(
            kind = kind,
            calendarId = item.getString(EXTRA_CALENDAR_ID),
            calendarTitle = item.optString(EXTRA_TITLE),
            dayNumber = item.optInt(EXTRA_DAY).takeIf { it > 0 },
            at = Instant.ofEpochMilli(item.getLong(EXTRA_AT)),
        )
    }
} catch (e: JSONException) {
    Log.w(TAG, "Unreadable saved plan; it is dropped", e)
    emptyList()
}
