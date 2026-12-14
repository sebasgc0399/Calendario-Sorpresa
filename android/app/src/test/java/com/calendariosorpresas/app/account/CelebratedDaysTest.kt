package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.account.CelebratedDay.ENGINEERS
import com.calendariosorpresas.app.account.CelebratedDay.MENS
import com.calendariosorpresas.app.account.CelebratedDay.MOTHERS
import com.calendariosorpresas.app.account.CelebratedDay.WOMENS
import com.calendariosorpresas.app.account.DatesCountry.COLOMBIA
import com.calendariosorpresas.app.account.DatesCountry.MEXICO
import com.calendariosorpresas.app.calendar.PersonalDay
import com.calendariosorpresas.app.calendar.PersonalDay.ENGINEERS_DAY_CO
import com.calendariosorpresas.app.calendar.PersonalDay.ENGINEERS_DAY_MX
import com.calendariosorpresas.app.calendar.PersonalDay.MENS_DAY_CO
import com.calendariosorpresas.app.calendar.PersonalDay.MENS_DAY_MX
import com.calendariosorpresas.app.calendar.PersonalDay.MOTHERS_DAY_CO
import com.calendariosorpresas.app.calendar.PersonalDay.MOTHERS_DAY_MX
import com.calendariosorpresas.app.calendar.PersonalDay.WOMENS_DAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * «Días que celebras» (special-day-names S9, answer 110): the row's summary,
 * the page's switches and their dates by country, the country read from the
 * member's ids, and what each change writes, or puts back when it fails.
 */
class CelebratedDaysTest {

    /** [name] with no-break spaces between its words, as the summary shows it. */
    private fun glued(name: String) = name.replace(' ', ' ')

    // ── The row's summary ──

    @Test
    fun `with nothing marked the row has no summary`() {
        assertNull(celebratedDaysSummary(emptyList()))
    }

    @Test
    fun `one day marked is its full name`() {
        assertEquals(glued("Día de la Madre"), celebratedDaysSummary(listOf(MOTHERS_DAY_MX)))
        assertEquals(glued("Día del Hombre"), celebratedDaysSummary(listOf(MENS_DAY_CO)))
    }

    @Test
    fun `three days marked read in the page's order, joined by a comma`() {
        // Stored in PersonalDay's order, the engineers' day before the mothers': the page puts the mothers' first.
        assertEquals(
            listOf("Día de la Mujer", "Día de la Madre", "Día del Ingeniero").joinToString(", ", transform = ::glued),
            celebratedDaysSummary(listOf(WOMENS_DAY, ENGINEERS_DAY_CO, MOTHERS_DAY_CO)),
        )
        assertEquals(
            listOf("Día de la Mujer", "Día de la Madre").joinToString(", ", transform = ::glued),
            celebratedDaysSummary(listOf(WOMENS_DAY, MOTHERS_DAY_MX)),
        )
    }

    @Test
    fun `the summary wraps only between names, never inside one (UX 1-1-0 item e)`() {
        val summary = checkNotNull(celebratedDaysSummary(listOf(MENS_DAY_CO, MOTHERS_DAY_CO, ENGINEERS_DAY_CO)))
        // The only breakable spaces are the ones after the commas.
        assertEquals(listOf("Día del Hombre,", "Día de la Madre,", "Día del Ingeniero"), summary.split(' '))
    }

    // ── The page ──

    @Test
    fun `the page asks in the approved words`() {
        assertEquals("Días que celebras", CELEBRATED_DAYS_ENTRY)
        assertEquals(
            "Marca los que celebras. Cada uno será un día especial en el calendario que te arma tu pareja.",
            CELEBRATED_DAYS_INTRO,
        )
        assertEquals("¿De qué país son tus fechas?", DATES_COUNTRY_QUESTION)
        assertEquals(listOf("Colombia", "México"), DatesCountry.entries.map(DatesCountry::label))
        assertEquals("No se pudo guardar. Revisa tu conexión.", CELEBRATED_DAYS_SAVE_FAILED)
    }

    @Test
    fun `the switches are the four days in the page's fixed order`() {
        assertEquals(
            listOf("Día de la Mujer", "Día del Hombre", "Día de la Madre", "Día del Ingeniero"),
            CelebratedDay.entries.map(CelebratedDay::title),
        )
    }

