package com.calendariosorpresas.app.surprises

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * The file behind a photo, video or audio surprise. [path] names the file in
 * Storage; it changes with every upload, and `firestore.rules` freezes it once
 * the recipient has seen the day.
 */
data class SurpriseMedia(val path: String, val contentType: String)

data class Surprise(
    /** Null only for a document whose type the app does not know. */
    val type: SurpriseType?,
    val title: String,
    val body: String,
    /** The file of a video or an audio. */
    val media: SurpriseMedia? = null,
    /** The Storage paths of a photo surprise's photos, 1 to [MediaLimits.PHOTOS_MAX], in order. */
    val photos: List<String> = emptyList(),
    /** When the builder marked a voucher redeemed (server time); null until then. */
    val redeemedAt: Instant? = null,
    /** When a voucher stops being redeemable; null for none. */
    val expiresAt: Instant? = null,
    /** A challenge's deadline; null for none. */
    val dueAt: Instant? = null,
) {
    /** Whether there is something to show yet: a photo, a file for video and audio, a body for the rest. */
    val isFilled: Boolean
        get() = when {
            type == null -> false
            type == SurpriseType.PHOTO -> photos.isNotEmpty()
            type.hasMedia -> media != null
            else -> body.isNotBlank()
        }
}

sealed interface SurpriseResult {
    data class Ready(val surprise: Surprise) : SurpriseResult

    /** No surprise stored for the day yet. Only the builder sees this: the rules deny the recipient. */
    data object Empty : SurpriseResult

    /** The rules refused the read: the day has not opened yet on the server clock. */
    data object Locked : SurpriseResult
}

private fun calendarRef(calendarId: String): DocumentReference =
    FirebaseFirestore.getInstance().collection("calendars").document(calendarId)

/** `calendars/{calendarId}/surprises/{dayId}`: the surprise behind a day. */
internal fun surpriseRef(calendarId: String, dayId: String): DocumentReference =
    calendarRef(calendarId).collection("surprises").document(dayId)

/**
 * A surprise's stored `type` field, [raw] as Firestore returns it: the type
 * whose [SurpriseType.id] it is, or null when it is absent, unknown or not text.
 * Read raw, not with `getString`, so a stray value cannot throw.
 */
internal fun storedSurpriseType(raw: Any?): SurpriseType? = (raw as? String)?.let(SurpriseType::fromId)

/**
 * Reads the surprise behind a day. The server decides whether the day is
 * open: a read before its `unlockAt` is rejected by `firestore.rules`, even
 * if the phone's clock says otherwise.
 *
 * Throws [FirebaseFirestoreException] for any other Firestore failure.
 */
suspend fun fetchSurprise(calendarId: String, dayId: String): SurpriseResult {
    val snapshot = try {
        surpriseRef(calendarId, dayId).get().await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return SurpriseResult.Locked
        throw e
    }
    if (!snapshot.exists()) return SurpriseResult.Empty
    return SurpriseResult.Ready(storedSurprise(snapshot.data.orEmpty()))
}

/**
 * A surprise document's fields, [data] as Firestore returns them, as the app
 * reads them: what [fetchSurprise] shows, and what [Surprise.isFilled] judges for
 * the calendar's fill states. Every field is read raw, so a stray value reads as
 * absent instead of throwing.
 */
internal fun storedSurprise(data: Map<String, Any?>): Surprise {
    val type = storedSurpriseType(data["type"])
    val media = (data["media"] as? Map<*, *>)?.let { media ->
        val path = media["path"] as? String
        val contentType = media["contentType"] as? String
        if (path != null && contentType != null) SurpriseMedia(path, contentType) else null
    }
    val photos = (data["photos"] as? List<*>).orEmpty().filterIsInstance<String>()
    return Surprise(
        type = type,
        title = (data["title"] as? String).orEmpty(),
        body = (data["body"] as? String).orEmpty(),
        media = media.takeIf { type != SurpriseType.PHOTO },
        // A photo surprise saved before `photos` existed names its one photo in `media`.
        photos = photos.ifEmpty { listOfNotNull(media?.takeIf { type == SurpriseType.PHOTO }?.path) },
        redeemedAt = (data["redeemedAt"] as? Timestamp)?.toInstant(),
        expiresAt = (data["expiresAt"] as? Timestamp)?.toInstant(),
        dueAt = (data["dueAt"] as? Timestamp)?.toInstant(),
    )
}

/**
 * The server's mark on a day it left empty for good: its `unlockAt` passed
 * with no surprise, and `days/{dayId}.emptyAt` is set. [grace]: the day was in
 * a grace month, so it cost no X (`grace: true`, written beside `emptyAt`).
 * Only the server writes either.
 */
