package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.calendar.CoupleDates
import com.calendariosorpresas.app.calendar.PersonalDay
import com.calendariosorpresas.app.couple.Anniversaries
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.MAX_ANNIVERSARIES
import com.calendariosorpresas.app.couple.coupleSettingsWrite
import com.calendariosorpresas.app.ui.picker.PickerGeometry
import com.calendariosorpresas.app.ui.picker.PickerMode
import com.calendariosorpresas.app.ui.picker.PickerSize
import com.calendariosorpresas.app.ui.picker.PickerView
import com.calendariosorpresas.app.ui.picker.ResultLayout
import com.calendariosorpresas.app.ui.picker.initialView
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay
import kotlin.math.hypot

/**
 * «Tu cuenta»'s date rows and their pages (U2.5, U2.6; A17-A19 and T40 in
 * selector-cumple's SPEC): which rows show and in what order, what they say,
 * which page each opens and how its picker starts, the anniversaries' list
 * after an add, a change and «Quitar», and the rows' icon.
 */
class AccountDatesTest {

    private val april7 = MonthDay.of(4, 7)
    private val november3 = MonthDay.of(11, 3)
    private val july9 = MonthDay.of(7, 9)
    private val december4 = MonthDay.of(12, 4)
    private val january15 = MonthDay.of(1, 15)

    private fun ledger(dates: CoupleDates) = Ledger(
        coupleId = "couple",
        memberUids = listOf("dev", "partner"),
        payAccounts = emptyMap(),
        debtAmount = null,
        xCounts = emptyMap(),
        debts = emptyMap(),
        dates = dates,
    )

    private val both = mapOf("dev" to november3, "partner" to april7)

    /** «Días que celebras» with nothing marked. */
    private val noneCelebrated = DateRow.CelebratedDays(emptyList())

    // ── The rows ──

    @Test
    fun `the rows are the own birthday, the days celebrated, each anniversary by month and day, then «Agregar fecha especial»`() {
        val one = ledger(CoupleDates(birthdays = both, anniversaries = listOf(december4)))
        assertEquals(
            listOf(DateRow.Birthday(april7), noneCelebrated, DateRow.Anniversary(december4), DateRow.AddAnniversary),
            dateRows(one, uid = "partner"),
        )
        // Each member sees their own birthday, never the partner's.
        assertEquals(DateRow.Birthday(november3), dateRows(one, uid = "dev").first())
    }

    @Test
    fun `the anniversaries show sorted by month and day, and «Agregar fecha especial» only while fewer than two`() {
        // Stored out of order: the rows still read July before December.
        val two = ledger(CoupleDates(birthdays = both, anniversaries = listOf(december4, july9)))
        assertEquals(
            listOf(DateRow.Birthday(april7), noneCelebrated, DateRow.Anniversary(july9), DateRow.Anniversary(december4), DateRow.AnniversaryCap),
            dateRows(two, uid = "partner"),
        )
        assertEquals(2, MAX_ANNIVERSARIES)
        val none = ledger(CoupleDates(birthdays = both))
        assertEquals(listOf(DateRow.Birthday(april7), noneCelebrated, DateRow.AddAnniversary), dateRows(none, uid = "partner"))
    }

    @Test
    fun `with two dates «Agregar fecha especial» gives way to a muted line, and removing one brings it back (answer 112)`() {
        val two = ledger(CoupleDates(birthdays = both, anniversaries = listOf(july9, december4)))
        val rows = dateRows(two, uid = "dev")
        assertEquals(DateRow.AnniversaryCap, rows.last())
        assertFalse(DateRow.AddAnniversary in rows)
        // Its words, verbatim; a line, not a button: no summary, no icon, no page.
        assertEquals("Pueden tener hasta 2 fechas especiales.", dateRowTitle(DateRow.AnniversaryCap))
        assertNull(dateRowSummary(DateRow.AnniversaryCap))
        assertNull(dateRowIcon(DateRow.AnniversaryCap))
        assertNull(pageOf(DateRow.AnniversaryCap))
        // One date left: the row is back, and the line is gone.
        val one = ledger(CoupleDates(birthdays = both, anniversaries = listOf(december4)))
        assertEquals(DateRow.AddAnniversary, dateRows(one, uid = "dev").last())
        assertFalse(DateRow.AnniversaryCap in dateRows(one, uid = "dev"))
    }

