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

    /** The kind of file a photo, video or audio surprise holds in Storage; null for the written types. */
    val mediaKind: MediaKind?
        get() = when (this) {
            PHOTO -> MediaKind.PHOTO
            VIDEO -> MediaKind.VIDEO
            AUDIO -> MediaKind.AUDIO
            MESSAGE, VOUCHER, CHALLENGE -> null
        }

    /** Photo, video and audio need a file in Storage. */
    val hasMedia: Boolean get() = mediaKind != null

    companion object {
        fun fromId(id: String?): SurpriseType? = entries.firstOrNull { it.id == id }
    }
}