    @Test
    fun `each switch's date line follows the country`() {
        assertEquals(
            listOf("8 de marzo", "19 de marzo", "Segundo domingo de mayo", "17 de agosto"),
            CelebratedDay.entries.map { celebratedDateLine(it, COLOMBIA) },
        )
        assertEquals(
            listOf("8 de marzo", "19 de noviembre", "10 de mayo", "1 de julio"),
            CelebratedDay.entries.map { celebratedDateLine(it, MEXICO) },
        )
    }

    // ── The country ──

    @Test
    fun `the country is read from the member's ids`() {
        assertEquals(COLOMBIA, datesCountry(listOf(MENS_DAY_CO), region = "MX"))
        assertEquals(COLOMBIA, datesCountry(listOf(WOMENS_DAY, MOTHERS_DAY_CO), region = "MX"))
        assertEquals(MEXICO, datesCountry(listOf(WOMENS_DAY, ENGINEERS_DAY_MX), region = "CO"))
        assertEquals(MEXICO, datesCountry(listOf(MOTHERS_DAY_MX), region = null))
    }

    @Test
    fun `with no day whose date differs, the phone's region decides, otherwise Colombia`() {
        assertEquals(COLOMBIA, datesCountry(emptyList(), region = "CO"))
        assertEquals(MEXICO, datesCountry(emptyList(), region = "MX"))
        assertEquals(COLOMBIA, datesCountry(emptyList(), region = "US"))
        assertEquals(COLOMBIA, datesCountry(emptyList(), region = null))
        // The women's day is the same in both: it says nothing about the country.
        assertEquals(MEXICO, datesCountry(listOf(WOMENS_DAY), region = "MX"))
        assertEquals(COLOMBIA, datesCountry(listOf(WOMENS_DAY), region = "AR"))
    }

    // ── The ids ──

    @Test
    fun `each switch marks its day's id in the chosen country`() {
        assertEquals(listOf(WOMENS_DAY, MENS_DAY_CO, MOTHERS_DAY_CO, ENGINEERS_DAY_CO), CelebratedDay.entries.map { it.personalDay(COLOMBIA) })
        assertEquals(listOf(WOMENS_DAY, MENS_DAY_MX, MOTHERS_DAY_MX, ENGINEERS_DAY_MX), CelebratedDay.entries.map { it.personalDay(MEXICO) })
    }

    @Test
    fun `the switches on make the member's list, in the stored order`() {
        val all = CelebratedDay.entries.toSet()
        assertEquals(listOf(WOMENS_DAY, MENS_DAY_CO, ENGINEERS_DAY_CO, MOTHERS_DAY_CO), personalDaysOf(all, COLOMBIA))
        assertEquals(listOf(WOMENS_DAY, MENS_DAY_MX, ENGINEERS_DAY_MX, MOTHERS_DAY_MX), personalDaysOf(all, MEXICO))
        assertEquals(emptyList<PersonalDay>(), personalDaysOf(emptySet(), MEXICO))
    }

    @Test
    fun `the switches on are read from the ids, whichever country's`() {
        assertEquals(setOf(MENS, MOTHERS), celebratedOf(listOf(MENS_DAY_MX, MOTHERS_DAY_CO)))
        assertEquals(setOf(WOMENS, ENGINEERS), celebratedOf(listOf(WOMENS_DAY, ENGINEERS_DAY_MX)))
        assertEquals(emptySet<CelebratedDay>(), celebratedOf(emptyList()))
    }

    @Test
    fun `the page opens on the member's days and the country they follow`() {
        val opened = CelebratedDaysChoice.opened(listOf(WOMENS_DAY, MENS_DAY_MX), region = "CO")
        assertEquals(MEXICO, opened.country)
        assertEquals(setOf(WOMENS, MENS), opened.marked)
        assertNull(opened.problem)
        assertEquals(COLOMBIA, CelebratedDaysChoice.opened(emptyList(), region = "CO").country)
    }

    // ── The saves ──

    /** The page's writes, each the member's whole list, and how each one would fail. */
    private class Writes {
        val lists = mutableListOf<List<PersonalDay>>()
        val failures = mutableListOf<() -> Unit>()
        val save: PersonalDaysSave = { days, onFailed ->
            lists += days
            failures += onFailed
        }
    }

