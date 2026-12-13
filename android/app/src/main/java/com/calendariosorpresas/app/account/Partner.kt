package com.calendariosorpresas.app.account

import android.util.Log
import com.calendariosorpresas.app.couple.coupleFrom
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

private const val TAG = "AccountPartner"

/**
 * The partner's email for «Tu cuenta»'s «Tu pareja: …» line: the couple's
 * `memberEmails` entry that is not [myUid]'s (each member writes only their
 * own, 3ca0f7a). Null before the partner joins, so the line does not show:
 * it is how the inviter sees who joined (U3.9).
 */
internal fun partnerEmailOf(memberEmails: Map<String, String>, myUid: String): String? =
    memberEmails.entries.firstOrNull { it.key != myUid }?.value?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Reads the partner's email from `couples/{coupleId}`, which both members may
 * read; it writes nothing. [source] [Source.CACHE] answers at once from the
 * phone, where the ledger's listener keeps the couple. Null when the read
 * fails (with the cache, when the couple is not there yet).
 */
internal suspend fun loadPartnerEmail(coupleId: String, myUid: String, source: Source = Source.DEFAULT): String? = try {
    val doc = FirebaseFirestore.getInstance().collection("couples").document(coupleId).get(source).await()
    doc.data?.let { coupleFrom(doc.id, it) }?.let { partnerEmailOf(it.memberEmails, myUid) }
} catch (e: FirebaseFirestoreException) {
    if (source == Source.CACHE) {
        Log.d(TAG, "The partner's email is not on the phone yet", e)
    } else {
        Log.w(TAG, "Could not read the partner's email", e)
    }
    null
}
