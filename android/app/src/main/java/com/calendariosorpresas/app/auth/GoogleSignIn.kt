package com.calendariosorpresas.app.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.calendariosorpresas.app.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

private const val TAG = "GoogleSignIn"
private const val GOOGLE_FAILED = "No se pudo entrar con Google. Inténtalo de nuevo."

/** Outcome of a sign-in attempt, already worded for the login screen. */
sealed interface SignInResult {
    data object SignedIn : SignInResult

    /** The user closed Google's sheet: not an error worth showing. */
    data object Cancelled : SignInResult

    data class Failed(val message: String) : SignInResult
}

/**
 * Shows Google's sign-in sheet through Credential Manager and exchanges the
 * Google ID token for a Firebase session. [context] must be an Activity,
 * because Credential Manager draws its UI on top of it.
 *
 * The two real users sign in this way. There is no sign-up screen: the
 * Firestore rules decide what each signed-in user can see.
 */
suspend fun signInWithGoogle(context: Context): SignInResult {
    val option = GetSignInWithGoogleOption.Builder(
        // default_web_client_id, except in the emulator mode (see strings.xml).
        serverClientId = context.getString(R.string.google_sign_in_client_id),
    ).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

    val credential = try {
        CredentialManager.create(context).getCredential(context, request).credential
    } catch (e: GetCredentialCancellationException) {
        return SignInResult.Cancelled
    } catch (e: GetCredentialException) {
        // A missing SHA-1 in the Firebase console also ends here.
        Log.w(TAG, "Credential Manager failed", e)
        return SignInResult.Failed(GOOGLE_FAILED)
    }

    if (credential !is CustomCredential ||
        credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        Log.w(TAG, "Unexpected credential type: ${credential.type}")
        return SignInResult.Failed(GOOGLE_FAILED)
    }

    return try {
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        FirebaseAuth.getInstance()
            .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .await()
        SignInResult.SignedIn
    } catch (e: GoogleIdTokenParsingException) {
        Log.w(TAG, "Invalid Google ID token", e)
        SignInResult.Failed(GOOGLE_FAILED)
    } catch (e: FirebaseException) {
        Log.w(TAG, "Firebase rejected the Google credential", e)
        SignInResult.Failed(GOOGLE_FAILED)
    }
}

/**
 * Tells the credential providers to forget the session, so the next sign-in
 * shows the account picker again, and then signs out of Firebase.
 *
 * The order matters: signing out of Firebase removes the signed-in screen,
 * which cancels the coroutine that called this, so the credential state is
 * cleared first.
 */
suspend fun signOut(context: Context) {
    try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    } catch (e: ClearCredentialException) {
        Log.w(TAG, "Could not clear the credential state", e)
    }
    FirebaseAuth.getInstance().signOut()
}
