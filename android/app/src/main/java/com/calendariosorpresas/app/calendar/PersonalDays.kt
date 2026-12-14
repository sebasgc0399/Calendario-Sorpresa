package com.calendariosorpresas.app.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import java.time.temporal.TemporalAdjusters

/**
 * A special day as it comes back every year: on the same day of the year
 * ([Fixed]) or on a weekday of its month ([NthWeekday]), so its date is
 * computed for each year ([inYear]).
 */
sealed interface AnnualDate {
    /** The month it always falls in: the month rule plans its calendar there (U2.6). */
    val month: Month

    /** Its date in [year]. */
    fun inYear(year: Int): LocalDate

    /** The same day every year; 29 February is the 28th in a year that has none (answer 83 A). */
    data class Fixed(val day: MonthDay) : AnnualDate {
        override val month: Month get() = day.month

        override fun inYear(year: Int): LocalDate = day.atYear(year)
    }

    /** The [ordinal]th [weekday] of [month], 1 to 4: «el tercer sábado de septiembre». */
    data class NthWeekday(override val month: Month, val ordinal: Int, val weekday: DayOfWeek) : AnnualDate {
        init {
            require(ordinal in 1..4) { "Every month has a 1st to 4th $weekday, not always a 5th" }
        }

        override fun inYear(year: Int): LocalDate =
            LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, weekday))
    }
}

/**
 * A day a member marks as their own (special-day-names S9), stored by [id] in
 * `couples/{id}.personalDays.<uid>`, and its own [occasion] under that id. A
 * marked day is a special day of the couple, like a birthday, and its month
 * gets a calendar from the partner to its owner; unlike a birthday, it never
 * stops its owner from building that month. The declaration order is the
 * order a member's list is stored and read in.
 */
enum class PersonalDay(val occasion: Occasion, val date: AnnualDate) {
    WOMENS_DAY(Occasion.WOMENS_DAY, AnnualDate.Fixed(MonthDay.of(Month.MARCH, 8))),
    MENS_DAY_CO(Occasion.MENS_DAY_CO, AnnualDate.Fixed(MonthDay.of(Month.MARCH, 19))),
    MENS_DAY_MX(Occasion.MENS_DAY_MX, AnnualDate.Fixed(MonthDay.of(Month.NOVEMBER, 19))),
    ENGINEERS_DAY_CO(Occasion.ENGINEERS_DAY_CO, AnnualDate.Fixed(MonthDay.of(Month.AUGUST, 17))),
    ENGINEERS_DAY_MX(Occasion.ENGINEERS_DAY_MX, AnnualDate.Fixed(MonthDay.of(Month.JULY, 1))),
    MOTHERS_DAY_CO(Occasion.MOTHERS_DAY_CO, AnnualDate.NthWeekday(Month.MAY, 2, DayOfWeek.SUNDAY)),
    MOTHERS_DAY_MX(Occasion.MOTHERS_DAY_MX, AnnualDate.Fixed(MonthDay.of(Month.MAY, 10))),
    ;

    /** The stored id, its occasion's: "womens-day". */
    val id: String get() = occasion.id

    companion object {
        /** The personal day stored as [id]; null for an id this version does not know. */
        fun fromId(id: String): PersonalDay? = entries.firstOrNull { it.id == id }
    }
}

/**
 * [date] in the first year whose month of [date] has not ended on [today], so
 * the current month counts even once its day has passed.
 */
fun nextOccurrence(date: AnnualDate, today: LocalDate): LocalDate {
    val year = if (date.month.value >= today.monthValue) today.year else today.year + 1
    return date.inYear(year)
}
