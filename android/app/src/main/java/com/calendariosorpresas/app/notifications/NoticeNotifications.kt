package com.calendariosorpresas.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.calendariosorpresas.app.MainActivity
import com.calendariosorpresas.app.R

private const val TAG = "NoticeNotifications"
private const val SURPRISES_CHANNEL = "surprises"
private const val SURPRISES_SILENT_CHANNEL = "surprises_silent"
private const val REMINDERS_CHANNEL = "reminders"
private const val PARTNER_CHANNEL = "partner"

/**
 * Creates the notification channels; calling it again changes nothing. A
 * channel's sound cannot change once created, so the midnight notice has two:
 * [SURPRISES_CHANNEL] with sound and [SURPRISES_SILENT_CHANNEL] without, and
 * [midnightSoundOn] picks one when it is posted.
 */
fun createNoticeChannels(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannels(
        listOf(
            NotificationChannel(
                SURPRISES_CHANNEL,
                "Sorpresas esperando",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Te avisa con sonido cuando se abre un día del calendario que recibes." },
            // Low importance: never a sound or a vibration, on any phone.
            NotificationChannel(
                SURPRISES_SILENT_CHANNEL,
                "Sorpresas esperando, en silencio",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Te avisa sin sonido cuando se abre un día del calendario que recibes." },
            NotificationChannel(
                REMINDERS_CHANNEL,
                "Recordatorios para llenar",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Te avisa por la tarde si al calendario que armas le faltan días." },
            NotificationChannel(
                PARTNER_CHANNEL,
                "Vistas y reacciones",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Te avisa cuando ven una sorpresa que armaste o reaccionan a ella." },
        ),
    )
}

/** Whether Android 13 or later still has to grant the notification permission. */
fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/**
 * Posts the recipient's notice of a day that opened. Only when [surpriseReady]
 * (the surprise could be read when the alarm went off) does it promise a
 * surprise: an empty day is denied like a locked one, so otherwise the text
 * only says that the day opened. It sounds or stays silent as chosen on this
 * phone ([midnightSoundOn]).
 */
fun postSurpriseNotice(context: Context, notice: Notice, surpriseReady: Boolean) {
    val calendar = notice.calendarTitle.ifBlank { "tu calendario" }
    val (title, text) = if (surpriseReady) {
        "¡Tienes una sorpresa esperando!" to "Ya puedes abrir el día ${notice.dayNumber} de «$calendar»."
    } else {
        "Se abrió un día de tu calendario" to "Ya se abrió el día ${notice.dayNumber} de «$calendar»."
    }
    val channel = if (midnightSoundOn(context)) SURPRISES_CHANNEL else SURPRISES_SILENT_CHANNEL
    showNotification(context, channel, noticeId(notice), title, text)
}

/**
 * Posts the builder's daily reminder or early heads-up ([notice]'s kind);
 * [emptyDays] is the count of days still to fill, null when unknown. [idea] is
 * the rescue before midnight ([fillReminderText]), null when there is none.
 */
fun postFillReminder(context: Context, notice: Notice, emptyDays: Int?, idea: RescueIdea? = null) {
    val (title, text) = fillReminderText(notice, emptyDays, idea)
    showNotification(context, REMINDERS_CHANNEL, noticeId(notice), title, text, visibility = fillReminderVisibility(idea))
}

/**
 * The title and text of the builder's reminder or heads-up. With [idea] (the
 * rescue before midnight, AI point 2) the text adds, after the count, the day
 * that opens at midnight and one idea the server stored for it.
 */
internal fun fillReminderText(notice: Notice, emptyDays: Int?, idea: RescueIdea?): Pair<String, String> {
    val (title, text) = fillReminderCount(notice, emptyDays)
    if (idea == null) return title to text
    return title to "$text El día ${idea.dayNumber} se abre a medianoche y aún está por llenar. Una idea: «${idea.line}»"
}

/**
 * The lock-screen visibility of a reminder: a reminder that shows an [idea]
 * stays off a secure lock screen, where the partner could read it
 * ([NotificationCompat.VISIBILITY_SECRET]); null, setting nothing, keeps every
 * other reminder as it was.
 */
internal fun fillReminderVisibility(idea: RescueIdea?): Int? =
    if (idea != null) NotificationCompat.VISIBILITY_SECRET else null

/** The reminder's or heads-up's own title and text, with the count of [emptyDays] (null when unknown). */
private fun fillReminderCount(notice: Notice, emptyDays: Int?): Pair<String, String> {
    val calendar = notice.calendarTitle.ifBlank { "tu calendario" }
    return if (notice.kind == NoticeKind.FILL_HEADS_UP) {
        // Weeks ahead, with no rush ("sin fecha exacta de entrega, sin prisa", requirement 9).
        "Ya se acerca «$calendar»" to when (emptyDays) {
            null -> "Ve armándolo sin afán: revisa qué días le faltan."
            1 -> "Le falta 1 día por llenar. Ve armándolo sin afán."
            else -> "Le faltan $emptyDays días por llenar. Ve armándolo sin afán."
        }
    } else {
        "Llena tu calendario" to when (emptyDays) {
            null -> "Revisa si a «$calendar» le faltan días por llenar."
            1 -> "A «$calendar» le falta 1 día por llenar."
            else -> "A «$calendar» le faltan $emptyDays días por llenar."
        }
    }
}

/**
 * Posts a push notice from the Cloud Functions ("seen" or a reaction). [key]
 * names the event (kind, calendar and day): a repeated delivery, or a newer
 * reaction to the same day, replaces the notification instead of adding one.
 * Firestore triggers run at least once, so a replacement that is still on
 * screen updates silently instead of sounding again.
 */
fun postPartnerNotice(context: Context, key: String, title: String, text: String) {
    showNotification(context, PARTNER_CHANNEL, key.hashCode(), title, text, onlyAlertOnce = true)
}

/** Each calendar has one notification per kind: a newer one replaces it. */
private fun noticeId(notice: Notice): Int = "${notice.kind.name}/${notice.calendarId}".hashCode()

/**
 * Shows a notification that opens the app when tapped. Without the
 * permission, or with the app's notifications turned off, nothing is shown.
 * With [onlyAlertOnce], replacing a notification that is still shown makes no
 * sound or vibration. [visibility] is its lock-screen visibility; null sets
 * none, as every notice did before.
 */
internal fun showNotification(
    context: Context,
    channel: String,
    id: Int,
    title: String,
    text: String,
    onlyAlertOnce: Boolean = false,
    visibility: Int? = null,
) {
    if (needsNotificationPermission(context) || !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        return
    }
    createNoticeChannels(context)
    val notification = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        // Expanded, the whole text shows (a reaction preview runs to 80 characters).
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(openApp(context))
        .setAutoCancel(true)
        .setOnlyAlertOnce(onlyAlertOnce)
        .also { builder -> if (visibility != null) builder.setVisibility(visibility) }
        .build()
    try {
        NotificationManagerCompat.from(context).notify(id, notification)
    } catch (e: SecurityException) {
        // The permission can be revoked between the check and the call.
        Log.w(TAG, "Notification permission missing", e)
    }
}

/** Opens the app the way its launcher icon does, resuming it if it is open. */
private fun openApp(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}
