package com.calendariosorpresas.app.notifications

import android.annotation.SuppressLint
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "PushNotices"

/** The rules cap `users/{uid}.fcmIds` at 10; the oldest IDs go first. */
private const val MAX_PUSH_IDS = 10

private val pushScope = CoroutineScope(
    SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.e(TAG, "Push notice work failed", e) },
)

/**
 * Asks FCM to register this phone. FCM answers in [PushNoticeService.onRegistered]
 * with the phone's Firebase Installation ID, which is saved for the signed-in user.
 */
suspend fun registerForPushNotices() {
    Firebase.messaging.register().await()
}

/**
 * Adds this phone's installation ID [fid] to `users/{uid}.fcmIds`, where the
 * Cloud Functions send that user's notices, keeping the newest 10. Nothing is
 * written when it is already there. Throws [FirebaseFirestoreException], also
 * without a connection (transactions need the server).
 */
suspend fun savePushId(uid: String, fid: String) {
    val db = FirebaseFirestore.getInstance()
    val ref = db.collection("users").document(uid)
    db.runTransaction { transaction ->
        val stored = (transaction.get(ref).get("fcmIds") as? List<*>).orEmpty().filterIsInstance<String>()
        if (fid !in stored) {
            transaction.set(ref, mapOf("fcmIds" to (stored + fid).takeLast(MAX_PUSH_IDS)))
        }
    }.await()
}

/**
 * Receives the push notices the Cloud Functions send to the builder ("seen"
 * and reactions, see `functions/index.js`) and keeps this phone's installation
 * ID in the signed-in user's document.
 */
// Lint still asks for onNewToken, which firebase-messaging 26 deprecates in
// favor of onRegistered: the installation ID replaces the registration token.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class PushNoticeService : FirebaseMessagingService() {

    override fun onRegistered(installationId: String) {
        // Signed out, nothing is saved: the sign-in registers again (NoticeSetup).
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        pushScope.launch {
            try {
                savePushId(uid, installationId)
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Could not save the push ID; the next app start tries again", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        // The ID stays in the document of whoever signed in before on this
        // phone; their notices are not shown to another account.
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (data["uid"] != uid) return
        val title = data["title"] ?: return
        val key = "${data["kind"]}/${data["calendarId"]}/${data["dayId"]}"
        postPartnerNotice(applicationContext, key, title, data["body"].orEmpty())
    }
}