    @Test
    fun `a member with no saved birthday still gets the birthday row, with no date`() {
        val noBirthday = ledger(CoupleDates(birthdays = mapOf("dev" to november3)))
        assertEquals(listOf(DateRow.Birthday(null), noneCelebrated, DateRow.AddAnniversary), dateRows(noBirthday, uid = "partner"))
    }

    @Test
    fun `«Días que celebras» goes right under «Tu cumpleaños», before the couple's dates`() {
        val dates = CoupleDates(
            birthdays = both,
            anniversaries = listOf(december4, july9),
            anniversaryNames = mapOf(july9 to "Nos conocimos"),
            personalDays = mapOf("partner" to listOf(PersonalDay.WOMENS_DAY, PersonalDay.MOTHERS_DAY_CO)),
        )
        val rows = dateRows(ledger(dates), uid = "partner")
        assertEquals(
            listOf(
                DateRow.Birthday(april7),
                DateRow.CelebratedDays(listOf(PersonalDay.WOMENS_DAY, PersonalDay.MOTHERS_DAY_CO)),
                DateRow.Anniversary(july9, "Nos conocimos"),
                DateRow.Anniversary(december4),
                DateRow.AnniversaryCap,
            ),
            rows,
        )
        assertEquals(
            listOf("Tu cumpleaños", "Días que celebras", "Nos conocimos", "Aniversario", "Pueden tener hasta 2 fechas especiales."),
            rows.map(::dateRowTitle),
        )
        assertEquals(
            listOf("7 de abril", "Día de la Mujer, Día de la Madre", "9 de julio", "4 de diciembre", null),
            rows.map(::dateRowSummary),
        )
        // Its page, in place like the others', with the dates' month sheet.
        assertEquals(AccountPage.CelebratedDays, pageOf(rows[1]))
        assertEquals(DateIcon.SHEET, dateRowIcon(rows[1]))
        // The home list keeps that order, before the entries.
        assertEquals(
            rows.map(HomeRow::Date) + HomeRow.Entry(AccountEntry.NOTICES),
            homeRows(rows, listOf(AccountEntry.NOTICES)),
        )
    }

    @Test
    fun `«Días que celebras» lists the person's own marks, never the partner's`() {
        val dates = CoupleDates(birthdays = both, personalDays = mapOf("dev" to listOf(PersonalDay.MENS_DAY_CO)))
        val partner = dateRows(ledger(dates), uid = "partner")
        assertEquals(noneCelebrated, partner[1])
        // Nothing marked: the row has no summary.
        assertNull(dateRowSummary(partner[1]))
        assertEquals("Día del Hombre", dateRowSummary(dateRows(ledger(dates), uid = "dev")[1]))
    }

    @Test
    fun `without a couple of two there are no date rows`() {
        // The ledger's listener gives only a complete couple: no ledger, nowhere to store the dates.
        assertEquals(emptyList<DateRow>(), dateRows(null, uid = "dev"))
    }

    @Test
    fun `the rows' titles are the approved texts`() {
        assertEquals("Tu cumpleaños", dateRowTitle(DateRow.Birthday(april7)))
        assertEquals("Tu cumpleaños", dateRowTitle(DateRow.Birthday(null)))
        assertEquals("Aniversario", dateRowTitle(DateRow.Anniversary(december4)))
        // Answer 103, which replaces 85.
        assertEquals("Agregar fecha especial", dateRowTitle(DateRow.AddAnniversary))
    }

    @Test
    fun `a date's row is titled by its name, «Aniversario» with none, over its date`() {
        val dates = CoupleDates(
            birthdays = both,
            anniversaries = listOf(december4, july9),
            anniversaryNames = mapOf(july9 to "El día que nos conocimos"),
        )
        val rows = dateRows(ledger(dates), uid = "partner").filterIsInstance<DateRow.Anniversary>()
        assertEquals(
            listOf(
                DateRow.Anniversary(july9, "El día que nos conocimos"),
                DateRow.Anniversary(december4, "Aniversario"),
            ),
            rows,
        )
        assertEquals("El día que nos conocimos", dateRowTitle(rows[0]))
        assertEquals("9 de julio", dateRowSummary(rows[0]))
        assertEquals("Aniversario", dateRowTitle(rows[1]))
        assertEquals("4 de diciembre", dateRowSummary(rows[1]))
        // The row opens its date's page, whatever its name.
        assertEquals(AccountPage.Anniversary(july9), pageOf(rows[0]))
    }

