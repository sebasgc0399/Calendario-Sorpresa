package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.couple.Couple
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId

/**
 * U2.6's month rule (odd/tasks/ux-block.md, S3): a builder makes one calendar
 * for their partner in each month that holds one of the couple's special
 * days, except their own birthday month (answer 21), with its occasion and
 * target date; and the special days the grid, the sheet, the day and the album
 * mark come from the couple's stored dates.
 */
class MonthRuleTest {
    private val nov3 = MonthDay.of(11, 3)
    private val apr7 = MonthDay.of(4, 7)
    private val dec4 = MonthDay.of(12, 4)
    private val jul9 = MonthDay.of(7, 9)
    private val feb29 = MonthDay.of(2, 29)

    // This couple, as they will enter themselves after the wipe (S3's check).
    private val anniversaries = listOf(jul9, dec4)
    private val today = LocalDate.of(2026, 12, 12)

    private fun plan(occasion: Occasion, year: Int, month: Int, day: Int) =
        PlannedCalendar(occasion, LocalDate.of(year, month, day))

    @Test
    fun `the developer, born on 3 November, builds December, February, April, July and September`() {
        assertEquals(
            listOf(
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
                plan(Occasion.VALENTINES, 2027, 2, 14),
                plan(Occasion.BIRTHDAY, 2027, 4, 7),
                plan(Occasion.ANNIVERSARY, 2027, 7, 9),
                plan(Occasion.FRIENDSHIP, 2027, 9, 18),
            ),
            plannedCalendars(ownBirthday = nov3, partnerBirthday = apr7, anniversaries = anniversaries, today = today),
        )
    }

    @Test
    fun `the partner, born on 7 April, builds December, February, July, September and November`() {
        assertEquals(
            listOf(
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
                plan(Occasion.VALENTINES, 2027, 2, 14),
                plan(Occasion.ANNIVERSARY, 2027, 7, 9),
                plan(Occasion.FRIENDSHIP, 2027, 9, 18),
                plan(Occasion.BIRTHDAY, 2027, 11, 3),
            ),
            plannedCalendars(ownBirthday = apr7, partnerBirthday = nov3, anniversaries = anniversaries, today = today),
        )
    }

