package com.calendariosorpresas.app.ui.almanac

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** SharedPreferences in memory; like Android's, it hands out the stored set itself. */
internal class MemoryPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = values.toMap()
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) =
        values[key] as MutableSet<String>? ?: defValues

    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val pending = mutableMapOf<String, Any?>()
        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values?.toMutableSet() }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun remove(key: String) = apply { pending[key] = null }
        override fun clear() = apply { values.keys.forEach { pending[it] = null } }
        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            pending.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
        }
    }
}

class PencilSeenTest {

    private val day = LocalDate.of(2026, 12, 7)

    @Test
    fun `a mark is seen by the person who saw it, not by the partner`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.markSeen("ana", MarkIds.grid("cal-1", day))
        assertEquals(setOf("cuadricula/cal-1/2026-12-07"), seen.snapshot("ana"))
        assertEquals(emptySet<String>(), seen.snapshot("luis"))
    }

    @Test
    fun `a snapshot keeps what was seen when it was taken`() {
        val seen = PencilSeen(MemoryPreferences())
        seen.markSeen("ana", "deuda/2026-12-06")
        val entry = seen.snapshot("ana")
        seen.markSeen("ana", "deuda/2026-12-07")
        assertEquals(setOf("deuda/2026-12-06"), entry)
        assertEquals(setOf("deuda/2026-12-06", "deuda/2026-12-07"), seen.snapshot("ana"))
    }

    @Test
    fun `marking leaves the set the preferences handed out untouched`() {
        val preferences = MemoryPreferences()
        val seen = PencilSeen(preferences)
        seen.markSeen("ana", "deuda/2026-12-06")
        val stored = preferences.getStringSet("pencil_seen_ana", null)!!
        seen.markSeen("ana", "deuda/2026-12-07")
        assertEquals(setOf("deuda/2026-12-06"), stored)
    }

    @Test
    fun `pruning drops the marks that no longer exist`() {
        val seen = PencilSeen(MemoryPreferences())
        listOf("deuda/2026-12-05", "deuda/2026-12-06", "cuadricula/cal-1/2026-12-07").forEach { seen.markSeen("ana", it) }
        seen.prune("ana") { !it.startsWith("deuda/") }
        assertEquals(setOf("cuadricula/cal-1/2026-12-07"), seen.snapshot("ana"))
    }

    @Test
    fun `once the card is known, the debt X no longer on it are pruned and nothing else`() {
        val onCard = setOf("deuda/2026-12-07")
        assertTrue(keepsSeenMark("deuda/2026-12-07", onCard))
        assertFalse(keepsSeenMark("deuda/2026-11-20", onCard))
        assertFalse(keepsSeenMark("deuda/2026-12-07", emptySet()))
        assertTrue(keepsSeenMark("cuadricula/cal-1/2026-12-07", emptySet()))
        assertTrue(keepsSeenMark("casilla/ana/2026-12-07", emptySet()))
        // While the card is not known, nothing goes.
        assertTrue(keepsSeenMark("deuda/2026-11-20", null))
    }

    @Test
    fun `keeping the debt card prunes as before and records whose debt the seen X are`() {
        val seen = PencilSeen(MemoryPreferences())
        val debt = Instant.parse("2026-12-08T05:00:00Z")
        listOf("deuda/2026-11-20", "deuda/2026-12-07", "cuadricula/cal-1/2026-12-07").forEach { seen.markSeen("ana", it) }
        assertNull(seen.debtOfSeenX("ana"))
        seen.keepDebtCard("ana", setOf("deuda/2026-12-07"), debt)
        assertEquals(setOf("deuda/2026-12-07", "cuadricula/cal-1/2026-12-07"), seen.snapshot("ana"))
        assertEquals(debt, seen.debtOfSeenX("ana"))
        assertNull(seen.debtOfSeenX("luis"))
        // Owing nothing: every debt X goes, and so does the record.
        seen.keepDebtCard("ana", emptySet(), null)
        assertEquals(setOf("cuadricula/cal-1/2026-12-07"), seen.snapshot("ana"))
        assertNull(seen.debtOfSeenX("ana"))
    }

    @Test
    fun `mark ids follow the x-lapiz conventions`() {
        assertEquals("cuadricula/cal-1/2026-12-07", MarkIds.grid("cal-1", day))
        assertEquals("deuda/2026-12-07", MarkIds.debt(day))
        assertEquals("casilla/ana/2026-12-07", MarkIds.box("ana", day))
    }
}
