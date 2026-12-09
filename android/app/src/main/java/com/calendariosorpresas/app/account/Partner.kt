package com.calendariosorpresas.app.account

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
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
 * read; it writes nothing. [source] [Source.CACHE] answers at once from the
 * phone, where the ledger's listener keeps the couple. Null when the read
 * fails (with the cache, when the couple is not there yet).
 */
internal suspend fun loadPartnerEmail(coupleId: String, myEmail: String?, source: Source = Source.DEFAULT): String? = try {
    val couple = FirebaseFirestore.getInstance().collection("couples").document(coupleId).get(source).await()
    partnerEmailOf(myEmail, couple.getString("inviterEmail"), couple.getString("invitedEmail"))
} catch (e: FirebaseFirestoreException) {
    if (source == Source.CACHE) {
        Log.d(TAG, "The partner's email is not on the phone yet", e)
    } else {
        Log.w(TAG, "Could not read the partner's email", e)
    }
    null
}
