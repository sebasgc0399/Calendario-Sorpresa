package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

/**
 * The days each person has opened, and the sheets «¡Tienes una sorpresa!»
 * they have seen, on this device only, as [PencilSeen] keeps its marks.
 *
 * - [markOpened]: the day's first open, which lands with `CONFIRM` (abrir-dia,
 *   "Finger and time": `!opened(person, day)` for any day that can be opened,
 *   written when `CONFIRM` fires; the sheet's hand-off writes the same flag).
 * - [markAvisoSeen]: the sheet's peel, or its special circle, was seen that
 *   day, so it rises again in the short variant (sorpresa §3).
 *
 * Neither is the server's seen mark (`OpensRepository.markSeen`), which
 * notifies the builder: these never leave the device. They live in their own
 * preferences file, so the pencil store's pruning never reaches them.
 */
class OpenedDays(private val preferences: SharedPreferences) {

    private fun key(person: String) = "opened_days_$person"

    private fun snapshot(person: String): Set<String> =
        preferences.getStringSet(key(person), null)?.toSet().orEmpty()

    /** Whether [person] has opened [calendarId]'s [date] on this device. */
    fun isOpened(person: String, calendarId: String, date: LocalDate): Boolean =
        OpenedDayIds.opened(calendarId, date) in snapshot(person)

    /** Records [person]'s open of [calendarId]'s [date]; true only the first time, when `CONFIRM` fires. */
    fun markOpened(person: String, calendarId: String, date: LocalDate): Boolean =
        mark(person, OpenedDayIds.opened(calendarId, date))

    /** Whether [person] has seen the sheet's peel (or circle) for [calendarId]'s [date]. */
    fun isAvisoSeen(person: String, calendarId: String, date: LocalDate): Boolean =
        OpenedDayIds.aviso(calendarId, date) in snapshot(person)

    /** Records that [person] saw the sheet's peel (or circle) for [calendarId]'s [date]; true only the first time. */
    fun markAvisoSeen(person: String, calendarId: String, date: LocalDate): Boolean =
        mark(person, OpenedDayIds.aviso(calendarId, date))

    private fun mark(person: String, id: String): Boolean {
        val seen = snapshot(person)
        if (id in seen) return false
        // A new set: Android forbids changing the one getStringSet hands out.
        preferences.edit().putStringSet(key(person), seen + id).apply()
        return true
    }

    companion object {
        /** The preferences file, apart from the pencil store's. */
        const val FILE = "opened_days"

        fun of(context: Context) = OpenedDays(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))
    }
}

/** The flags' ids, shaped as [MarkIds]': the flag, then the calendar (both calendars of a month share dates), then the date. */
object OpenedDayIds {
    /** [calendarId]'s [date] was opened: its first landing confirmed. */
    fun opened(calendarId: String, date: LocalDate) = "abierto/$calendarId/$date"

    /** The sheet for [calendarId]'s [date] peeled (or drew its circle) once. */
    fun aviso(calendarId: String, date: LocalDate) = "aviso/$calendarId/$date"
}
