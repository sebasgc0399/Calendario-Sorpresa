package com.calendariosorpresas.app.surprises

import androidx.annotation.DrawableRes
import com.calendariosorpresas.app.R

/**
 * The type's glyph, as the Almanaque boards draw it (the roulette's segments,
 * the day header, the album's days): a 24 dp vector with no palette color, so
 * each caller tints it with the palette on screen.
 */
@get:DrawableRes
val SurpriseType.glyph: Int
    get() = when (this) {
        SurpriseType.MESSAGE -> R.drawable.surprise_type_message
        SurpriseType.PHOTO -> R.drawable.surprise_type_photo
        SurpriseType.VIDEO -> R.drawable.surprise_type_video
        SurpriseType.VOUCHER -> R.drawable.surprise_type_voucher
        SurpriseType.AUDIO -> R.drawable.surprise_type_audio
        SurpriseType.CHALLENGE -> R.drawable.surprise_type_challenge
    }
