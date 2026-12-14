package com.calendariosorpresas.app.couple

import android.util.Log
import com.calendariosorpresas.app.calendar.CoupleDates
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.tasks.await
import java.time.Instant

private const val TAG = "Ledger"

/** How many X open a debt (requirement 10: "al tener 3"). */
const val X_FOR_DEBT = 3

/** The longest payment account the rules accept. */
const val MAX_ACCOUNT_LENGTH = 100

/**
 * One member's open debt, opened by the server at their third X (answers 27-28).
 * The X keep adding while it is open, and every three more add the amount
 * again to [amount] ("se van sumando", answer 44).
 */
data class Debt(val amount: Long?, val since: Instant?)

/**
 * The ledger of the third X, kept on `couples/{id}` (answers 27-28 and the
 * user's decision): where each member gets paid, the amount, each member's X
 * as a builder, and each member's open debt. Only the server writes [xCounts]
 * and [debts]; the one client write to them is the creditor's "Ya me pagó"
 * ([clearPartnerDebt]). The rules also keep a debtor from opening a day they
 * have not seen yet and from building (answer 45). [fromCache]: the phone's
 * cache answered and the server has not confirmed it yet, so a debt may have
 * been paid, or another opened, since. [dates]: the couple's birthdays,
 * anniversaries and personal days, from the same document, which mark the special days
 * ([com.calendariosorpresas.app.calendar.specialDayOn]).
 */
data class Ledger(
    val coupleId: String,
    val memberUids: List<String>,
    val payAccounts: Map<String, String>,
    val debtAmount: Long?,
    val xCounts: Map<String, Long>,
    val debts: Map<String, Debt>,
    val fromCache: Boolean = false,
    val dates: CoupleDates = CoupleDates.NONE,
) {
    fun partnerOf(uid: String): String? = memberUids.firstOrNull { it != uid }

    fun owes(uid: String): Boolean = uid in debts

    fun xCount(uid: String): Long = xCounts[uid] ?: 0

    /**
     * What [uid] owes: the amount stored with the debt; when no amount was set
     * as it grew, the current one for every three X, as the server counts it.
     */
    fun amountOwedBy(uid: String): Long? = debts[uid]?.let { debt ->
        debt.amount ?: debtAmount?.let { it * maxOf(1L, xCount(uid) / X_FOR_DEBT) }
    }
}

private fun coupleRef(coupleId: String) = FirebaseFirestore.getInstance().collection("couples").document(coupleId)

/**
 * Calls [onChange] with the ledger of [uid]'s complete couple (null while there
 * is none) now, from the phone's cache, and again when the server answers and on
 * every change, so a debt shows, and lifts, while the screen is open. One
 * listener on the user's couples, so a cold start that answers from the cache
 * still gets the server's word later, even when it holds the same data
 * ([Ledger.fromCache] turns false). Remove the returned registration to stop
 * listening.
 */
fun listenToPairedLedger(uid: String, onChange: (Ledger?) -> Unit): ListenerRegistration =
    FirebaseFirestore.getInstance().collection("couples")
        .whereArrayContains("memberUids", uid)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Stopped listening to the couples of $uid", error)
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            val fromCache = snapshot.metadata.isFromCache
            // Two members: a complete couple (an invitation has only its creator).
            onChange(
                snapshot.documents.mapNotNull(::toLedger).firstOrNull { it.memberUids.size == 2 }?.copy(fromCache = fromCache),
            )
        }

/**
 * The write that saves [uid]'s own [account]: that entry of `payAccounts`, and
 * nothing else. The amount is not the app's to write: the developer sets
 * `debtAmount` from the console ("no lo pondré yo", answer 43), and the rules
 * refuse a client write that changes it.
 */
internal fun ledgerSettingsWrite(uid: String, account: String): Map<String, Any> =
    // Firebase Auth uids hold no dots, so "payAccounts.<uid>" names one map entry.
    mapOf("payAccounts.$uid" to account)

/**
 * Saves [account], where the user gets paid ([ledgerSettingsWrite]).
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails or the rules reject the write.
 */
suspend fun saveLedgerSettings(coupleId: String, uid: String, account: String) {
    coupleRef(coupleId).update(ledgerSettingsWrite(uid, account)).await()
}

/**
 * "Ya me pagó": removes the partner's open debt and sets their X back to zero,
 * in one write, as the rules require.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails or the rules reject the write (for example, no open debt).
 */
suspend fun clearPartnerDebt(coupleId: String, partnerUid: String) {
    coupleRef(coupleId)
        .update(mapOf("debts.$partnerUid" to FieldValue.delete(), "xCounts.$partnerUid" to 0L))
        .await()
}

private fun toLedger(doc: DocumentSnapshot): Ledger? = doc.data?.let { ledgerFrom(doc.id, it) }

/** The ledger of the couple stored as [data] under [coupleId]; null without its members. */
internal fun ledgerFrom(coupleId: String, data: Map<String, Any?>): Ledger? {
    val members = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: return null
    return Ledger(
        coupleId = coupleId,
        memberUids = members,
        payAccounts = stringMap(data["payAccounts"]) { it as? String },
        debtAmount = (data["debtAmount"] as? Number)?.toLong(),
        xCounts = stringMap(data["xCounts"]) { (it as? Number)?.toLong() },
        debts = stringMap(data["debts"]) { value ->
            (value as? Map<*, *>)?.let { debt ->
                Debt(
                    amount = (debt["amount"] as? Number)?.toLong(),
                    since = (debt["since"] as? Timestamp)?.toInstant(),
                )
            }
        },
        dates = coupleDatesFrom(data["birthdays"], data["anniversaries"], data["anniversaryNames"], data["personalDays"]),
    )
}

/** A Firestore map keyed by uid, keeping the entries [value] can read. */
private fun <T : Any> stringMap(raw: Any?, value: (Any?) -> T?): Map<String, T> =
    (raw as? Map<*, *>).orEmpty().entries
        .mapNotNull { (key, entry) -> (key as? String)?.let { k -> value(entry)?.let { k to it } } }
        .toMap()
