package com.calendariosorpresas.app.notifications

import android.Manifest
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.firestore.FirebaseFirestoreException

private const val TAG = "NoticeSetup"

/**
 * Keeps the local notices in step with the signed-in user [uid]. On sign-in
 * and on every app start it creates the channels, asks for the notification
 * permission on Android 13 and later, and schedules every notice ahead. On
 * sign-out it cancels them.
 */
@Composable
fun NoticeSetup(uid: String?) {
    val context = LocalContext.current.applicationContext
    // The notices are scheduled either way; without the permission they are not posted.
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(uid) {
        if (uid == null) {
            cancelNotices(context)
            return@LaunchedEffect
        }
        createNoticeChannels(context)
        if (needsNotificationPermission(context)) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        try {
            rescheduleNotices(context, uid)
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not load the notices; the saved plan stays armed", e)
            armSavedNotices(context)
        }
    }
}
