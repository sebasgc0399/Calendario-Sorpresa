package com.calendariosorpresas.app.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.annotation.MainThread
import androidx.annotation.RawRes
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.notifications.appSoundsOn

/**
 * The app's five sounds (U4), mono OGG files with their gains baked in, so
 * all of them play at volume 1.0: the roulette's tick and result, the
 * ritual's tear, the reveal with a day's first open, and the pairing chime at
 * P5's landing (U4.4).
 */
enum class AppSound(@RawRes val res: Int) {
    ROULETTE_TICK(R.raw.sound_roulette_tick),
    TEAR(R.raw.sound_tear),
    REVEAL(R.raw.sound_reveal),
    RESULT(R.raw.sound_result),
    PAIRING(R.raw.sound_pairing),
}

/** U4.1: up to four sounds at once. */
private const val MAX_STREAMS = 4

/** Every sound plays at full volume: the files carry the levels. */
private const val VOLUME = 1f

private const val PRIORITY = 1
private const val NO_LOOP = 0

/**
 * The app's sound engine (U4.1): one SoundPool for sonification, loaded at
 * the app's start by [load]. [play] goes through the gate (U4.2) each time and
 * skips a sound that has not loaded, never waiting for it. Before [load] runs
 * nothing plays.
 */
object AppSounds {
    private var engine: SoundEngine? = null

    /** Loads the five sounds once per process; later calls do nothing. */
    @MainThread
    fun load(context: Context) {
        if (engine == null) engine = SoundEngine(context.applicationContext)
    }

    /** Plays [sound] at [rate] (1.0 is as recorded) if the gate lets it and it has loaded. */
    @MainThread
    fun play(sound: AppSound, rate: Float = 1f) {
        engine?.play(sound, rate)
    }
}

private class SoundEngine(private val context: Context) {
    private val bank = SoundBank()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status -> bank.loadCompleted(sampleId, status) }
        AppSound.entries.forEach { sound -> bank.loading(sound, pool.load(context, sound.res, PRIORITY)) }
    }

    fun play(sound: AppSound, rate: Float) {
        if (!soundPlays(appSoundsOn(context), audio.ringerMode, MediaPlaying.app.any)) return
        val sample = bank.playable(sound) ?: return
        pool.play(sample, VOLUME, VOLUME, PRIORITY, NO_LOOP, rate)
    }
}