    @Test
    fun `a date row's secondary text is its date, «7 de abril»`() {
        assertEquals("7 de abril", dateRowSummary(DateRow.Birthday(april7)))
        assertEquals("4 de diciembre", dateRowSummary(DateRow.Anniversary(december4)))
        // 29 February can be chosen (83 A), and reads as itself.
        assertEquals("29 de febrero", dateRowSummary(DateRow.Birthday(MonthDay.of(2, 29))))
        assertEquals("29 de febrero", dateRowSummary(DateRow.Anniversary(MonthDay.of(2, 29))))
        // Nothing saved, and «Agregar fecha especial»: no secondary text.
        assertNull(dateRowSummary(DateRow.Birthday(null)))
        assertNull(dateRowSummary(DateRow.AddAnniversary))
    }

    @Test
    fun `the date rows open the home list, before «Avisos» and the other entries`() {
        val dates = listOf(DateRow.Birthday(april7), DateRow.AddAnniversary)
        val entries = listOf(AccountEntry.NOTICES, AccountEntry.COLORS, AccountEntry.LEDGER, AccountEntry.ALBUM)
        assertEquals(
            listOf(
                HomeRow.Date(DateRow.Birthday(april7)),
                HomeRow.Date(DateRow.AddAnniversary),
                HomeRow.Entry(AccountEntry.NOTICES),
                HomeRow.Entry(AccountEntry.COLORS),
                HomeRow.Entry(AccountEntry.LEDGER),
                HomeRow.Entry(AccountEntry.ALBUM),
            ),
            homeRows(dates, entries),
        )
    }

    @Test
    fun `with no date rows the home list is the entries as before`() {
        val entries = listOf(AccountEntry.NOTICES, AccountEntry.ALBUM)
        assertEquals(entries.map(HomeRow::Entry), homeRows(emptyList(), entries))
    }

    // ── The pages ──

    @Test
    fun `each row opens its own page`() {
        assertEquals(AccountPage.Birthday, pageOf(DateRow.Birthday(april7)))
        assertEquals(AccountPage.Birthday, pageOf(DateRow.Birthday(null)))
        assertEquals(AccountPage.Anniversary(december4), pageOf(DateRow.Anniversary(december4)))
        // «Agregar fecha especial» is the anniversary page with no date yet.
        assertEquals(AccountPage.Anniversary(null), pageOf(DateRow.AddAnniversary))
    }

    @Test
    fun `the birthday page asks its question and starts on the saved result`() {
        val saved = datePicker(AccountPage.Birthday, april7)!!
        assertEquals("¿Cuál es tu cumpleaños?", saved.question)
        assertEquals(PickerMode.BIRTHDAY, saved.mode)
        assertEquals("--04-07", saved.value)
        assertEquals(PickerView.Result(april7), initialView(parsePickerDate(saved.value), saved.startOnResult))
        // Nothing saved: the month grid.
        val none = datePicker(AccountPage.Birthday, null)!!
        assertNull(none.value)
        assertEquals(PickerView.Grid, initialView(parsePickerDate(none.value), none.startOnResult))
    }

    @Test
    fun `an anniversary's page is titled «Aniversario» and starts on its result, with «Quitar»`() {
        val page = datePicker(AccountPage.Anniversary(december4), december4)!!
        assertEquals("Aniversario", page.question)
        assertEquals(PickerMode.ANNIVERSARY, page.mode)
        assertEquals("--12-04", page.value)
        assertEquals(PickerView.Result(december4), initialView(parsePickerDate(page.value), page.startOnResult))
    }

    @Test
    fun `«Agregar fecha especial» is the «Aniversario» page on the month grid, with no value`() {
        val page = datePicker(AccountPage.Anniversary(null), null)!!
        assertEquals("Aniversario", page.question)
        assertEquals(PickerMode.ANNIVERSARY, page.mode)
        assertNull(page.value)
        assertEquals(PickerView.Grid, initialView(parsePickerDate(page.value), page.startOnResult))
    }

