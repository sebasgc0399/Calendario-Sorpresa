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
}
