package com.calendariosorpresas.app.surprises

import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.File
import java.time.Instant
import java.util.UUID

// Files live in the project's default bucket (storage_bucket in google-services.json).
// `storage.rules` applies the same lock as Firestore: the recipient reads a file
// only from its day's unlockAt, read from the surprise document.

private fun storageRef(path: String): StorageReference = FirebaseStorage.getInstance().reference.child(path)

/**
 * Uploads [file] to [path], reporting progress from 0 to 1. Cancelling the
 * coroutine cancels the upload. Throws [StorageException].
 */
internal suspend fun uploadFile(path: String, file: PreparedMedia, onProgress: (Float) -> Unit) {
    val metadata = StorageMetadata.Builder().setContentType(file.contentType).build()
    val task = storageRef(path).putFile(file.uri, metadata)
    task.addOnProgressListener { snapshot ->
        if (snapshot.totalByteCount > 0) onProgress(snapshot.bytesTransferred.toFloat() / snapshot.totalByteCount)
    }
    try {
        task.await()
    } catch (e: CancellationException) {
        task.cancel()
        throw e
    }
}

/**
 * Uploads the surprise's file under a new name, points the surprise at it and
 * then removes [previous]. `storage.rules` only creates surprise files (never
 * overwrites one) and refuses to delete the file the surprise points to;
 * `firestore.rules` freezes that pointer once the recipient has seen the day.
 * Removing [previous] is allowed because the surprise no longer points to it.
 *
 * Throws [StorageException] or [FirebaseFirestoreException].
 */
suspend fun uploadSurpriseMedia(
    calendarId: String,
    dayId: String,
    file: PreparedMedia,
    previous: SurpriseMedia?,
    onProgress: (Float) -> Unit,
): SurpriseMedia {
    val path = "calendars/$calendarId/surprises/$dayId/${UUID.randomUUID()}.${file.extension}"
    uploadFile(path, file, onProgress)
    val media = SurpriseMedia(path, file.contentType)
    try {
        saveSurpriseMedia(calendarId, dayId, media)
    } catch (e: FirebaseFirestoreException) {
        deleteQuietly(path)
        throw e
    }
    if (previous != null) deleteQuietly(previous.path)
    return media
}

/**
 * Uploads one more photo of a photo surprise under a new name and adds it to
 * the end of [current]. Returns the new list. The rules take up to
 * [MediaLimits.PHOTOS_MAX]. Throws [StorageException] or
 * [FirebaseFirestoreException].
 */
suspend fun uploadSurprisePhoto(
    calendarId: String,
    dayId: String,
    file: PreparedMedia,
    current: List<String>,
    onProgress: (Float) -> Unit,
): List<String> {
    val path = "calendars/$calendarId/surprises/$dayId/${UUID.randomUUID()}.${file.extension}"
    uploadFile(path, file, onProgress)
    val photos = current + path
    try {
        saveSurprisePhotos(calendarId, dayId, photos)
    } catch (e: FirebaseFirestoreException) {
        deleteQuietly(path)
        throw e
    }
    return photos
}

/**
 * Takes [path] out of a photo surprise's list and then removes its file, which
 * `storage.rules` allows once the list no longer names it. Returns the new
 * list. Throws [FirebaseFirestoreException].
 */
suspend fun removeSurprisePhoto(calendarId: String, dayId: String, current: List<String>, path: String): List<String> {
    val photos = current - path
    saveSurprisePhotos(calendarId, dayId, photos)
    deleteQuietly(path)
    return photos
}

/** Removes a file nobody points to any more; a failure only leaves it behind. */
private suspend fun deleteQuietly(path: String) {
    try {
        storageRef(path).delete().await()
    } catch (e: StorageException) {
        Log.w("MediaStorage", "Could not remove $path", e)
    }
}

private fun proofPath(calendarId: String, dayId: String) = "calendars/$calendarId/proofs/$dayId/proof"

/** A challenge's proof, with when it was last sent (Storage's time); [sentAt] is null when unknown. */
data class ProofFile(val media: SurpriseMedia, val sentAt: Instant?)

/**
 * The recipient's proof that a challenge was done, or null when there is none
 * yet. The builder and, once the day opens, the recipient may read it.
 * Throws [StorageException] for any failure but a missing file.
 */
suspend fun fetchProof(calendarId: String, dayId: String): ProofFile? {
    val path = proofPath(calendarId, dayId)
    return try {
        val metadata = storageRef(path).metadata.await()
        val sentAt = metadata.updatedTimeMillis.takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        metadata.contentType?.let { ProofFile(SurpriseMedia(path, it), sentAt) }
    } catch (e: StorageException) {
        if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) null else throw e
    }
}

/**
 * Uploads the recipient's proof of a challenge, replacing an earlier one. The
 * rules take it only from the recipient, from the day's `unlockAt`, on a
 * challenge day. Throws [StorageException].
 */
suspend fun uploadProof(
    calendarId: String,
    dayId: String,
    file: PreparedMedia,
    onProgress: (Float) -> Unit,
): SurpriseMedia {
    val path = proofPath(calendarId, dayId)
    uploadFile(path, file, onProgress)
    return SurpriseMedia(path, file.contentType)
}

/** Downloads the file at [path] into [file]. The rules refuse it to the recipient before the day opens. */
internal suspend fun downloadToFile(path: String, file: File) {
    storageRef(path).getFile(file).await()
}

/** The bytes of a photo. The rules refuse it to the recipient before the day opens. */
suspend fun downloadPhoto(path: String): ByteArray = storageRef(path).getBytes(MediaLimits.PHOTO_MAX_BYTES).await()

/**
 * A URL the player streams a video or audio from. The rules decide whether it
 * is handed out, so the recipient only gets one once the day has opened.
 */
suspend fun streamUrl(path: String): Uri = storageRef(path).downloadUrl.await()