    @Test
    fun `every date page shows its result as the hero page (B), whatever it opens on`() {
        listOf(
            datePicker(AccountPage.Birthday, april7)!!,
            datePicker(AccountPage.Birthday, null)!!,
            datePicker(AccountPage.Anniversary(december4), december4)!!,
            datePicker(AccountPage.Anniversary(null), null)!!,
        ).forEach { assertEquals(ResultLayout.HERO, it.resultLayout) }
        // The geometry account mode gets: the hero sheet, not P1 and P4's RESULT.
        val hero = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = datePicker(AccountPage.Birthday, april7)!!.resultLayout)
        assertEquals(246f, hero.result.bounds.width, 0f)
        assertEquals(163f, hero.result.bounds.height, 0f)
    }

    @Test
    fun `the home, the notices and the days celebrated have no picker`() {
        assertNull(datePicker(AccountPage.Home, april7))
        assertNull(datePicker(AccountPage.Notices, april7))
        assertNull(datePicker(AccountPage.CelebratedDays, april7))
    }

    @Test
    fun `a page is kept by its key and comes back the same`() {
        listOf(
            AccountPage.Home,
            AccountPage.Notices,
            AccountPage.Birthday,
            AccountPage.CelebratedDays,
            AccountPage.Anniversary(december4),
            AccountPage.Anniversary(MonthDay.of(2, 29)),
            AccountPage.Anniversary(null),
        ).forEach { page -> assertEquals(page, pageFromKey(pageKey(page))) }
        // Anything else is the home list.
        assertEquals(AccountPage.Home, pageFromKey("anniversary:--02-30"))
        assertEquals(AccountPage.Home, pageFromKey("elsewhere"))
    }

    @Test
    fun `a date page needs a couple of two, and falls back to the home list without one`() {
        assertEquals(AccountPage.Birthday, shownPage(AccountPage.Birthday, paired = true))
        assertEquals(AccountPage.Anniversary(null), shownPage(AccountPage.Anniversary(null), paired = true))
        assertEquals(AccountPage.Home, shownPage(AccountPage.Birthday, paired = false))
        assertEquals(AccountPage.Home, shownPage(AccountPage.Anniversary(december4), paired = false))
        // The days celebrated are stored on the couple too.
        assertEquals(AccountPage.CelebratedDays, shownPage(AccountPage.CelebratedDays, paired = true))
        assertEquals(AccountPage.Home, shownPage(AccountPage.CelebratedDays, paired = false))
        // The pages that need no couple stay as they were.
        assertEquals(AccountPage.Notices, shownPage(AccountPage.Notices, paired = false))
        assertEquals(AccountPage.Home, shownPage(AccountPage.Home, paired = false))
    }

    // ── Saving ──

    @Test
    fun `a new birthday is written, the same one is not`() {
        assertEquals(april7, birthdayWrite(saved = null, chosen = april7))
        assertEquals(november3, birthdayWrite(saved = april7, chosen = november3))
        assertNull(birthdayWrite(saved = april7, chosen = april7))
    }

    @Test
    fun `adding an anniversary writes the whole list, sorted`() {
        assertEquals(AnniversaryEdit.Write(listOf(december4)), anniversaryEdit(emptyList(), replacing = null, chosen = december4))
        assertEquals(
            AnniversaryEdit.Write(listOf(july9, december4)),
            anniversaryEdit(listOf(december4), replacing = null, chosen = july9),
        )
    }

    @Test
    fun `adding a date already saved writes nothing`() {
        assertEquals(AnniversaryEdit.Unchanged, anniversaryEdit(listOf(december4), replacing = null, chosen = december4))
    }

    @Test
    fun `a couple keeps at most two anniversaries`() {
        // The partner added the second one while this page was open.
        assertEquals(AnniversaryEdit.Full, anniversaryEdit(listOf(july9, december4), replacing = null, chosen = january15))
        // The date this page changes was removed meanwhile, and two others are kept.
        assertEquals(AnniversaryEdit.Full, anniversaryEdit(listOf(july9, december4), replacing = april7, chosen = january15))
    }

    @Test
    fun `changing an anniversary replaces it and keeps the list sorted`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(january15, july9)),
            anniversaryEdit(listOf(july9, december4), replacing = december4, chosen = january15),
        )
        assertEquals(
            AnniversaryEdit.Write(listOf(january15)),
            anniversaryEdit(listOf(december4), replacing = december4, chosen = january15),
        )
        // Choosing the same day again writes nothing.
        assertEquals(AnniversaryEdit.Unchanged, anniversaryEdit(listOf(july9, december4), replacing = july9, chosen = july9))
    }

    @Test
    fun `a change onto the other anniversary's date leaves one anniversary, never a duplicate`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(july9)),
            anniversaryEdit(listOf(july9, december4), replacing = december4, chosen = july9),
        )
    }

    @Test
    fun `«Quitar» removes that anniversary only`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(december4)),
            anniversaryEdit(listOf(july9, december4), replacing = july9, chosen = null),
        )
        assertEquals(AnniversaryEdit.Write(emptyList()), anniversaryEdit(listOf(december4), replacing = december4, chosen = null))
        // Already gone (the partner removed it): nothing to write.
        assertEquals(AnniversaryEdit.Unchanged, anniversaryEdit(listOf(december4), replacing = july9, chosen = null))
        // «Agregar fecha especial» left before a choice: nothing to remove.
        assertEquals(AnniversaryEdit.Unchanged, anniversaryEdit(listOf(december4), replacing = null, chosen = null))
    }

    @Test
    fun `every list written passes the couple's settings write as it is`() {
        val saved = listOf(july9, december4)
        val writes = listOf(
            anniversaryEdit(emptyList(), replacing = null, chosen = december4),
            anniversaryEdit(listOf(december4), replacing = null, chosen = july9),
            anniversaryEdit(saved, replacing = december4, chosen = january15),
            anniversaryEdit(saved, replacing = december4, chosen = july9),
            anniversaryEdit(saved, replacing = july9, chosen = null),
            anniversaryEdit(listOf(december4), replacing = december4, chosen = null),
        ).filterIsInstance<AnniversaryEdit.Write>()
        assertEquals(6, writes.size)
        writes.forEach { write ->
            val stored = coupleSettingsWrite("dev", anniversaries = Anniversaries(write.anniversaries, write.names))
            // Distinct and strictly ascending already: the write stores it unchanged.
            assertEquals(write.anniversaries.map(MonthDay::toString), stored["anniversaries"])
            assertTrue(write.anniversaries.zipWithNext().all { (a, b) -> a < b })
        }
    }

    // ── The dates' names (special-day-names S6, answers 102-105) ──

    private val named = mapOf(july9 to "Nos conocimos", december4 to "Boda")

    @Test
    fun `adding a date writes it with its typed name, in one write`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(july9, december4), mapOf(july9 to "El día que nos conocimos", december4 to "Boda")),
            anniversaryEdit(
                listOf(december4),
                replacing = null,
                chosen = july9,
                names = mapOf(december4 to "Boda"),
                newName = "  El día que  nos conocimos ",
            ),
        )
        // Left empty, or typed as «Aniversario»: no entry, the date reads «Aniversario».
        assertEquals(
            AnniversaryEdit.Write(listOf(december4), emptyMap()),
            anniversaryEdit(emptyList(), replacing = null, chosen = december4, newName = "aniversario"),
        )
    }

    @Test
    fun `a changed date keeps its name, and the other date keeps its own`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(january15, july9), mapOf(january15 to "Boda", july9 to "Nos conocimos")),
            anniversaryEdit(listOf(july9, december4), replacing = december4, chosen = january15, names = named),
        )
    }

    @Test
    fun `«Quitar» removes the date's name with it`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(december4), mapOf(december4 to "Boda")),
            anniversaryEdit(listOf(july9, december4), replacing = july9, chosen = null, names = named),
        )
    }

    @Test
    fun `a change onto the other date keeps the moved name, or the other's when it has none`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(july9), mapOf(july9 to "Boda")),
            anniversaryEdit(listOf(july9, december4), replacing = december4, chosen = july9, names = named),
        )
        assertEquals(
            AnniversaryEdit.Write(listOf(july9), mapOf(july9 to "Nos conocimos")),
            anniversaryEdit(listOf(july9, december4), replacing = december4, chosen = july9, names = mapOf(july9 to "Nos conocimos")),
        )
    }

    @Test
    fun `a name kept for a date no longer saved is not written`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(july9, december4), emptyMap()),
            anniversaryEdit(listOf(december4), replacing = null, chosen = july9, names = mapOf(january15 to "Old")),
        )
    }

    @Test
    fun `renaming a date writes the whole list with its new name`() {
        assertEquals(
            AnniversaryEdit.Write(listOf(july9, december4), mapOf(july9 to "Nos conocimos", december4 to "Nuestra boda")),
            anniversaryRename(listOf(july9, december4), named, december4, " Nuestra   boda "),
        )
    }

    @Test
    fun `a rename to empty or to Aniversario removes the entry`() {
        val expected = AnniversaryEdit.Write(listOf(july9, december4), mapOf(july9 to "Nos conocimos"))
        assertEquals(expected, anniversaryRename(listOf(july9, december4), named, december4, "   "))
        assertEquals(expected, anniversaryRename(listOf(july9, december4), named, december4, "ANIVERSARIO"))
    }

    @Test
    fun `a rename that reads the same writes nothing`() {
        // «Guardar» is enabled only when the saved name would change.
        assertEquals(AnniversaryEdit.Unchanged, anniversaryRename(listOf(july9, december4), named, december4, " Boda "))
        assertEquals(AnniversaryEdit.Unchanged, anniversaryRename(listOf(july9), emptyMap(), july9, ""))
        assertEquals(AnniversaryEdit.Unchanged, anniversaryRename(listOf(july9), emptyMap(), july9, "Aniversario"))
    }

    @Test
    fun `a rename of a date removed meanwhile writes nothing`() {
        assertEquals(AnniversaryEdit.Unchanged, anniversaryRename(listOf(july9), named, december4, "Boda civil"))
    }

    // ── The date's page title (answer 105) ──

    @Test
    fun `the date's page is titled by the name of the date it shows`() {
        val dates = CoupleDates(anniversaries = listOf(july9, december4), anniversaryNames = mapOf(july9 to "Nos conocimos"))
        assertEquals("Nos conocimos", anniversaryTitle(dates, shown = july9, carried = "Boda"))
        assertEquals("Aniversario", anniversaryTitle(dates, shown = december4, carried = "Boda"))
        // Before the add's first choice, or while a date just chosen is not back from the couple yet,
        // the page keeps the name it carries.
        assertEquals("Boda", anniversaryTitle(dates, shown = null, carried = "Boda"))
        assertEquals("Boda", anniversaryTitle(dates, shown = january15, carried = "Boda"))
    }

    // ── The saves (DateSaves) ──

    /** One call of the couple's settings write. */
    private data class Saved(
        val coupleId: String,
        val birthday: MonthDay?,
        val anniversaries: Anniversaries?,
        val personalDays: List<PersonalDay>? = null,
    )

    private fun saves(log: MutableList<Saved>) =
        DateSaves(CoroutineScope(Dispatchers.Unconfined), "dev") { id, birthday, anniversaries, personalDays ->
            log += Saved(id, birthday, anniversaries, personalDays)
        }

    @Test
    fun `a birthday chosen is written alone, in one write`() {
        val log = mutableListOf<Saved>()
        saves(log).setBirthday(ledger(CoupleDates(birthdays = both)), january15)
        assertEquals(listOf(Saved("couple", january15, null)), log)
    }

    @Test
    fun `a switch of «Días que celebras» writes the person's whole list alone, in one write`() {
        val log = mutableListOf<Saved>()
        val couple = ledger(CoupleDates(birthdays = both, personalDays = mapOf("dev" to listOf(PersonalDay.WOMENS_DAY))))
        val days = listOf(PersonalDay.WOMENS_DAY, PersonalDay.MOTHERS_DAY_CO)
        saves(log).setPersonalDays(couple, days, onFailed = {})
        assertEquals(listOf(Saved("couple", null, null, days)), log)
        // The settings write stores it as the person's own entry, nothing else.
        assertEquals(mapOf("personalDays.dev" to listOf("womens-day", "mothers-day-co")), coupleSettingsWrite("dev", personalDays = days))
    }

    @Test
    fun `choosing the day of a new date writes it with its typed name, in one write`() {
        val log = mutableListOf<Saved>()
        val couple = ledger(CoupleDates(anniversaries = listOf(december4), anniversaryNames = mapOf(december4 to "Boda")))
        val shown = saves(log).setAnniversary(couple, replacing = null, chosen = july9, newName = " El día que nos conocimos ", revert = {})
        assertEquals(july9, shown)
        assertEquals(
            listOf(Saved("couple", null, Anniversaries(listOf(july9, december4), mapOf(july9 to "El día que nos conocimos", december4 to "Boda")))),
            log,
        )
    }

    @Test
    fun `a new date left unnamed is written with no name entry`() {
        val log = mutableListOf<Saved>()
        saves(log).setAnniversary(ledger(CoupleDates()), replacing = null, chosen = july9, newName = "", revert = {})
        assertEquals(listOf(Saved("couple", null, Anniversaries(listOf(july9), emptyMap()))), log)
    }

    @Test
    fun `a rename writes the whole list with the new name, and reports it saved`() {
        val log = mutableListOf<Saved>()
        val couple = ledger(CoupleDates(anniversaries = listOf(july9, december4), anniversaryNames = named))
        assertTrue(runBlocking { saves(log).rename(couple, december4, "Nuestra boda") })
        assertEquals(
            listOf(Saved("couple", null, Anniversaries(listOf(july9, december4), mapOf(july9 to "Nos conocimos", december4 to "Nuestra boda")))),
            log,
        )
    }

    @Test
    fun `a rename's save that reads the same calls no write`() {
        val log = mutableListOf<Saved>()
        val couple = ledger(CoupleDates(anniversaries = listOf(july9, december4), anniversaryNames = named))
        assertTrue(runBlocking { saves(log).rename(couple, december4, "Boda") })
        assertEquals(emptyList<Saved>(), log)
    }

    // ── The icon (T40) ──

    @Test
    fun `the date rows' icon is the month sheet, «Agregar fecha especial»'s with a «+»`() {
        assertEquals(DateIcon.SHEET, dateRowIcon(DateRow.Birthday(april7)))
        assertEquals(DateIcon.SHEET, dateRowIcon(DateRow.Birthday(null)))
        assertEquals(DateIcon.SHEET, dateRowIcon(DateRow.Anniversary(december4)))
        assertEquals(DateIcon.SHEET_PLUS, dateRowIcon(DateRow.AddAnniversary))
    }

    @Test
    fun `the icon's sheet, band and rings are T40's, in a 24 viewport with a 1_8 stroke`() {
        assertEquals(24f, DateIconGeometry.VIEWPORT)
        assertEquals(1.8f, DateIconGeometry.STROKE)
        assertEquals(IconRect(left = 3.5f, top = 3.5f, width = 17f, height = 17.5f, corner = 1.5f), DateIconGeometry.sheet)
        // The band's lower edge, across the sheet at y 8.5, and the two rings at y 6.
        assertEquals(
            listOf(
                IconLine(3.5f, 8.5f, 20.5f, 8.5f),
                IconLine(7.5f, 6f, 9f, 6f),
                IconLine(15f, 6f, 16.5f, 6f),
            ),
            dateIconLines(DateIcon.SHEET),
        )
    }

    @Test
    fun `the «+» is 5_5 long, centred on the sheet's face at 12, 14_75`() {
        val sheetLines = dateIconLines(DateIcon.SHEET)
        val plus = dateIconLines(DateIcon.SHEET_PLUS) - sheetLines.toSet()
        assertEquals(sheetLines, dateIconLines(DateIcon.SHEET_PLUS).take(sheetLines.size))
        assertEquals(2, plus.size)
        plus.forEach { line ->
            assertEquals(12f, (line.x1 + line.x2) / 2, 1e-6f)
            assertEquals(14.75f, (line.y1 + line.y2) / 2, 1e-6f)
            assertEquals(5.5f, hypot(line.x2 - line.x1, line.y2 - line.y1), 1e-6f)
        }
        // One upright stroke and one across.
        assertEquals(setOf(true, false), plus.map { it.x1 == it.x2 }.toSet())
    }

    @Test
    fun `the date pages fill the sheet and scroll themselves, the other pages scroll in it (UX 1_1_0, item a)`() {
        assertTrue(fillsSheet(AccountPage.Birthday))
        assertTrue(fillsSheet(AccountPage.Anniversary(opened = null)))
        assertTrue(fillsSheet(AccountPage.Anniversary(opened = java.time.MonthDay.of(7, 9))))
        assertFalse(fillsSheet(AccountPage.Home))
        assertFalse(fillsSheet(AccountPage.Notices))
        assertFalse(fillsSheet(AccountPage.CelebratedDays))
    }
}
