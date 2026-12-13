package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.ui.almanac.MemoryPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The midnight sound on this phone (answer 55): with sound until chosen otherwise, kept under its key. */
class NoticeSettingsTest {
    @Test
    fun `the midnight notice sounds until the person chooses silence`() {
        assertTrue(midnightSoundOn(MemoryPreferences()))
    }

    @Test
    fun `a choice is kept on the phone under the same key`() {
        val preferences = MemoryPreferences()

        setMidnightSound(preferences, false)
        assertFalse(midnightSoundOn(preferences))
        assertEquals(false, preferences.values["midnightSound"])

        setMidnightSound(preferences, true)
        assertTrue(midnightSoundOn(preferences))
    }

    @Test
    fun `the app's sounds are on until the person turns them off`() {
        assertTrue(appSoundsOn(MemoryPreferences()))
    }

    @Test
    fun `the app's sounds are kept on the phone under their own key`() {
        val preferences = MemoryPreferences()

        setAppSounds(preferences, false)
        assertFalse(appSoundsOn(preferences))
        assertEquals(false, preferences.values["appSounds"])

        setAppSounds(preferences, true)
        assertTrue(appSoundsOn(preferences))
    }

    @Test
    fun `the app's sounds and the midnight notice are chosen apart`() {
        val preferences = MemoryPreferences()

        setAppSounds(preferences, false)
        assertTrue(midnightSoundOn(preferences))

        setMidnightSound(preferences, false)
        setAppSounds(preferences, true)
        assertFalse(midnightSoundOn(preferences))
        assertTrue(appSoundsOn(preferences))
    }
}
