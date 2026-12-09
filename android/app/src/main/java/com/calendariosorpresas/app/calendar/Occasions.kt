package com.calendariosorpresas.app.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The occasions a calendar can be for, by the `occasion` id stored on it.
 * [title] names a special day on its tile; [countdownName] completes the
 * countdown ("Faltan 17 días para Navidad").
 */
enum class Occasion(val id: String, val title: String, val countdownName: String) {
    CHRISTMAS("christmas", "Navidad", "Navidad"),
    VALENTINES("valentines", "San Valentín", "San Valentín"),
    ANNIVERSARY("anniversary", "Aniversario", "el aniversario"),
    BIRTHDAY("birthday", "Cumpleaños", "el cumpleaños"),
    ;

    companion object {
        fun fromId(id: String): Occasion? = entries.firstOrNull { it.id == id }
    }
}

/** A day that is special to the couple; its builder picks the surprise type by hand. */
data class SpecialDay(val date: MonthDay, val occasion: Occasion)

private val VALENTINES_DAY = MonthDay.of(Month.FEBRUARY, 14)
private val JULY_ANNIVERSARY = MonthDay.of(Month.JULY, 9)

/**
 * The date the Christmas calendar counts down to: the 24th, the day the
 * partner named ("24 diciembre navidad"), confirmed by the user ("El 24").
 */
val CHRISTMAS_DATE: MonthDay = MonthDay.of(Month.DECEMBER, 24)

/**
 * The six special days, from the partner's answer 20. December holds two of
 * them (the 4th and the 24th) in one calendar.
 */
val SPECIAL_DAYS = listOf(
    // "3 noviembre su cumpleaños": the developer's birthday.
    SpecialDay(MonthDay.of(Month.NOVEMBER, 3), Occasion.BIRTHDAY),
    // "7 abril mi cumpleaños": the partner's birthday.
    SpecialDay(MonthDay.of(Month.APRIL, 7), Occasion.BIRTHDAY),
    // "14 febrero san valentin".
    SpecialDay(VALENTINES_DAY, Occasion.VALENTINES),
    // "24 diciembre navidad".
    SpecialDay(MonthDay.of(Month.DECEMBER, 24), Occasion.CHRISTMAS),
    // "4 diciembre aniversario".
    SpecialDay(MonthDay.of(Month.DECEMBER, 4), Occasion.ANNIVERSARY),
    // "9 julio aniversario".
    SpecialDay(JULY_ANNIVERSARY, Occasion.ANNIVERSARY),
)

/** The two birthdays among the special days: 3 November and 7 April. */
val BIRTHDAYS: List<MonthDay> = SPECIAL_DAYS.filter { it.occasion == Occasion.BIRTHDAY }.map { it.date }

/** The other one of the two [BIRTHDAYS]. */
fun otherBirthday(birthday: MonthDay): MonthDay = BIRTHDAYS.first { it != birthday }

fun specialDayOn(date: LocalDate): SpecialDay? {
    val monthDay = MonthDay.from(date)
    return SPECIAL_DAYS.firstOrNull { it.date == monthDay }
}

/** A calendar a builder makes: its occasion and the date it counts down to. */
data class PlannedCalendar(val occasion: Occasion, val date: LocalDate)

/**
 * The calendars a builder makes for their partner, each on the next time its
 * month comes, the current month included. Both of them build Christmas (which
 * also holds the 4 December anniversary), Valentine's Day and the July
 * anniversary; a birthday month has one calendar, built for the person whose
 * birthday it is (requirement 1, answer 21), so each builds only the partner's.
 * Without a known [partnerBirthday], the birthday calendar waits.
 */
fun plannedCalendars(partnerBirthday: MonthDay?, today: LocalDate): List<PlannedCalendar> =
    listOfNotNull(
        Occasion.CHRISTMAS to CHRISTMAS_DATE,
        Occasion.VALENTINES to VALENTINES_DAY,
        Occasion.ANNIVERSARY to JULY_ANNIVERSARY,
        partnerBirthday?.let { Occasion.BIRTHDAY to it },
    ).map { (occasion, date) -> PlannedCalendar(occasion, nextOccurrence(date, today)) }

/** [date] in the first year whose month of [date] has not ended on [today]. */
fun nextOccurrence(date: MonthDay, today: LocalDate): LocalDate {
    val year = if (date.monthValue >= today.monthValue) today.year else today.year + 1
    return date.atYear(year)
}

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
 * Null once the date has passed.
 */
fun countdownSheet(calendar: Calendar, now: Instant): CountdownSheet? =
    countdownSheetAt(calendar, daysLeft(calendar, now))

/** Whole days from [now] to the calendar's target date, both in its zone; negative once it passed. */
fun daysLeft(calendar: Calendar, now: Instant): Long =
    ChronoUnit.DAYS.between(now.atZone(calendar.timeZone).toLocalDate(), targetDay(calendar))

/**
 * The calendar's sheet as it read with [daysLeft] to go: the one the daily
 * ritual tears off shows the last count the person saw. Null for a past date.
 */
fun countdownSheetAt(calendar: Calendar, daysLeft: Long): CountdownSheet? {
    val target = targetDay(calendar)
    return countdownSheet(
        today = target.minusDays(daysLeft),
        target = target,
        name = Occasion.fromId(calendar.occasion)?.countdownName ?: "el gran día",
    )
}

private fun targetDay(calendar: Calendar): LocalDate = calendar.targetDate.atZone(calendar.timeZone).toLocalDate()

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