data class EmptyMark(val grace: Boolean)

/**
 * A `days/{dayId}` document's fields, [data] as Firestore returns them (null
 * without a document): its [EmptyMark] once `emptyAt` is set, else null. Read
 * raw, like [storedSurprise]: a `grace` that is absent or not true reads false.
 */
internal fun storedEmptyMark(data: Map<String, Any?>?): EmptyMark? =
    if (data?.get("emptyAt") is Timestamp) EmptyMark(grace = data["grace"] == true) else null

/**
 * Whether the server marked the day empty for good, and how ([EmptyMark]):
 * null until it did. Both members may read the day. Throws
 * [FirebaseFirestoreException].
 */
suspend fun readEmptyMark(calendarId: String, dayId: String): EmptyMark? =
    storedEmptyMark(calendarRef(calendarId).collection("days").document(dayId).get().await().data)

/**
 * Stores the type of a day, drawn by the roulette or picked by hand on a
 * special day, with the day's [unlockAt], and adds the day to the grid when
 * it is not there yet. "Lo que sale es ley": a type already stored wins, so a
 * second draw for the same day (another phone, or a dialog reopened while the
 * first save was still in flight) never replaces it.
 *
 * Returns the type that stands. Throws [FirebaseFirestoreException] when the
 * transaction fails (for example, without a connection).
 */
suspend fun saveSurpriseType(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    unlockAt: Instant,
    type: SurpriseType,
): SurpriseType {
    val db = FirebaseFirestore.getInstance()
    val surprise = surpriseRef(calendarId, dayId)
    val day = calendarRef(calendarId).collection("days").document(dayId)
    val unlockTimestamp = Timestamp(unlockAt.epochSecond, unlockAt.nano)
    return db.runTransaction { transaction ->
        val storedType = SurpriseType.fromId(transaction.get(surprise).getString("type"))
        val dayExists = transaction.get(day).exists()
        if (storedType != null) {
            storedType
        } else {
            transaction.set(surprise, mapOf("unlockAt" to unlockTimestamp, "type" to type.id), SetOptions.merge())
            if (!dayExists) transaction.set(day, mapOf("number" to dayNumber, "unlockAt" to unlockTimestamp))
            type
        }
    }.await()
}

/**
 * Saves the written part of a surprise whose type is already stored, and the
 * deadline of a voucher or a challenge ([deadline], stored in the type's
 * [deadlineField]).
 */
suspend fun saveSurpriseText(calendarId: String, dayId: String, title: String, body: String, deadline: Pair<String, Instant>? = null) {
    val fields = mutableMapOf<String, Any>("title" to title, "body" to body)
    deadline?.let { (field, at) -> fields[field] = Timestamp(at.epochSecond, at.nano) }
    surpriseRef(calendarId, dayId).update(fields).await()
}

/**
 * Marks a voucher redeemed at the server time. Only the builder may, only
 * once ("solo el creador") and only before it expires: `firestore.rules`
 * refuses a second time, so when another phone got there first this returns
 * that phone's time.
 *
 * Returns the stored time. Throws [FirebaseFirestoreException].
 */
suspend fun redeemVoucher(calendarId: String, dayId: String): Instant {
    val surprise = surpriseRef(calendarId, dayId)
    try {
        surprise.update("redeemedAt", FieldValue.serverTimestamp()).await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
        return storedRedemption(surprise) ?: throw e
    }
    // The write went through, so the server holds the time; the phone's clock is only a fallback.
    return storedRedemption(surprise) ?: Instant.now()
}

private suspend fun storedRedemption(surprise: DocumentReference): Instant? =
    surprise.get(Source.SERVER).await().getTimestamp("redeemedAt")?.toInstant()

/** Points the surprise at its file, already uploaded to Storage. */
internal suspend fun saveSurpriseMedia(calendarId: String, dayId: String, media: SurpriseMedia) {
    surpriseRef(calendarId, dayId)
        .update("media", mapOf("path" to media.path, "contentType" to media.contentType))
        .await()
}

/**
 * Stores the photo list of a photo surprise; an empty list removes the field
 * (the rules take 1 to 15 photos). It also drops `media`, where a photo
 * surprise saved before `photos` existed named its one photo: that photo is
 * already in [photos] unless the builder took it out.
 */
internal suspend fun saveSurprisePhotos(calendarId: String, dayId: String, photos: List<String>) {
    surpriseRef(calendarId, dayId)
        .update(
            mapOf(
                "photos" to photos.ifEmpty { FieldValue.delete() },
                "media" to FieldValue.delete(),
            ),
        )
        .await()
}
