package com.calendariosorpresas.app.calendar

import java.time.Instant
import java.time.YearMonth

/** A calendar in the album, with the side the user had in it. */
data class AlbumEntry(val calendar: Calendar, val role: Role)

/** Whether the calendar's month has ended in its own zone: the last day is behind [now]. */
fun Calendar.isMonthOver(now: Instant): Boolean =
    month().atEndOfMonth().isBefore(now.atZone(timeZone).toLocalDate())

/** Within a month, the calendar the user opened first, as on the home screen. */
private val roleOrder = listOf(Role.RECIPIENT, Role.BUILDER)

/**
 * The album (requirement 11, "Queda como álbum de recuerdos"): every calendar of
 * the user whose month has ended, from both sides, the newest month first.
 */
fun albumEntries(calendars: UserCalendars, now: Instant): List<AlbumEntry> =
    roleOrder
        .flatMap { role -> calendars.of(role).map { AlbumEntry(it, role) } }
        .filter { it.calendar.isMonthOver(now) }
        .sortedWith(
            compareByDescending<AlbumEntry> { it.calendar.month() }
                .thenBy { roleOrder.indexOf(it.role) },
        )

/**
 * The album's [entries] under their months (board Album-Lista), in the order
 * [albumEntries] gave them: the newest month first.
 */
fun albumMonths(entries: List<AlbumEntry>): List<Pair<YearMonth, List<AlbumEntry>>> =
    entries.groupBy { it.calendar.month() }.toList()
