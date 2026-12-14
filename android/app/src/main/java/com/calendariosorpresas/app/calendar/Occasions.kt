package com.calendariosorpresas.app.calendar

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The occasions a calendar can be for, by the `occasion` id stored on it.
 * [title] names a special day on its tile; [countdownName] completes the
 * countdown ("Faltan 17 días para Navidad"); Amor y Amistad's goes without an
 * article, like Navidad's (answers 109-111). Each [PersonalDay] is its own
 * occasion, under the personal day's id, and its title never names the country.
 */
enum class Occasion(val id: String, val title: String, val countdownName: String) {
    CHRISTMAS("christmas", "Navidad", "Navidad"),
    VALENTINES("valentines", "San Valentín", "San Valentín"),
    ANNIVERSARY("anniversary", "Aniversario", "el aniversario"),
    BIRTHDAY("birthday", "Cumpleaños", "el cumpleaños"),
    FRIENDSHIP("friendship", "Amor y Amistad", "Amor y Amistad"),
    WOMENS_DAY("womens-day", "Día de la Mujer", "el Día de la Mujer"),
    MENS_DAY_CO("mens-day-co", "Día del Hombre", "el Día del Hombre"),
    MENS_DAY_MX("mens-day-mx", "Día del Hombre", "el Día del Hombre"),
    ENGINEERS_DAY_CO("engineers-day-co", "Día del Ingeniero", "el Día del Ingeniero"),
    ENGINEERS_DAY_MX("engineers-day-mx", "Día del Ingeniero", "el Día del Ingeniero"),
    MOTHERS_DAY_CO("mothers-day-co", "Día de la Madre", "el Día de la Madre"),
    MOTHERS_DAY_MX("mothers-day-mx", "Día de la Madre", "el Día de la Madre"),
    ;

    companion object {
        fun fromId(id: String): Occasion? = entries.firstOrNull { it.id == id }
    }
}

/**
 * A day that is special to the couple; its builder picks the surprise type by
 * hand. [date] is its occurrence in the year asked about: 29 February falls on
 * the 28th in other years (answer 83 A), and a moving day such as Amor y
 * Amistad is computed for that year. [name] is what the day is called: the
 * couple's name for one of their own dates (answer 102), the occasion's title
 * otherwise.
 */
data class SpecialDay(val date: LocalDate, val occasion: Occasion, val name: String = occasion.title)

/**
 * The date the Christmas calendar counts down to: the 24th, the day the
 * partner named ("24 diciembre navidad"), confirmed by the user ("El 24").
 * Fixed for every couple (U2.6).
 */
val CHRISTMAS_DATE: MonthDay = MonthDay.of(Month.DECEMBER, 24)

/** Valentine's Day ("14 febrero san valentin"), fixed for every couple (U2.6). */
val VALENTINES_DATE: MonthDay = MonthDay.of(Month.FEBRUARY, 14)

/**
 * Colombia's Día del Amor y la Amistad, the third Saturday of September (18
 * September 2027): a special day for every couple, like Christmas and
 * Valentine's Day, on a date that moves each year.
 */
val FRIENDSHIP_DATE: AnnualDate = AnnualDate.NthWeekday(Month.SEPTEMBER, 3, DayOfWeek.SATURDAY)

/**
 * The couple's own dates, as `couples/{id}` stores them: each member's
 * birthday under their uid (U2.1; a member who has not set one has no entry),
 * and 0 to 2 anniversaries the couple shares, distinct and ascending (U2.6).
 * Both members may have the same birthday. [anniversaryNames] holds the names
 * the couple gave its own dates (answer 102), only for dates in
 * [anniversaries]. [personalDays] holds the days each member marked as their
 * own under their uid, distinct and in [PersonalDay]'s order; a member who
 * marked none has no entry.
 */
data class CoupleDates(
    val birthdays: Map<String, MonthDay> = emptyMap(),
    val anniversaries: List<MonthDay> = emptyList(),
    val anniversaryNames: Map<MonthDay, String> = emptyMap(),
    val personalDays: Map<String, List<PersonalDay>> = emptyMap(),
) {
    /** What the couple's own [date] is called: its name, or «Aniversario» with none (answer 102). */
    fun anniversaryName(date: MonthDay): String = anniversaryNames[date] ?: Occasion.ANNIVERSARY.title

    /**
     * The couple's own date that falls on [day], if any: a 29 February is on
     * the 28th in other years (answer 83 A), as [specialDayOn] reads it.
     */
    fun ownDateOn(day: LocalDate): MonthDay? = anniversaries.firstOrNull { it.atYear(day.year) == day }

    companion object {
        /** A couple that entered no dates: only Christmas and Valentine's Day are special. */
        val NONE = CoupleDates()
    }
}

