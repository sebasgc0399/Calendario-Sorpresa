package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.calendar.CoupleDates
import com.calendariosorpresas.app.couple.MAX_ANNIVERSARY_NAME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay

/**
 * The name page of the couple's own dates (special-day-names S6, answers
 * 102-104): its texts, what the field keeps of each edit, its counter, what it
 * opens with, when a rename's «Guardar» saves, and how the page is kept.
 */
class DateNameTest {

    private val july9 = MonthDay.of(7, 9)
    private val december4 = MonthDay.of(12, 4)
    private val named = CoupleDates(anniversaries = listOf(july9, december4), anniversaryNames = mapOf(july9 to "Nos conocimos"))

    // ── The texts (answer 104) ──

    @Test
    fun `the name page's texts are answer 104, word for word`() {
        assertEquals("Fecha especial", DATE_NAME_TITLE)
        assertEquals("¿Cómo se llama esta fecha?", DATE_NAME_QUESTION)
        assertEquals("Aniversario", DATE_NAME_PLACEHOLDER)
        assertEquals("Si lo dejas vacío, será «Aniversario».", DATE_NAME_HELPER)
        assertEquals("Elegir el día", CHOOSE_DAY)
        assertEquals("Guardar", RENAME_SAVE)
        assertEquals("No se pudo guardar. Revisa tu conexión.", RENAME_FAILED)
    }

    // ── The field: one line, at most 30 code points ──

    @Test
    fun `typing under the limit keeps the text as typed`() {
        assertEquals(NameFieldEdit("Boda", 4), nameFieldEdit("Bod", "Boda"))
        assertEquals(NameFieldEdit("", 0), nameFieldEdit("Boda", ""))
    }

    @Test
    fun `a paste that would pass 30 stops at 30`() {
        val edit = nameFieldEdit("a".repeat(25), "a".repeat(25) + "bcdefghij")
        assertEquals(NameFieldEdit("a".repeat(25) + "bcdef", 30), edit)
        assertEquals("30/30", nameCounter(edit.text))
    }

    @Test
    fun `typing at 30 changes nothing`() {
        val full = "a".repeat(MAX_ANNIVERSARY_NAME)
        assertEquals(NameFieldEdit(full, 30), nameFieldEdit(full, full + "b"))
        // Typed in the middle, the text after it stays: the new letter is what does not fit.
        assertEquals(NameFieldEdit(full, 10), nameFieldEdit(full, "a".repeat(10) + "b" + "a".repeat(20)))
    }

    @Test
    fun `a paste in the middle keeps the text after it and takes what fits`() {
        val before = "a".repeat(10) + "z".repeat(10)
        assertEquals(
            NameFieldEdit("a".repeat(10) + "0123456789" + "z".repeat(10), 20),
            nameFieldEdit(before, "a".repeat(10) + "0123456789AB" + "z".repeat(10)),
        )
    }

    @Test
    fun `a pasted line break becomes a space`() {
        assertEquals(NameFieldEdit("Nos conocimos", 13), nameFieldEdit("", "Nos\nconocimos"))
        assertEquals(NameFieldEdit("Nos conocimos", 13), nameFieldEdit("", "Nos\r\nconocimos"))
        assertEquals(NameFieldEdit("Nos conocimos", 13), nameFieldEdit("", "Nos\rconocimos"))
        assertEquals(NameFieldEdit("Boda ", 5), nameFieldEdit("Boda", "Boda\n"))
        // Every Unicode line break, not only \n and \r: U+000B, U+000C, U+0085, U+2028 and U+2029.
        listOf("\u000B", "\u000C", "\u0085", " ", " ").forEach { lineBreak ->
            assertEquals(NameFieldEdit("Nos conocimos", 13), nameFieldEdit("", "Nos${lineBreak}conocimos"))
        }
    }

    @Test
    fun `the limit counts code points and never splits a surrogate pair`() {
        val almost = "a".repeat(29)
        // An emoji is one code point, two chars: it still fits at 29.
        assertEquals(NameFieldEdit("$almost😀", 31), nameFieldEdit(almost, "$almost😀"))
        // Two do not: the first stays whole, the second goes whole.
        assertEquals(NameFieldEdit("$almost😀", 31), nameFieldEdit(almost, "$almost😀😀"))
        assertEquals(NameFieldEdit("${"a".repeat(28)}b😀", 31), nameFieldEdit("a".repeat(28), "${"a".repeat(28)}b😀😀"))
        // At 30, an emoji changes nothing.
        assertEquals(NameFieldEdit("$almost😀", 31), nameFieldEdit("$almost😀", "$almost😀😀"))
        // 30 emoji are 30 code points, 60 chars: they fill the field, and a 31st does not fit.
        val emoji = "😀".repeat(30)
        assertEquals(NameFieldEdit(emoji, 60), nameFieldEdit("", emoji))
        assertEquals("30/30", nameCounter(emoji))
        assertEquals(NameFieldEdit(emoji, 60), nameFieldEdit("", "$emoji😀"))
    }

    @Test
    fun `the counter shows the code points typed, always`() {
        assertEquals("0/30", nameCounter(""))
        assertEquals("4/30", nameCounter("Boda"))
        assertEquals("1/30", nameCounter("😀"))
        assertEquals("30/30", nameCounter("a".repeat(30)))
    }

    // ── What the page opens with ──

    @Test
    fun `a rename opens on the custom name, or empty with the placeholder for the default one`() {
        assertEquals("Nos conocimos", renameInitial(named, july9))
        assertEquals("", renameInitial(named, december4))
    }

    @Test
    fun `while adding, the page that follows reads the typed name as it is stored, or «Aniversario»`() {
        assertEquals("Nuestra boda", nameOrDefault("  Nuestra   boda "))
        assertEquals("Aniversario", nameOrDefault(""))
        assertEquals("Aniversario", nameOrDefault("   "))
        assertEquals("Aniversario", nameOrDefault("aniversario"))
    }

    // ── A rename's «Guardar» ──

    @Test
    fun `«Guardar» saves only when the saved name would change`() {
        assertTrue(renameSaves(named, july9, "Nuestra boda"))
        assertTrue(renameSaves(named, december4, "Boda"))
        // Emptied, or typed as «Aniversario»: the custom name goes.
        assertTrue(renameSaves(named, july9, ""))
        assertTrue(renameSaves(named, july9, "ANIVERSARIO"))
        // The same name, as stored.
        assertFalse(renameSaves(named, july9, " Nos   conocimos "))
        assertFalse(renameSaves(named, december4, ""))
        assertFalse(renameSaves(named, december4, "Aniversario"))
        // The date was removed meanwhile.
        assertFalse(renameSaves(named, MonthDay.of(1, 15), "Boda"))
    }

    // ── Keeping the page ──

    @Test
    fun `the name page is kept by its key and comes back the same`() {
        listOf(DateNaming.Add, DateNaming.Rename(july9), DateNaming.Rename(MonthDay.of(2, 29))).forEach { naming ->
            assertEquals(naming, namingFromKey(namingKey(naming)))
        }
        assertNull(namingFromKey(null))
        assertNull(namingFromKey("rename:--02-30"))
        assertNull(namingFromKey("elsewhere"))
    }
}
