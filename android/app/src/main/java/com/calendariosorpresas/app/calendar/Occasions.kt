package com.calendariosorpresas.app.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import java.time.temporal.ChronoUnit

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
    SpecialDay(MonthDay.of(Month.FEBRUARY, 14), Occasion.VALENTINES),
    // "24 diciembre navidad".
    SpecialDay(MonthDay.of(Month.DECEMBER, 24), Occasion.CHRISTMAS),
    // "4 diciembre aniversario".
    SpecialDay(MonthDay.of(Month.DECEMBER, 4), Occasion.ANNIVERSARY),
    // "9 julio aniversario".
    SpecialDay(MonthDay.of(Month.JULY, 9), Occasion.ANNIVERSARY),
)

fun specialDayOn(date: LocalDate): SpecialDay? {
    val monthDay = MonthDay.from(date)
    return SPECIAL_DAYS.firstOrNull { it.date == monthDay }
}

/**
 * The countdown to the calendar's occasion, in whole days between today and its
 * target date, both in the calendar's zone. Null once the date has passed.
 */
fun countdown(calendar: Calendar, now: Instant): String? {
    val today = now.atZone(calendar.timeZone).toLocalDate()
    val target = calendar.targetDate.atZone(calendar.timeZone).toLocalDate()
    val name = Occasion.fromId(calendar.occasion)?.countdownName ?: "el gran día"
    val days = ChronoUnit.DAYS.between(today, target)
    return when {
        days < 0 -> null
        days == 0L -> "¡Hoy es $name!"
        days == 1L -> "Falta 1 día para $name"
        else -> "Faltan $days días para $name"
    }
}