/**
 * The couple's special days in [year], in the order a day that is several of
 * them is named (U2.6, special-day-names S8 and S9): the birthdays,
 * Christmas, Valentine's Day, Amor y Amistad, the anniversaries, and last (a
 * decision of S9) both members' personal days, in [PersonalDay]'s order, so
 * of two on the same date Colombia's comes first (a decision of S9).
 */
private fun CoupleDates.specialDays(year: Int): List<SpecialDay> =
    birthdays.values.map { SpecialDay(it.atYear(year), Occasion.BIRTHDAY) } +
        SpecialDay(CHRISTMAS_DATE.atYear(year), Occasion.CHRISTMAS) +
        SpecialDay(VALENTINES_DATE.atYear(year), Occasion.VALENTINES) +
        SpecialDay(FRIENDSHIP_DATE.inYear(year), Occasion.FRIENDSHIP) +
        anniversaries.map { SpecialDay(it.atYear(year), Occasion.ANNIVERSARY, anniversaryName(it)) } +
        personalDays.values.flatten().distinct().sorted().map { SpecialDay(it.date.inYear(year), it.occasion) }

/**
 * The special day [date] is for the couple of [dates], if any: a birthday,
 * Christmas, Valentine's Day, Amor y Amistad, an anniversary or a member's
 * personal day, named in that order when one day is several. A 29 February is
 * on the 28th in other years (answer 83 A). Past months read the dates as
 * they are now: an edited date moves its mark in the album too (U2.6's
 * accepted edge).
 */
fun specialDayOn(date: LocalDate, dates: CoupleDates): SpecialDay? =
    dates.specialDays(date.year).firstOrNull { it.date == date }

/** A calendar a builder makes: its occasion and the date it counts down to. */
data class PlannedCalendar(val occasion: Occasion, val date: LocalDate)

/**
 * The calendars a builder makes for their partner (U2.6's month rule), one per
 * month, each on the next time its month comes, the current month included,
 * so all of them are planned up to twelve months ahead (eagerly: the grace
 * month counts on it).
 *
 * A month gets one when it holds one of the couple's special days (Christmas,
 * Valentine's Day, Amor y Amistad, both birthdays, the [anniversaries], the
 * [partnerPersonalDays]) and it is not the builder's own birthday month
 * ("Meses de cumpleaños solo arma el creador y no el receptor", answer 21),
 * unless the partner's birthday or one of the partner's personal days is in it
 * too: then both build, as in any other month (a decision of S9: a marked day
 * gets its month a calendar from the partner to its owner). Its occasion is
 * the partner's birthday in their birthday month; otherwise the first of
 * Christmas, Valentine's Day, Amor y Amistad, the earliest anniversary and the
 * earliest of the partner's personal days in it (decisions of S8 and S9: Amor
 * y Amistad stays September's occasion even with an earlier anniversary that
 * month, and of two personal days the earlier wins). The other special days
 * of the month are days inside that calendar. Without a known
 * [partnerBirthday], the birthday calendar waits; without [ownBirthday], no
 * month is skipped. The builder's own personal days are not asked for: they
 * are the partner's to build, and they skip no month.
 */
fun plannedCalendars(
    ownBirthday: MonthDay?,
    partnerBirthday: MonthDay?,
    anniversaries: List<MonthDay>,
    today: LocalDate,
    partnerPersonalDays: List<PersonalDay> = emptyList(),
): List<PlannedCalendar> {
    // In the order a month's occasion is chosen; groupBy keeps that order inside each month.
    val candidates = listOfNotNull(
        partnerBirthday?.let { Occasion.BIRTHDAY to AnnualDate.Fixed(it) },
        Occasion.CHRISTMAS to AnnualDate.Fixed(CHRISTMAS_DATE),
        Occasion.VALENTINES to AnnualDate.Fixed(VALENTINES_DATE),
        Occasion.FRIENDSHIP to FRIENDSHIP_DATE,
    ) + anniversaries.sorted().map { Occasion.ANNIVERSARY to AnnualDate.Fixed(it) }
    // A moving date can make either of two personal days the earlier one: sort by this year's date.
    val personal = partnerPersonalDays.distinct().sorted()
        .map { PlannedCalendar(it.occasion, nextOccurrence(it.date, today)) }
        .sortedBy { it.date }
    // The months that hold one of the partner's own days: they lift the builder's birthday-month skip.
    val partnerMonths = listOfNotNull(partnerBirthday?.month) + partnerPersonalDays.map { it.date.month }
    return (candidates.map { (occasion, date) -> PlannedCalendar(occasion, nextOccurrence(date, today)) } + personal)
        .groupBy { YearMonth.from(it.date) }
        .filterKeys { month -> ownBirthday?.month != month.month || month.month in partnerMonths }
        .map { (_, plans) -> plans.first() }
        .sortedBy { it.date }
}

/**
 * The id of the calendar [builderUid] makes in [month]: one calendar per
 * builder per month (U2.6), so its existence is a read of this id.
 * "2026-12-uid".
 */
