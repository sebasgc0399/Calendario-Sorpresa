package com.calendariosorpresas.app.account

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import java.util.Locale

private const val TAG = "AccountPartner"

/**
 * The partner's email on the couple's document: of its [inviterEmail] and
 * [invitedEmail] (stored in lowercase), the one that is not [myEmail]; null
 * when [myEmail] is neither or the other one is missing.
 */
internal fun partnerEmailOf(myEmail: String?, inviterEmail: String?, invitedEmail: String?): String? {
    val me = myEmail?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    fun isMe(email: String?) = email?.trim()?.lowercase(Locale.ROOT) == me
    val partner = when {
        isMe(inviterEmail) -> invitedEmail
        isMe(invitedEmail) -> inviterEmail
        else -> null
    }
    return partner?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * Reads the partner's email from `couples/{coupleId}`, which both members may
 * read; it writes nothing. Null when the read fails: the sheet then shows only
 * the person's own email.
 */
internal suspend fun loadPartnerEmail(coupleId: String, myEmail: String?): String? = try {
    val couple = FirebaseFirestore.getInstance().collection("couples").document(coupleId).get().await()
    partnerEmailOf(myEmail, couple.getString("inviterEmail"), couple.getString("invitedEmail"))
} catch (e: FirebaseFirestoreException) {
    Log.w(TAG, "Could not read the partner's email", e)
    null
}
