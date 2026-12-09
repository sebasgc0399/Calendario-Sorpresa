package com.calendariosorpresas.app.surprises

import java.time.Duration

/**
 * The limits of a surprise's file. The lengths come from the ticket
 * ("1 a 10 minutos" for video, "5 a 15 minutos" for audio); the partner is
 * asked again whether the minimums stand (ticket #4, question 32), so they
 * live here and nowhere else.
 *
 * The byte caps match `storage.rules`, which refuses anything larger. The
 * lengths are only checked here: Storage cannot read a file's duration.
 */
object MediaLimits {
    /** A photo surprise holds 1 to 15 photos ("límite de 15", 49), like `firestore.rules`. */
    const val PHOTOS_MAX = 15

    val VIDEO_MIN: Duration = Duration.ofMinutes(1)
    val VIDEO_MAX: Duration = Duration.ofMinutes(10)
    val AUDIO_MIN: Duration = Duration.ofMinutes(5)
    val AUDIO_MAX: Duration = Duration.ofMinutes(15)

    /** A challenge proof has no minimum; a video proof shares the surprise video's maximum. */
    val PROOF_VIDEO_MAX: Duration = VIDEO_MAX

    const val PHOTO_MAX_BYTES: Long = 10L * 1024 * 1024
    const val VIDEO_MAX_BYTES: Long = 200L * 1024 * 1024
    const val AUDIO_MAX_BYTES: Long = 50L * 1024 * 1024
}

/** "1 minuto", "15 minutos": how the limits read in the app. */
internal fun Duration.minutesLabel(): String = toMinutes().let { if (it == 1L) "1 minuto" else "$it minutos" }
