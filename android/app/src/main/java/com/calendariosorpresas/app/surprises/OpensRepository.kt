package com.calendariosorpresas.app.surprises

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Instant

// The same limits as firestore.rules (opens/{dayId}).
const val REACTION_TEXT_MIN = 100
const val REACTION_TEXT_MAX = 200
private const val REACTION_EMOJI_MAX = 16

sealed interface Reaction {
    data class Emoji(val value: String) : Reaction
    data class Text(val value: String) : Reaction
}

/** The recipient's "seen" mark of a day, and the reaction if there is one. */
data class DayOpen(
    /** Null while the server timestamp of a fresh mark is still pending. */
    val seenAt: Instant?,
    val reaction: Reaction?,
)

/**
 * A text reply of 100 to 200 characters. The minimum counts code points and
 * the maximum counts UTF-16 units, so the text passes the rules whichever of
 * the two their `size()` counts.
 */
fun isValidReactionText(text: String): Boolean =
    text.codePointCount(0, text.length) >= REACTION_TEXT_MIN && text.length <= REACTION_TEXT_MAX

/** One or a few emoji: short, with no letters, digits or spaces. */
fun isValidReactionEmoji(value: String): Boolean =
    value.isNotEmpty() && value.length <= REACTION_EMOJI_MAX && value.none { it.isLetterOrDigit() || it.isWhitespace() }

private fun opensRef(calendarId: String, dayId: String): DocumentReference =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId)
        .collection("opens").document(dayId)

private fun DocumentSnapshot.toDayOpen(): DayOpen {
    val reaction = get("reaction") as? Map<*, *>
    return DayOpen(
        seenAt = getTimestamp("seenAt")?.toInstant(),
        reaction = (reaction?.get("emoji") as? String)?.let(Reaction::Emoji)
            ?: (reaction?.get("text") as? String)?.let(Reaction::Text),
    )
}

/**
 * Reads the "seen" mark of a day, or null when the recipient has not opened
 * it yet. Throws [com.google.firebase.firestore.FirebaseFirestoreException].
 */
suspend fun fetchOpen(calendarId: String, dayId: String): DayOpen? {
    val snapshot = opensRef(calendarId, dayId).get().await()
    return if (snapshot.exists()) snapshot.toDayOpen() else null
}

/**
 * Marks a day as seen by the recipient, once: `seenAt` is the server time of
 * the first opening, and the rules refuse to change it. Returns the mark.
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException].
 */
suspend fun markSeen(calendarId: String, dayId: String): DayOpen {
    fetchOpen(calendarId, dayId)?.let { return it }
    opensRef(calendarId, dayId).set(mapOf("seenAt" to FieldValue.serverTimestamp())).await()
    return DayOpen(seenAt = null, reaction = null)
}

/**
 * Stores the recipient's reaction, replacing any earlier one (the rules allow
 * changing it, like WhatsApp). Throws
 * [com.google.firebase.firestore.FirebaseFirestoreException].
 */
suspend fun saveReaction(calendarId: String, dayId: String, reaction: Reaction) {
    val value = when (reaction) {
        is Reaction.Emoji -> mapOf("emoji" to reaction.value, "at" to FieldValue.serverTimestamp())
        is Reaction.Text -> mapOf("text" to reaction.value, "at" to FieldValue.serverTimestamp())
    }
    // update() replaces the whole map, so an emoji never lingers next to a text.
    opensRef(calendarId, dayId).update("reaction", value).await()
}
