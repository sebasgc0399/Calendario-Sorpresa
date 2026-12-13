package com.calendariosorpresas.app.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Kept apart from the notice plan, which sign-out clears: these belong to the phone. */
private const val SETTINGS = "notice_settings"
private const val KEY_MIDNIGHT_SOUND = "midnightSound"
private const val KEY_APP_SOUNDS = "appSounds"

/**
 * Whether the midnight notice of a surprise waiting sounds on this phone
 * (answer 55: "Each one decides on their own phone"). True until chosen
 * otherwise.
 */
fun midnightSoundOn(context: Context): Boolean = midnightSoundOn(settings(context))

/** [midnightSoundOn], read from the phone's settings file [preferences]. */
internal fun midnightSoundOn(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY_MIDNIGHT_SOUND, true)

/** Saves on this phone whether the midnight notice sounds; it applies from the next notice. */
fun setMidnightSound(context: Context, on: Boolean) {
    setMidnightSound(settings(context), on)
}

/** [setMidnightSound], written to the phone's settings file [preferences]. */
internal fun setMidnightSound(preferences: SharedPreferences, on: Boolean) {
    preferences.edit { putBoolean(KEY_MIDNIGHT_SOUND, on) }
}

/**
 * Whether the app's own sounds play on this phone: the roulette's tick and
 * result, the tear, the reveal and the pairing chime (U4.3, answer 77 A: on by
 * default, with a switch).
 */
fun appSoundsOn(context: Context): Boolean = appSoundsOn(settings(context))

/** [appSoundsOn], read from the phone's settings file [preferences]. */
internal fun appSoundsOn(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY_APP_SOUNDS, true)

/** Saves on this phone whether the app's sounds play; it applies from the next sound. */
fun setAppSounds(context: Context, on: Boolean) {
    setAppSounds(settings(context), on)
}

/** [setAppSounds], written to the phone's settings file [preferences]. */
internal fun setAppSounds(preferences: SharedPreferences, on: Boolean) {
    preferences.edit { putBoolean(KEY_APP_SOUNDS, on) }
}

private fun settings(context: Context): SharedPreferences =
    context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
