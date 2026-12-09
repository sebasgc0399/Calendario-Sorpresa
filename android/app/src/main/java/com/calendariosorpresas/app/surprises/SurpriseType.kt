package com.calendariosorpresas.app.surprises

/**
 * What goes behind a day. [id] is what Firestore stores (and what
 * `firestore.rules` accepts); [label] is what the app shows.
 */
enum class SurpriseType(val id: String, val label: String) {
    MESSAGE("message", "Mensaje"),
    PHOTO("photo", "Foto"),
    VIDEO("video", "Vídeo"),
    VOUCHER("voucher", "Vale"),
    AUDIO("audio", "Audio"),
    CHALLENGE("challenge", "Reto"),
    ;

    /** Photo, video and audio need a file in Storage. */
    val hasMedia: Boolean get() = this == PHOTO || this == VIDEO || this == AUDIO

    companion object {
        fun fromId(id: String?): SurpriseType? = entries.firstOrNull { it.id == id }
    }
}
