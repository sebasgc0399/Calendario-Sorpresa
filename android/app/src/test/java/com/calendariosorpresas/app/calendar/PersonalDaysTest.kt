package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.couple.Couple
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay

/**
 * The days a member marks as their own (special-day-names S9): each one a
 * special day of the couple like a birthday, whose month gets a calendar from
 * the partner to its owner, and which never stops its owner from building.
 */
class PersonalDaysTest {
    private val nov3 = MonthDay.of(11, 3)
    private val apr7 = MonthDay.of(4, 7)
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `each personal day is stored by its id and falls on its date`() {
        val in2027 = mapOf(
            "womens-day" to LocalDate.of(2027, 3, 8),
            "mens-day-co" to LocalDate.of(2027, 3, 19),
            "mens-day-mx" to LocalDate.of(2027, 11, 19),
            "engineers-day-co" to LocalDate.of(2027, 8, 17),
            "engineers-day-mx" to LocalDate.of(2027, 7, 1),
            "mothers-day-co" to LocalDate.of(2027, 5, 9),
            "mothers-day-mx" to LocalDate.of(2027, 5, 10),
        )
        assertEquals(in2027.keys.toList(), PersonalDay.entries.map { it.id })
        in2027.forEach { (id, date) -> assertEquals(id, date, PersonalDay.fromId(id)?.date?.inYear(2027)) }
        assertNull(PersonalDay.fromId("teachers-day"))
        assertNull(PersonalDay.fromId("friendship"))
    }

    @Test
    fun `Colombia's Mother's Day is the second Sunday of May`() {
        assertEquals(LocalDate.of(2027, 5, 9), PersonalDay.MOTHERS_DAY_CO.date.inYear(2027))
        assertEquals(LocalDate.of(2028, 5, 14), PersonalDay.MOTHERS_DAY_CO.date.inYear(2028))
        assertEquals(LocalDate.of(2026, 5, 10), PersonalDay.MOTHERS_DAY_CO.date.inYear(2026))
    }

    @Test
    fun `each personal day is its own occasion, titled without its country, as UX wrote it`() {
        PersonalDay.entries.forEach { assertEquals(it, PersonalDay.fromId(it.occasion.id)) }
        PersonalDay.entries.forEach { assertEquals(it.occasion, Occasion.fromId(it.id)) }
        val copy = PersonalDay.entries.associate { it.id to (it.occasion.title to it.occasion.countdownName) }
        assertEquals(
            mapOf(
                "womens-day" to ("Día de la Mujer" to "el Día de la Mujer"),
                "mens-day-co" to ("Día del Hombre" to "el Día del Hombre"),
                "mens-day-mx" to ("Día del Hombre" to "el Día del Hombre"),
                "engineers-day-co" to ("Día del Ingeniero" to "el Día del Ingeniero"),
                "engineers-day-mx" to ("Día del Ingeniero" to "el Día del Ingeniero"),
                "mothers-day-co" to ("Día de la Madre" to "el Día de la Madre"),
                "mothers-day-mx" to ("Día de la Madre" to "el Día de la Madre"),
            ),
            copy,
        )
        assertEquals("Faltan 3 días para el Día de la Madre", countdownText(3, Occasion.MOTHERS_DAY_CO.countdownName))
        assertEquals("¡Hoy es el Día de la Mujer!", countdownText(0, Occasion.WOMENS_DAY.countdownName))
    }

    @Test
    fun `a day either member marked is a special day of the couple`() {
        PersonalDay.entries.forEach { day ->
            listOf("a", "b").forEach { member ->
                val dates = CoupleDates(personalDays = mapOf(member to listOf(day)))
                val date = day.date.inYear(2027)
                assertEquals("$day of $member", SpecialDay(date, day.occasion, day.occasion.title), specialDayOn(date, dates))
            }
        }
        val dates = CoupleDates(
            personalDays = mapOf("a" to listOf(PersonalDay.WOMENS_DAY), "b" to listOf(PersonalDay.ENGINEERS_DAY_CO)),
        )
        assertEquals(Occasion.WOMENS_DAY, specialDayOn(LocalDate.of(2027, 3, 8), dates)?.occasion)
        assertEquals(Occasion.ENGINEERS_DAY_CO, specialDayOn(LocalDate.of(2027, 8, 17), dates)?.occasion)
        // A day nobody marked is not special.
        assertNull(specialDayOn(LocalDate.of(2027, 3, 19), dates))
        // Colombia's Mother's Day moves: 9 May 2027, 14 May 2028.
        val mother = CoupleDates(personalDays = mapOf("a" to listOf(PersonalDay.MOTHERS_DAY_CO)))
        assertEquals(Occasion.MOTHERS_DAY_CO, specialDayOn(LocalDate.of(2028, 5, 14), mother)?.occasion)
        assertNull(specialDayOn(LocalDate.of(2028, 5, 9), mother))
    }

