package com.calendariosorpresas.app.emulators

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage

private const val TAG = "FirebaseEmulators"

/** The host computer's localhost, as the Android emulator reaches it. */
private const val HOST = "10.0.2.2"

// The ports of firebase.json's emulators block. No Functions emulator runs
// there: the AI callables then fail on the host instead of reaching the cloud.
private const val AUTH_PORT = 9099
private const val FIRESTORE_PORT = 8085
private const val STORAGE_PORT = 9199
private const val FUNCTIONS_PORT = 5001

/**
 * A demo- project, the one `firebase emulators:start --project` serves: it
 * exists nowhere, so a call that missed the emulators would fail instead of
 * reaching the real project.
 */
private const val DEMO_PROJECT_ID = "demo-calendario-sorpresas"

/**
 * The demo project's options. Firebase Installations (FCM's IDs) checks the
 * shape of the app ID and the API key, an "A" and 38 more characters; neither
 * names anything real, so FCM fails to register, and the app logs it.
 */
private val demoOptions: FirebaseOptions = FirebaseOptions.Builder()
    .setProjectId(DEMO_PROJECT_ID)
    .setApplicationId("1:000000000000:android:0000000000000000")
    .setApiKey("AIzaDemoKeyForTheLocalFirebaseEmulators")
    .setGcmSenderId("000000000000")
    .setStorageBucket("$DEMO_PROJECT_ID.appspot.com")
    .build()

/**
 * Emulator mode (debug builds with -PfirebaseEmulators=true only): starts the
 * default FirebaseApp with [demoOptions] before FirebaseInitProvider would
 * start it from google-services.json, and points the very instances the app
 * uses (the default Auth, Firestore, Storage and Functions) at the emulators
 * before anything uses them. If the default app already existed,
 * initializeApp throws and the app stops rather than talk to the cloud.
 */
class FirebaseEmulatorsProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        FirebaseApp.initializeApp(requireNotNull(context), demoOptions)
        FirebaseAuth.getInstance().useEmulator(HOST, AUTH_PORT)
        FirebaseFirestore.getInstance().useEmulator(HOST, FIRESTORE_PORT)
        FirebaseStorage.getInstance().useEmulator(HOST, STORAGE_PORT)
        FirebaseFunctions.getInstance().useEmulator(HOST, FUNCTIONS_PORT)
        Log.w(TAG, "Emulator mode: Firebase is $DEMO_PROJECT_ID on the emulators at $HOST")
        return false
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
