package com.calendariosorpresas.app.notifications

import android.Manifest
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

private const val TAG = "NoticeSetup"

/**
 * Keeps the notices in step with the signed-in user [uid]. On sign-in and on
 * every app start it creates the channels, asks for the notification
 * permission on Android 13 and later, schedules every local notice ahead, and
 * registers the phone for the push notices. On sign-out it cancels the local
 * notices; a push notice for the previous user is dropped on arrival.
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
        // The push notices: FCM answers in PushNoticeService, which saves this
        // phone's ID for the signed-in user.
        try {
            registerForPushNotices()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // FCM's task fails with any exception (no Play services, no network).
            Log.w(TAG, "Could not register for push notices; the next app start tries again", e)
        }
    }
}
