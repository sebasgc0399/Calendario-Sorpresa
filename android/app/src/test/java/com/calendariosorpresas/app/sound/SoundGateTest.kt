package com.calendariosorpresas.app.sound

import android.media.AudioManager.RINGER_MODE_NORMAL
import android.media.AudioManager.RINGER_MODE_SILENT
import android.media.AudioManager.RINGER_MODE_VIBRATE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** U4.1 and U4.2: when a sound plays, and that one not loaded yet is skipped. */
class SoundGateTest {

    @Test
    fun `a sound plays with the switch on, the ringer normal and no surprise media playing`() {
        assertTrue(soundPlays(switchOn = true, ringerMode = RINGER_MODE_NORMAL, mediaPlaying = false))
    }

    @Test
    fun `the switch off keeps every sound silent`() {
        assertFalse(soundPlays(switchOn = false, ringerMode = RINGER_MODE_NORMAL, mediaPlaying = false))
    }

    @Test
    fun `a silent phone keeps only the haptics`() {
        assertFalse(soundPlays(switchOn = true, ringerMode = RINGER_MODE_SILENT, mediaPlaying = false))
    }

    @Test
    fun `a phone on vibrate keeps only the haptics`() {
        assertFalse(soundPlays(switchOn = true, ringerMode = RINGER_MODE_VIBRATE, mediaPlaying = false))
    }

    @Test
    fun `nothing plays over a surprise's own media`() {
        assertFalse(soundPlays(switchOn = true, ringerMode = RINGER_MODE_NORMAL, mediaPlaying = true))
    }

    @Test
    fun `a sound whose load has not completed is skipped`() {
        val bank = SoundBank()
        bank.loading(AppSound.TEAR, sampleId = 3)

        assertNull(bank.playable(AppSound.TEAR))
        assertNull(bank.playable(AppSound.RESULT))
    }

    @Test
    fun `a sound plays by its sample once its load completed`() {
        val bank = SoundBank()
        bank.loading(AppSound.TEAR, sampleId = 3)
        bank.loading(AppSound.RESULT, sampleId = 4)

        bank.loadCompleted(sampleId = 3, status = 0)

        assertEquals(3, bank.playable(AppSound.TEAR))
        assertNull(bank.playable(AppSound.RESULT))
    }

    @Test
    fun `a failed load stays skipped`() {
        val bank = SoundBank()
        bank.loading(AppSound.TEAR, sampleId = 3)

        bank.loadCompleted(sampleId = 3, status = 1)

        assertNull(bank.playable(AppSound.TEAR))
    }

    @Test
    fun `a load that completes before its sound is recorded still counts`() {
        val bank = SoundBank()

        bank.loadCompleted(sampleId = 5, status = 0)
        bank.loading(AppSound.RESULT, sampleId = 5)

        assertEquals(5, bank.playable(AppSound.RESULT))
    }
}
