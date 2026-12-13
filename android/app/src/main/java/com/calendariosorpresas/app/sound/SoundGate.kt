package com.calendariosorpresas.app.sound

import android.media.AudioManager
import java.util.concurrent.ConcurrentHashMap

/**
 * U4.2: a sound plays only when all three hold: the app's sounds [switchOn],
 * the phone's [ringerMode] normal (silent and vibrate keep only the
 * haptics), and none of a surprise's own media playing ([mediaPlaying]).
 */
fun soundPlays(switchOn: Boolean, ringerMode: Int, mediaPlaying: Boolean): Boolean =
    switchOn && ringerMode == AudioManager.RINGER_MODE_NORMAL && !mediaPlaying

/** A SoundPool load's status when it succeeded. */
private const val LOADED = 0

/**
 * The pool's samples and which of them have loaded (U4.1): a sound not
 * loaded yet, or whose load failed, is skipped, never waited for. A load may
 * complete before its sound is recorded, so both halves are kept apart.
 */
internal class SoundBank {
    private val samples = ConcurrentHashMap<AppSound, Int>()
    private val loaded = ConcurrentHashMap.newKeySet<Int>()

    /** [sound] is loading as the pool's [sampleId]. */
    fun loading(sound: AppSound, sampleId: Int) {
        samples[sound] = sampleId
    }

    /** The pool finished loading [sampleId], with [status] 0 on success. */
    fun loadCompleted(sampleId: Int, status: Int) {
        if (status == LOADED) loaded.add(sampleId)
    }

    /** [sound]'s sample, or null while it cannot play. */
    fun playable(sound: AppSound): Int? = samples[sound]?.takeIf { it in loaded }
}
