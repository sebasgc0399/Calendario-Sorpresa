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
private const val REMINDERS_CHANNEL = "reminders"

/** Creates the two notification channels; calling it again changes nothing. */
fun createNoticeChannels(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannels(
        listOf(
            NotificationChannel(
                SURPRISES_CHANNEL,
                "Sorpresas esperando",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Te avisa cuando se abre un día del calendario que recibes." },
            NotificationChannel(
                REMINDERS_CHANNEL,
                "Recordatorios para llenar",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Te avisa por la tarde si al calendario que armas le faltan días." },
        ),
    )
}

/** Whether Android 13 or later still has to grant the notification permission. */
fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/**
 * Posts [notice]. [emptyDays] is the count of days still to fill, for a
 * reminder; null when it is unknown. Without the permission, or with the
 * app's notifications turned off, nothing is posted.
 *
 * Each calendar has one notification per kind: a newer one replaces it.
 */
fun postNotice(context: Context, notice: Notice, emptyDays: Int?) {
    if (needsNotificationPermission(context) || !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        return
    }
    createNoticeChannels(context)
    val calendar = notice.calendarTitle.ifBlank { "tu calendario" }
    val (channel, title, text) = when (notice.kind) {
        NoticeKind.SURPRISE_WAITING -> Triple(
            SURPRISES_CHANNEL,
            "¡Tienes una sorpresa esperando!",
            "Ya puedes abrir el día ${notice.dayNumber} de «$calendar».",
        )
        NoticeKind.FILL_REMINDER -> Triple(
            REMINDERS_CHANNEL,
            "Llena tu calendario",
            when (emptyDays) {
                null -> "Revisa si a «$calendar» le faltan días por llenar."
                1 -> "A «$calendar» le falta 1 día por llenar."
                else -> "A «$calendar» le faltan $emptyDays días por llenar."
            },
        )
    }
    val notification = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openApp(context))
        .setAutoCancel(true)
        .build()
    try {
        NotificationManagerCompat.from(context).notify("${notice.kind.name}/${notice.calendarId}".hashCode(), notification)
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
