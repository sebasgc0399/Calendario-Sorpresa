package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * What the daily ritual remembers on this device, per person, as [PencilSeen]
 * does: the day it last played, set when it starts, so a second open that day
 * (or an app killed mid-ritual) shows the board at rest; and the last count
 * each calendar's sheet showed, which the next ritual tears off.
 */
class RitualSeen(private val preferences: SharedPreferences) {

    private fun dayKey(person: String) = "ritual_day_$person"

    private fun countKey(person: String, calendarId: String) = "ritual_count_${person}_$calendarId"

    /** The day the ritual last played for [person], or null. */
    fun lastRitual(person: String): LocalDate? = preferences.getString(dayKey(person), null)?.let {
        try {
            LocalDate.parse(it)
        } catch (e: DateTimeParseException) {
            null
        }
    }

    /** Records that the ritual played for [person] on [day]. */
    fun markRitual(person: String, day: LocalDate) {
        preferences.edit().putString(dayKey(person), day.toString()).apply()
    }

    /** The count [person] last saw on [calendarId]'s sheet, or null. */
    fun lastCount(person: String, calendarId: String): Long? {
        val key = countKey(person, calendarId)
        return if (preferences.contains(key)) preferences.getLong(key, 0L) else null
    }

    /** Records that [person] saw [count] on [calendarId]'s sheet. */
    fun saveCount(person: String, calendarId: String, count: Long) {
        preferences.edit().putLong(countKey(person, calendarId), count).apply()
    }

    companion object {
        fun of(context: Context) = RitualSeen(context.getSharedPreferences("ritual_seen", Context.MODE_PRIVATE))
    }
}