    @Test
    fun `a personal day is named last when the day is several special days`() {
        val mar8 = MonthDay.of(3, 8)
        val day = LocalDate.of(2027, 3, 8)
        val womens = mapOf("b" to listOf(PersonalDay.WOMENS_DAY))
        assertEquals(Occasion.BIRTHDAY, specialDayOn(day, CoupleDates(mapOf("a" to mar8), personalDays = womens))?.occasion)
        assertEquals(
            Occasion.ANNIVERSARY,
            specialDayOn(day, CoupleDates(anniversaries = listOf(mar8), personalDays = womens))?.occasion,
        )
        // Both Mother's Days on 10 May 2026: the first in PersonalDay's order names it.
        val mothers = CoupleDates(
            personalDays = mapOf("a" to listOf(PersonalDay.MOTHERS_DAY_MX), "b" to listOf(PersonalDay.MOTHERS_DAY_CO)),
        )
        assertEquals(Occasion.MOTHERS_DAY_CO, specialDayOn(LocalDate.of(2026, 5, 10), mothers)?.occasion)
    }

    @Test
    fun `the partner's personal day gives its month a calendar with its occasion`() {
        assertEquals(
            PlannedCalendar(Occasion.WOMENS_DAY, LocalDate.of(2027, 3, 8)),
            plannedCalendars(nov3, apr7, emptyList(), today, partnerPersonalDays = listOf(PersonalDay.WOMENS_DAY))
                .single { it.date.monthValue == 3 },
        )
        assertEquals(
            PlannedCalendar(Occasion.MOTHERS_DAY_CO, LocalDate.of(2027, 5, 9)),
            plannedCalendars(nov3, apr7, emptyList(), today, partnerPersonalDays = listOf(PersonalDay.MOTHERS_DAY_CO))
                .single { it.date.monthValue == 5 },
        )
    }

