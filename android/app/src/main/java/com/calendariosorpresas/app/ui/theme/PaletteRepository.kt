package com.calendariosorpresas.app.ui.theme

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Saves the builder's choice in the `palette` field of `calendars/{calendarId}`,
 * leaving every other field as it is. The rules let only the builder update a
 * calendar, and only while its membership fields stay the same.
 *
 * The local cache shows the new value at once; this call returns when the
 * server confirms it, so offline it waits until the phone reconnects.
 *
 * Throws [IllegalArgumentException] for an id that is not in [Palettes], and
 * [com.google.firebase.firestore.FirebaseFirestoreException] when Firestore
 * fails or the rules reject the write.
 */
suspend fun savePalette(calendarId: String, paletteId: String) {
    require(Palettes.any { it.id == paletteId }) { "Unknown palette: $paletteId" }
    FirebaseFirestore.getInstance()
        .collection("calendars")
        .document(calendarId)
        .update("palette", paletteId)
        .await()
}
