package com.calendariosorpresas.app.calendar

import java.time.Instant
import java.time.YearMonth

/** What the grid reads from a day document. */
data class StoredDay(val id: String, val unlockAt: Instant)

/** The month a calendar covers: the month of its target date, in its zone. */
fun Calendar.month(): YearMonth = YearMonth.from(targetDate.atZone(timeZone))

/** The day id convention: the two-digit, zero-padded day number ("01" to "31"). */
fun dayId(number: Int): String = number.toString().padStart(2, '0')

/**
 * Every day of the calendar's month, 28 to 31, keyed by its day number in
 * [stored]. A day without a day document still shows: it opens, for display
 * only, at local midnight of its date in the calendar's zone. The real lock is
 * the surprise's `unlockAt`, checked by `firestore.rules` with the server clock.
 */
fun monthDays(calendar: Calendar, stored: Map<Int, StoredDay>): List<CalendarDay> {
    val month = calendar.month()
    return (1..month.lengthOfMonth()).map { number ->
        val date = month.atDay(number)
        val day = stored[number]
        CalendarDay(
            id = day?.id ?: dayId(number),
            number = number,
            date = date,
            unlockAt = day?.unlockAt ?: date.atStartOfDay(calendar.timeZone).toInstant(),
        )
    }
}

/** Empty cells before day 1 in a week that starts on Monday. */
fun leadingBlanks(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - 1

/**
 * The calendar to show among several of one role: the earliest whose month has
 * not ended yet in its zone, or else the latest one. Browsing the past ones (the
 * album) comes later.
 */
fun List<Calendar>.currentAt(now: Instant): Calendar? {
    val byDate = sortedBy { it.targetDate }
    return byDate.firstOrNull { calendar ->
        val today = now.atZone(calendar.timeZone).toLocalDate()
        !calendar.month().atEndOfMonth().isBefore(today)
    } ?: byDate.lastOrNull()
}