    @Test
    fun `the partner's birthday and an anniversary come before a personal day in its month`() {
        val mar20 = MonthDay.of(3, 20)
        val womens = listOf(PersonalDay.WOMENS_DAY)
        assertEquals(
            PlannedCalendar(Occasion.BIRTHDAY, LocalDate.of(2027, 3, 20)),
            plannedCalendars(nov3, mar20, emptyList(), today, womens).single { it.date.monthValue == 3 },
        )
        // The anniversary wins even on a later day of the month.
        val mar25 = MonthDay.of(3, 25)
        assertEquals(
            PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 3, 25)),
            plannedCalendars(nov3, apr7, listOf(mar25), today, womens).single { it.date.monthValue == 3 },
        )
    }

    @Test
    fun `with two of the partner's personal days in one month, the earlier is the occasion`() {
        assertEquals(
            PlannedCalendar(Occasion.WOMENS_DAY, LocalDate.of(2027, 3, 8)),
            plannedCalendars(nov3, apr7, emptyList(), today, listOf(PersonalDay.MENS_DAY_CO, PersonalDay.WOMENS_DAY))
                .single { it.date.monthValue == 3 },
        )
        // Mother's Days: Colombia's comes first in 2027 (9 May), Mexico's in 2028 (10 May against 14 May).
        val mothers = listOf(PersonalDay.MOTHERS_DAY_MX, PersonalDay.MOTHERS_DAY_CO)
        assertEquals(
            PlannedCalendar(Occasion.MOTHERS_DAY_CO, LocalDate.of(2027, 5, 9)),
            plannedCalendars(nov3, apr7, emptyList(), today, mothers).single { it.date.monthValue == 5 },
        )
        assertEquals(
            PlannedCalendar(Occasion.MOTHERS_DAY_MX, LocalDate.of(2028, 5, 10)),
            plannedCalendars(nov3, apr7, emptyList(), LocalDate.of(2027, 12, 12), mothers).single { it.date.monthValue == 5 },
        )
    }

    @Test
    fun `the partner's personal day in the builder's birthday month makes both build it, as the partner's birthday does`() {
        val mar2 = MonthDay.of(3, 2)
        assertEquals(
            listOf(PlannedCalendar(Occasion.WOMENS_DAY, LocalDate.of(2027, 3, 8))),
            plannedCalendars(mar2, apr7, emptyList(), today, listOf(PersonalDay.WOMENS_DAY)).filter { it.date.monthValue == 3 },
        )
    }

    @Test
    fun `a builder still skips their own birthday month when the partner marked nothing in it`() {
        // Answer 21: in their own birthday month only the partner builds.
        val mar2 = MonthDay.of(3, 2)
        assertTrue(
            plannedCalendars(mar2, apr7, emptyList(), today, listOf(PersonalDay.ENGINEERS_DAY_CO)).none { it.date.monthValue == 3 },
        )
        // An anniversary in it does not lift the skip either.
        assertTrue(
            plannedCalendars(mar2, apr7, listOf(MonthDay.of(3, 25)), today, listOf(PersonalDay.ENGINEERS_DAY_CO))
                .none { it.date.monthValue == 3 },
        )
    }

    private val couple = Couple(
        id = "couple-1",
        memberUids = listOf("dev", "partner"),
        createdBy = "dev",
        dates = CoupleDates(
            birthdays = mapOf("dev" to nov3, "partner" to apr7),
            anniversaries = listOf(MonthDay.of(7, 9), MonthDay.of(12, 4)),
            personalDays = mapOf(
                "dev" to listOf(PersonalDay.ENGINEERS_DAY_CO, PersonalDay.ENGINEERS_DAY_MX),
                "partner" to listOf(PersonalDay.WOMENS_DAY),
            ),
        ),
    )

    @Test
    fun `a personal day's month gets a calendar from the partner to its owner`() {
        assertEquals(
            listOf(
                "2026-12-dev" to PlannedCalendar(Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24)),
                "2027-02-dev" to PlannedCalendar(Occasion.VALENTINES, LocalDate.of(2027, 2, 14)),
                "2027-03-dev" to PlannedCalendar(Occasion.WOMENS_DAY, LocalDate.of(2027, 3, 8)),
                "2027-04-dev" to PlannedCalendar(Occasion.BIRTHDAY, LocalDate.of(2027, 4, 7)),
                "2027-07-dev" to PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 7, 9)),
                "2027-09-dev" to PlannedCalendar(Occasion.FRIENDSHIP, LocalDate.of(2027, 9, 18)),
            ),
            plansToCreate("dev", couple, building = emptyList(), today = today),
        )
        assertEquals(
            listOf(
                "2026-12-partner" to PlannedCalendar(Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24)),
                "2027-02-partner" to PlannedCalendar(Occasion.VALENTINES, LocalDate.of(2027, 2, 14)),
                // The anniversary on the 9th comes before dev's Mexican Engineer's Day on the 1st.
                "2027-07-partner" to PlannedCalendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 7, 9)),
                "2027-08-partner" to PlannedCalendar(Occasion.ENGINEERS_DAY_CO, LocalDate.of(2027, 8, 17)),
                "2027-09-partner" to PlannedCalendar(Occasion.FRIENDSHIP, LocalDate.of(2027, 9, 18)),
                "2027-11-partner" to PlannedCalendar(Occasion.BIRTHDAY, LocalDate.of(2027, 11, 3)),
            ),
            plansToCreate("partner", couple, building = emptyList(), today = today),
        )
    }

    @Test
    fun `the owner's own personal day neither adds a month for them nor stops them building it`() {
        val dev = plansToCreate("dev", couple, building = emptyList(), today = today).map { it.first }
        // dev's Colombian Engineer's Day adds no August for dev ...
        assertTrue("2027-08-dev" !in dev)
        // ... and dev's Mexican Engineer's Day does not stop dev building July.
        assertTrue("2027-07-dev" in dev)
        // The partner's Women's Day adds no March for the partner.
        assertTrue(plansToCreate("partner", couple, emptyList(), today).none { it.first == "2027-03-partner" })
    }
}