fun calendarId(month: YearMonth, builderUid: String): String = "$month-$builderUid"

/**
 * [date] in the first year whose month of [date] has not ended on [today]. A
 * 29 February is the 28th in a year that has none (answer 83 A).
 */
fun nextOccurrence(date: MonthDay, today: LocalDate): LocalDate = nextOccurrence(AnnualDate.Fixed(date), today)

/** "Faltan 17 días para Navidad" for [days] left to [name]; null once it passed. */
fun countdownText(days: Long, name: String): String? = when {
    days < 0 -> null
    days == 0L -> "¡Hoy es $name!"
    days == 1L -> "Falta 1 día para $name"
    else -> "Faltan $days días para $name"
}

private val sheetDateFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es"))

/**
 * The countdown on the almanac's sheet (board "Main"): [lead] above the big
 * [number], [rest] beside it, and the [date] below; on the day itself only
 * [rest] says so. [year] goes on the band ("ALMANAQUE 2026"); [spoken] is the
 * whole sheet for a screen reader.
 */
data class CountdownSheet(
    val lead: String?,
    val number: Long?,
    val rest: String,
    val date: String,
    val year: Int,
    val spoken: String,
)

/**
 * The calendar's only countdown (answer 56: "Only the month's countdown"), in
 * whole days between today and its target date, both in the calendar's zone.
 * Null once the date has passed. [dates] name a calendar for one of the
 * couple's own dates ([countdownName]).
 */
fun countdownSheet(calendar: Calendar, now: Instant, dates: CoupleDates): CountdownSheet? =
    countdownSheetAt(calendar, daysLeft(calendar, now), dates)

/** Whole days from [now] to the calendar's target date, both in its zone; negative once it passed. */
fun daysLeft(calendar: Calendar, now: Instant): Long =
    ChronoUnit.DAYS.between(now.atZone(calendar.timeZone).toLocalDate(), targetDay(calendar))

/**
 * The calendar's sheet as it read with [daysLeft] to go: the one the daily
 * ritual tears off shows the last count the person saw. Null for a past date.
 */
fun countdownSheetAt(calendar: Calendar, daysLeft: Long, dates: CoupleDates): CountdownSheet? {
    val target = targetDay(calendar)
    return countdownSheet(
        today = target.minusDays(daysLeft),
        target = target,
        name = countdownName(calendar, dates),
    )
}

/**
 * What [calendar] counts down to: for one of the couple's own dates, the name
 * the couple gave the date its target day falls on, in running text
 * ([inRunningText], answer 107), or «el aniversario» with none, as before; for
 * the others, their occasion's [Occasion.countdownName]; «el gran día» for an
 * occasion the app does not know.
 */
private fun countdownName(calendar: Calendar, dates: CoupleDates): String {
    val occasion = Occasion.fromId(calendar.occasion) ?: return "el gran día"
    if (occasion != Occasion.ANNIVERSARY) return occasion.countdownName
    val name = dates.ownDateOn(targetDay(calendar))?.let { dates.anniversaryNames[it] }
    return name?.let(::inRunningText) ?: occasion.countdownName
}

/** The first words a name lowercases in running text (answer 107): the articles and the possessives. */
private val RunningTextLowercase = setOf(
    "el", "la", "los", "las", "lo", "un", "una", "unos", "unas",
    "mi", "mis", "tu", "tus", "su", "sus", "nuestro", "nuestra", "nuestros", "nuestras",
)

private val spanish: Locale = Locale.forLanguageTag("es")

/**
 * A couple's [name] for a date as running text says it (answer 107): its first
 * word lowercased when it is an article or a possessive («El día que nos
 * conocimos» → «Faltan 17 días para el día que nos conocimos»); otherwise as
 * written («Faltan 17 días para Aniversario de novios»).
 */
internal fun inRunningText(name: String): String {
    val first = name.substringBefore(' ')
    val lowered = first.lowercase(spanish)
    return if (lowered in RunningTextLowercase) lowered + name.substring(first.length) else name
}

/** The calendar's target day, in its zone. */
internal fun targetDay(calendar: Calendar): LocalDate = calendar.targetDate.atZone(calendar.timeZone).toLocalDate()

/** The sheet for [target], named [name], seen on [today]; null once [target] has passed. */
fun countdownSheet(today: LocalDate, target: LocalDate, name: String): CountdownSheet? {
    val days = ChronoUnit.DAYS.between(today, target)
    val text = countdownText(days, name) ?: return null
    val weekdayDate = sheetDateFormat.format(target)
    return CountdownSheet(
        lead = when (days) {
            0L -> null
            1L -> "Falta"
            else -> "Faltan"
        },
        number = days.takeIf { it > 0 },
        rest = when (days) {
            0L -> text
            1L -> "día para\n$name"
            else -> "días para\n$name"
        },
        date = weekdayDate.replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) },
        year = target.year,
        spoken = "$text, $weekdayDate",
    )
}