    @Test
    fun `each switch saves the member's whole list at once, in one write`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(COLOMBIA, setOf(WOMENS))
        choice.set(MOTHERS, on = true, writes.save)
        assertEquals(setOf(WOMENS, MOTHERS), choice.marked)
        assertEquals(listOf(listOf(WOMENS_DAY, MOTHERS_DAY_CO)), writes.lists)
        choice.set(WOMENS, on = false, writes.save)
        assertEquals(setOf(MOTHERS), choice.marked)
        // The last one off writes the empty list, which clears the member's entry.
        choice.set(MOTHERS, on = false, writes.save)
        assertEquals(listOf(listOf(WOMENS_DAY, MOTHERS_DAY_CO), listOf(MOTHERS_DAY_CO), emptyList()), writes.lists)
    }

    @Test
    fun `each of the four switches writes its own day in the chosen country`() {
        val expected = mapOf(
            COLOMBIA to listOf(WOMENS_DAY, MENS_DAY_CO, MOTHERS_DAY_CO, ENGINEERS_DAY_CO),
            MEXICO to listOf(WOMENS_DAY, MENS_DAY_MX, MOTHERS_DAY_MX, ENGINEERS_DAY_MX),
        )
        expected.forEach { (country, days) ->
            CelebratedDay.entries.zip(days).forEach { (day, id) ->
                val writes = Writes()
                CelebratedDaysChoice(country, emptySet()).set(day, on = true, writes.save)
                assertEquals(listOf(listOf(id)), writes.lists)
            }
        }
    }

    @Test
    fun `a switch that already reads so writes nothing`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(MEXICO, setOf(MENS))
        choice.set(MENS, on = true, writes.save)
        choice.set(WOMENS, on = false, writes.save)
        assertEquals(setOf(MENS), choice.marked)
        assertEquals(emptyList<List<PersonalDay>>(), writes.lists)
    }

    @Test
    fun `changing the country rewrites the days whose date differs, in one write`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(COLOMBIA, setOf(WOMENS, MENS, MOTHERS))
        choice.choose(MEXICO, writes.save)
        assertEquals(MEXICO, choice.country)
        assertEquals(setOf(WOMENS, MENS, MOTHERS), choice.marked)
        assertEquals(listOf(listOf(WOMENS_DAY, MENS_DAY_MX, MOTHERS_DAY_MX)), writes.lists)
        choice.choose(COLOMBIA, writes.save)
        assertEquals(listOf(WOMENS_DAY, MENS_DAY_CO, MOTHERS_DAY_CO), writes.lists.last())
        assertEquals(2, writes.lists.size)
    }

    @Test
    fun `changing the country with no day whose date differs writes nothing`() {
        val writes = Writes()
        val none = CelebratedDaysChoice(COLOMBIA, emptySet())
        none.choose(MEXICO, writes.save)
        assertEquals(MEXICO, none.country)
        // Only the women's day, the same in both countries.
        val womens = CelebratedDaysChoice(COLOMBIA, setOf(WOMENS))
        womens.choose(MEXICO, writes.save)
        assertEquals(MEXICO, womens.country)
        // The country already chosen.
        CelebratedDaysChoice(MEXICO, setOf(MENS)).choose(MEXICO, writes.save)
        assertEquals(emptyList<List<PersonalDay>>(), writes.lists)
        // A switch afterwards writes the chosen country's day.
        none.set(ENGINEERS, on = true, writes.save)
        assertEquals(listOf(listOf(ENGINEERS_DAY_MX)), writes.lists)
    }

    @Test
    fun `a failed switch goes back and says so, until the next save`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(COLOMBIA, setOf(WOMENS))
        choice.set(MENS, on = true, writes.save)
        writes.failures.single()()
        assertEquals(setOf(WOMENS), choice.marked)
        assertEquals("No se pudo guardar. Revisa tu conexión.", choice.problem)
        choice.set(MOTHERS, on = true, writes.save)
        assertNull(choice.problem)
        // One switched off comes back on.
        choice.set(WOMENS, on = false, writes.save)
        writes.failures.last()()
        assertEquals(setOf(WOMENS, MOTHERS), choice.marked)
    }

    @Test
    fun `a failed country change goes back and says so`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(COLOMBIA, setOf(MENS))
        choice.choose(MEXICO, writes.save)
        writes.failures.single()()
        assertEquals(COLOMBIA, choice.country)
        assertEquals(setOf(MENS), choice.marked)
        assertEquals("No se pudo guardar. Revisa tu conexión.", choice.problem)
    }

    @Test
    fun `a failed switch puts back its own control only`() {
        val writes = Writes()
        val choice = CelebratedDaysChoice(COLOMBIA, emptySet())
        choice.set(MENS, on = true, writes.save)
        choice.set(MOTHERS, on = true, writes.save)
        // The first write fails after another switch was turned on: that one stays on.
        writes.failures.first()()
        assertEquals(setOf(MOTHERS), choice.marked)
        assertEquals("No se pudo guardar. Revisa tu conexión.", choice.problem)
    }
}