    @Test
    fun `December is Christmas, with the 4 December anniversary inside it`() {
        val december = plannedCalendars(nov3, apr7, anniversaries, today).single { it.date.monthValue == 12 }
        assertEquals(plan(Occasion.CHRISTMAS, 2026, 12, 24), december)
        val dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), anniversaries)
        assertEquals(Occasion.ANNIVERSARY, specialDayOn(LocalDate.of(2026, 12, 4), dates)?.occasion)
        assertEquals(Occasion.CHRISTMAS, specialDayOn(LocalDate.of(2026, 12, 24), dates)?.occasion)
    }

    @Test
    fun `every planned month comes within the next twelve, the current one included`() {
        val january = LocalDate.of(2026, 1, 1)
        val plans = plannedCalendars(nov3, apr7, anniversaries, january)
        assertEquals(
            listOf(
                plan(Occasion.VALENTINES, 2026, 2, 14),
                plan(Occasion.BIRTHDAY, 2026, 4, 7),
                plan(Occasion.ANNIVERSARY, 2026, 7, 9),
                plan(Occasion.FRIENDSHIP, 2026, 9, 19),
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
            ),
            plans,
        )
        // Christmas has passed, but its month has not ended: it is still this month's calendar.
        assertEquals(
            plan(Occasion.CHRISTMAS, 2026, 12, 24),
            plannedCalendars(nov3, apr7, anniversaries, LocalDate.of(2026, 12, 28)).first(),
        )
    }

    @Test
    fun `a partner born in December gets December's birthday calendar, with Christmas inside`() {
        val dec10 = MonthDay.of(12, 10)
        assertEquals(
            plan(Occasion.BIRTHDAY, 2026, 12, 10),
            plannedCalendars(ownBirthday = apr7, partnerBirthday = dec10, anniversaries = emptyList(), today = today)
                .single { it.date.monthValue == 12 },
        )
        // The one born in December builds no December (answer 21).
        assertTrue(
            plannedCalendars(ownBirthday = dec10, partnerBirthday = apr7, anniversaries = emptyList(), today = today)
                .none { it.date.monthValue == 12 },
        )
        val dates = CoupleDates(mapOf("a" to apr7, "b" to dec10))
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2026, 12, 10), dates)?.occasion)
        assertEquals(Occasion.CHRISTMAS, specialDayOn(LocalDate.of(2026, 12, 24), dates)?.occasion)
    }

    @Test
    fun `an anniversary in a birthday month is a day inside that birthday's calendar`() {
        val apr20 = MonthDay.of(4, 20)
        val april = plannedCalendars(nov3, apr7, listOf(apr20), today).filter { it.date.monthValue == 4 }
        assertEquals(listOf(plan(Occasion.BIRTHDAY, 2027, 4, 7)), april)
        // The one born in April builds no April, anniversary or not.
        assertTrue(plannedCalendars(apr7, nov3, listOf(apr20), today).none { it.date.monthValue == 4 })
        val dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), listOf(apr20))
        assertEquals(Occasion.ANNIVERSARY, specialDayOn(LocalDate.of(2027, 4, 20), dates)?.occasion)
    }

    @Test
    fun `two anniversaries in one month make one calendar that counts down to the earlier`() {
        val jul20 = MonthDay.of(7, 20)
        val july = plannedCalendars(nov3, apr7, listOf(jul9, jul20), today).filter { it.date.monthValue == 7 }
        assertEquals(listOf(plan(Occasion.ANNIVERSARY, 2027, 7, 9)), july)
    }

    @Test
    fun `with both birthdays in one month, each builds it for the other`() {
        val apr15 = MonthDay.of(4, 15)
        assertEquals(
            listOf(plan(Occasion.BIRTHDAY, 2027, 4, 7)),
            plannedCalendars(ownBirthday = apr15, partnerBirthday = apr7, anniversaries = emptyList(), today = today)
                .filter { it.date.monthValue == 4 },
        )
        assertEquals(
            listOf(plan(Occasion.BIRTHDAY, 2027, 4, 15)),
            plannedCalendars(ownBirthday = apr7, partnerBirthday = apr15, anniversaries = emptyList(), today = today)
                .filter { it.date.monthValue == 4 },
        )
    }

    @Test
    fun `both members may share a birthday`() {
        assertEquals(
            listOf(
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
                plan(Occasion.VALENTINES, 2027, 2, 14),
                plan(Occasion.BIRTHDAY, 2027, 4, 7),
                plan(Occasion.FRIENDSHIP, 2027, 9, 18),
            ),
            plannedCalendars(ownBirthday = apr7, partnerBirthday = apr7, anniversaries = emptyList(), today = today),
        )
        val dates = CoupleDates(mapOf("a" to apr7, "b" to apr7))
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2027, 4, 7), dates)?.occasion)
    }

    @Test
    fun `without the partner's birthday, their birthday calendar waits`() {
        assertEquals(
            listOf(
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
                plan(Occasion.VALENTINES, 2027, 2, 14),
                plan(Occasion.ANNIVERSARY, 2027, 7, 9),
                plan(Occasion.FRIENDSHIP, 2027, 9, 18),
            ),
            plannedCalendars(ownBirthday = nov3, partnerBirthday = null, anniversaries = anniversaries, today = today),
        )
    }

    @Test
    fun `without their own birthday, a builder skips no month`() {
        assertEquals(
            listOf(
                plan(Occasion.CHRISTMAS, 2026, 12, 24),
                plan(Occasion.VALENTINES, 2027, 2, 14),
                plan(Occasion.BIRTHDAY, 2027, 4, 7),
                plan(Occasion.FRIENDSHIP, 2027, 9, 18),
            ),
            plannedCalendars(ownBirthday = null, partnerBirthday = apr7, anniversaries = emptyList(), today = today),
        )
    }

    @Test
    fun `29 February is celebrated on the 28th in other years, inside the same month`() {
        // February also holds Valentine's Day; the birthday comes first.
        assertEquals(
            plan(Occasion.BIRTHDAY, 2027, 2, 28),
            plannedCalendars(nov3, feb29, emptyList(), today).single { it.date.monthValue == 2 },
        )
        assertEquals(
            plan(Occasion.BIRTHDAY, 2028, 2, 29),
            plannedCalendars(nov3, feb29, emptyList(), LocalDate.of(2027, 12, 12)).single { it.date.monthValue == 2 },
        )
        val dates = CoupleDates(mapOf("a" to nov3, "b" to feb29))
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2027, 2, 28), dates)?.occasion)
        assertNull(specialDayOn(LocalDate.of(2028, 2, 28), dates))
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2028, 2, 29), dates)?.occasion)
    }

    @Test
    fun `the birthday calendar's countdown counts to the stored birthday`() {
        val birthday = plannedCalendars(nov3, feb29, emptyList(), today).single { it.occasion == Occasion.BIRTHDAY }
        val sheet = countdownSheet(LocalDate.of(2027, 2, 20), birthday.date, Occasion.BIRTHDAY.countdownName)!!
        assertEquals(8L, sheet.number)
        assertEquals("Faltan 8 días para el cumpleaños, domingo 28 de febrero", sheet.spoken)
    }

    @Test
    fun `the special days are the couple's stored dates and the fixed holidays`() {
        val dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), anniversaries)
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2026, 11, 3), dates)?.occasion)
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2027, 4, 7), dates)?.occasion)
        assertEquals(Occasion.VALENTINES, specialDayOn(LocalDate.of(2027, 2, 14), dates)?.occasion)
        assertEquals(Occasion.ANNIVERSARY, specialDayOn(LocalDate.of(2027, 7, 9), dates)?.occasion)
        assertNull(specialDayOn(LocalDate.of(2027, 7, 10), dates))
        // A couple that entered no dates keeps only Christmas and Valentine's Day.
        assertEquals(Occasion.CHRISTMAS, specialDayOn(LocalDate.of(2026, 12, 24), CoupleDates.NONE)?.occasion)
        assertEquals(Occasion.VALENTINES, specialDayOn(LocalDate.of(2027, 2, 14), CoupleDates.NONE)?.occasion)
        assertNull(specialDayOn(LocalDate.of(2026, 11, 3), CoupleDates.NONE))
        assertNull(specialDayOn(LocalDate.of(2026, 12, 4), CoupleDates.NONE))
    }

    @Test
    fun `a couple's own date is a special day named as the couple named it`() {
        val dates = CoupleDates(anniversaries = listOf(jul9, MonthDay.of(12, 4)), anniversaryNames = mapOf(jul9 to "Nos conocimos"))
        val named = specialDayOn(LocalDate.of(2027, 7, 9), dates)
        assertEquals(Occasion.ANNIVERSARY, named?.occasion)
        assertEquals("Nos conocimos", named?.name)
        assertEquals("Aniversario", specialDayOn(LocalDate.of(2026, 12, 4), dates)?.name)
        assertEquals("Navidad", specialDayOn(LocalDate.of(2026, 12, 24), dates)?.name)
        assertEquals("Cumpleaños", specialDayOn(LocalDate.of(2026, 11, 3), CoupleDates(mapOf("a" to nov3)))?.name)
    }

    @Test
    fun `a day that is several special days is named Birthday, then Christmas, Valentine's, Anniversary`() {
        val dec24 = MonthDay.of(12, 24)
        val feb14 = MonthDay.of(2, 14)
        assertEquals(Occasion.BIRTHDAY, specialDayOn(LocalDate.of(2026, 12, 24), CoupleDates(mapOf("a" to dec24)))?.occasion)
        assertEquals(
            Occasion.CHRISTMAS,
            specialDayOn(LocalDate.of(2026, 12, 24), CoupleDates(anniversaries = listOf(dec24)))?.occasion,
        )
        assertEquals(
            Occasion.VALENTINES,
            specialDayOn(LocalDate.of(2027, 2, 14), CoupleDates(anniversaries = listOf(feb14)))?.occasion,
        )
        assertEquals(
            Occasion.BIRTHDAY,
            specialDayOn(LocalDate.of(2027, 7, 9), CoupleDates(mapOf("a" to jul9), listOf(jul9)))?.occasion,
        )
    }

    @Test
    fun `a calendar's id is its year, its month and its builder`() {
        assertEquals("2026-12-uid-1", calendarId(YearMonth.of(2026, 12), "uid-1"))
        assertEquals("2027-02-uid-1", calendarId(YearMonth.of(2027, 2), "uid-1"))
    }

    private val zone = ZoneId.of("America/Bogota")

    private fun built(id: String, occasion: Occasion, date: LocalDate) = Calendar(
        id = id,
        title = "${occasion.title} ${date.year}",
        occasion = occasion.id,
        builderUid = "dev",
        recipientUid = "partner",
        targetDate = opensAt(date, zone),
        timeZone = zone,
        palette = null,
    )

    private val couple = Couple(
        id = "couple-1",
        memberUids = listOf("dev", "partner"),
        createdBy = "dev",
        dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), anniversaries),
    )

    @Test
    fun `a builder creates each planned month's calendar under its month's id`() {
        assertEquals(
            listOf(
                "2026-12-dev" to plan(Occasion.CHRISTMAS, 2026, 12, 24),
                "2027-02-dev" to plan(Occasion.VALENTINES, 2027, 2, 14),
                "2027-04-dev" to plan(Occasion.BIRTHDAY, 2027, 4, 7),
                "2027-07-dev" to plan(Occasion.ANNIVERSARY, 2027, 7, 9),
                "2027-09-dev" to plan(Occasion.FRIENDSHIP, 2027, 9, 18),
            ),
            plansToCreate("dev", couple, building = emptyList(), today = today),
        )
        assertEquals(
            listOf("2026-12-partner", "2027-02-partner", "2027-07-partner", "2027-09-partner", "2027-11-partner"),
            plansToCreate("partner", couple, building = emptyList(), today = today).map { it.first },
        )
    }

    @Test
    fun `a month that already has the builder's calendar is not created again, whatever its occasion`() {
        // An anniversary entered later does not move December's Christmas calendar.
        val december = built("2026-12-dev", Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24))
        val april = built("2027-04-dev", Occasion.ANNIVERSARY, LocalDate.of(2027, 4, 20))
        assertEquals(
            listOf("2027-02-dev", "2027-07-dev", "2027-09-dev"),
            plansToCreate("dev", couple, building = listOf(december, april), today = today).map { it.first },
        )
    }

    @Test
    fun `a builder's calendar under another id still stands for its month`() {
        // S3: the existence check is builder + month. The rules deny a get on a
        // calendar that does not exist yet, so the server's list decides alone.
        val oldScheme = built("christmas-2026-dev", Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24))
        assertEquals(
            listOf("2027-02-dev", "2027-04-dev", "2027-07-dev", "2027-09-dev"),
            plansToCreate("dev", couple, listOf(oldScheme), today).map { it.first },
        )
    }

    @Test
    fun `a couple with one member plans nothing`() {
        val waiting = couple.copy(memberUids = listOf("dev"))
        assertEquals(emptyList<Pair<String, PlannedCalendar>>(), plansToCreate("dev", waiting, emptyList(), today))
    }

    @Test
    fun `the old fixed dates are gone`() {
        // A couple's calendars no longer assume the developer's couple: another couple plans its own months.
        val other = Couple(
            id = "couple-2",
            memberUids = listOf("a", "b"),
            createdBy = "a",
            dates = CoupleDates(mapOf("a" to MonthDay.of(6, 1), "b" to MonthDay.of(9, 30))),
        )
        assertEquals(
            listOf("2026-12-a", "2027-02-a", "2027-09-a"),
            plansToCreate("a", other, emptyList(), today).map { it.first },
        )
        assertNull(specialDayOn(LocalDate.of(2026, 11, 3), other.dates))
        assertNull(specialDayOn(LocalDate.of(2027, 7, 9), other.dates))
    }
}
