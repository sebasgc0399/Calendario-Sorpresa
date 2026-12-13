package com.calendariosorpresas.app.ui.picker

import java.time.DateTimeException
import java.time.Month
import java.time.MonthDay
import java.util.Locale

/*
 * The picker's dates (U2.1, U2.3, U2.4): a month and a day with no year, so
 * February keeps its 29th (answer 83 places it on 28 February in the other
 * years; that is the calendars' rule, not the picker's). A date is stored as
 * "--MM-DD", the format the couple doc's rules check (U2.6:
 * ^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$); the rules only check the
 * format, so the client refuses the impossible dates (02-30, 04-31).
 */

/** The rules' format for a stored birthday or anniversary. */
private val STORED_DATE = Regex("^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$")

/** The days [month]'s page offers (1-12): FEB 1-29; APR, JUN, SEP and NOV 1-30; the rest 1-31. */
internal fun daysInMonth(month: Int): Int = Month.of(month).maxLength()

/** The date [text] stores ("--04-07"), or null when it is missing, not in the rules' format, or impossible. */
internal fun parsePickerDate(text: String?): MonthDay? {
    val match = text?.let(STORED_DATE::matchEntire) ?: return null
    val (month, day) = match.destructured
    return try {
        MonthDay.of(month.toInt(), day.toInt())
    } catch (impossible: DateTimeException) {
        null
    }
}

/** [date] as it is stored: "--MM-DD", zero-padded ("--04-07"). */
internal fun formatPickerDate(date: MonthDay): String = String.format(Locale.ROOT, "--%02d-%02d", date.monthValue, date.dayOfMonth)
