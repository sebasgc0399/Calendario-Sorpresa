package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The daily ritual's memory on the device, per person ("guardado en el dispositivo por persona"). */
class RitualSeenTest {

    private val today = LocalDate.of(2026, 12, 9)

    @Test
    fun `the last ritual day is the person's, not the partner's`() {
        val memory = RitualSeen(MemoryPreferences())
        assertNull(memory.lastRitual("ana"))
        memory.markRitual("ana", today)
        assertEquals(today, memory.lastRitual("ana"))
        assertNull(memory.lastRitual("luis"))
    }

    @Test
    fun `the last count seen is kept per person and per calendar`() {
        val memory = RitualSeen(MemoryPreferences())
        assertNull(memory.lastCount("ana", "cal-1"))
        memory.saveCount("ana", "cal-1", 16)
        memory.saveCount("ana", "cal-2", 40)
        memory.saveCount("ana", "cal-1", 15)
        assertEquals(15L, memory.lastCount("ana", "cal-1"))
        assertEquals(40L, memory.lastCount("ana", "cal-2"))
        assertNull(memory.lastCount("luis", "cal-1"))
    }

    @Test
    fun `an unreadable day reads as no ritual yet`() {
        val preferences = MemoryPreferences()
        preferences.edit().putString("ritual_day_ana", "ayer").apply()
        assertNull(RitualSeen(preferences).lastRitual("ana"))
    }
}
