package com.calendariosorpresas.app.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * What the grid reads from a day document. [emptyAt]: when the midnight job
 * found the day without a surprise and left it empty for good (answer 29).
 * [grace]: the midnight job left it empty in a grace month, so it cost no X
 * (front A's S25); only the server writes it, and an absent field reads as false.
 */
data class StoredDay(
    val id: String,
    val unlockAt: Instant,
    val emptyAt: Instant? = null,
    val grace: Boolean = false,
)

/** The month a calendar covers: the month of its target date, in its zone. */
fun Calendar.month(): YearMonth = YearMonth.from(targetDate.atZone(timeZone))

/** The day id convention: the two-digit, zero-padded day number ("01" to "31"). */
fun dayId(number: Int): String = number.toString().padStart(2, '0')

/**
 * The moment [date] opens: local midnight in [zone] ("a las 12 de la noche").
 * On a day that starts with a daylight saving jump, the first valid time.
 */
fun opensAt(date: LocalDate, zone: ZoneId): Instant = date.atStartOfDay(zone).toInstant()

/**
 * Every date of [month], 28 to 31, with the moment it opens in [zone]: what a
 * new calendar stores as each day's `unlockAt`, the value the lock relies on.
 */
fun monthOpenings(month: YearMonth, zone: ZoneId): List<Pair<LocalDate, Instant>> =
    (1..month.lengthOfMonth()).map { day ->
        val date = month.atDay(day)
        date to opensAt(date, zone)
    }

/**
 * Every day of the calendar's month, 28 to 31, keyed by its day number in
 * [stored]. A day without a day document still shows: it opens, for display
 * only, at local midnight of its date in the calendar's zone. The real lock is
 * the surprise's `unlockAt`, checked by `firestore.rules` with the server clock.
 * A day that opened by the calendar's [Calendar.createdAt] and that the midnight
 * job did not mark is [CalendarDay.beforeCalendar].
 */
fun monthDays(calendar: Calendar, stored: Map<Int, StoredDay>): List<CalendarDay> =
    monthOpenings(calendar.month(), calendar.timeZone).map { (date, opens) ->
        val day = stored[date.dayOfMonth]
        val unlockAt = day?.unlockAt ?: opens
        val emptyAt = day?.emptyAt
        CalendarDay(
            id = day?.id ?: dayId(date.dayOfMonth),
            number = date.dayOfMonth,
            date = date,
            unlockAt = unlockAt,
            emptyAt = emptyAt,
            grace = day?.grace ?: false,
            beforeCalendar = emptyAt == null && calendar.createdAt?.let { !unlockAt.isAfter(it) } == true,
        )
    }

/** Empty cells before day 1 in a week that starts on Monday. */
fun leadingBlanks(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - 1

/**
 * The calendar to show among several of one role: the earliest whose month has
 * not ended yet in its zone, or else the latest one. The ended ones are browsed
 * in the album ([albumEntries]).
 */
fun List<Calendar>.currentAt(now: Instant): Calendar? {
    val byDate = sortedBy { it.targetDate }
    return byDate.firstOrNull { !it.isMonthOver(now) } ?: byDate.lastOrNull()
}
