package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.Calendar
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.month
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** What a local notice tells. */
enum class NoticeKind {
    /** To the recipient, when a day opens: its surprise is waiting (requirement 7). */
    SURPRISE_WAITING,

    /** To the builder, in the evening: the calendar still has empty days (requirement 4). */
    FILL_REMINDER,
}

/**
 * One local notice, posted by an alarm at [at]. [dayNumber] is the day that
 * opens, for [NoticeKind.SURPRISE_WAITING] only.
 */
data class Notice(
    val kind: NoticeKind,
    val calendarId: String,
    val calendarTitle: String,
    val dayNumber: Int?,
    val at: Instant,
) {
    /** Names the notice's alarm: scheduling the same notice again replaces it. */
    val key: String get() = "${kind.name}/$calendarId/${at.toEpochMilli()}"
}

/** "La cuenta empieza desde 15 días antes de que inicie el mes" (requirement 4). */
const val REMINDER_LEAD_DAYS = 15L

/** The hour of the builder's evening reminder, in the phone's zone. */
val REMINDER_TIME: LocalTime = LocalTime.of(20, 0)

/**
 * For the recipient: one notice when each day of [calendar] opens, for the
 * days still ahead. Every day gets one, because the recipient cannot read
 * which days already hold a surprise before they open.
 */
fun surpriseNotices(calendar: Calendar, days: List<CalendarDay>, now: Instant): List<Notice> =
    days.filter { it.unlockAt.isAfter(now) }.map { day ->
        Notice(NoticeKind.SURPRISE_WAITING, calendar.id, calendar.title, day.number, day.unlockAt)
    }

/**
 * For the builder: one reminder each evening at [REMINDER_TIME] in [zone],
 * from [REMINDER_LEAD_DAYS] days before the month of [calendar] starts until
 * the eve of its last day, for the evenings still ahead. Whether empty days
 * remain is checked again when each reminder goes off.
 */
fun fillReminders(calendar: Calendar, now: Instant, zone: ZoneId): List<Notice> {
    val month = calendar.month()
    val firstEvening = month.atDay(1).minusDays(REMINDER_LEAD_DAYS)
    val lastEvening = month.atEndOfMonth().minusDays(1)
    return generateSequence(firstEvening) { it.plusDays(1) }
        .takeWhile { !it.isAfter(lastEvening) }
        .map { date -> date.atTime(REMINDER_TIME).atZone(zone).toInstant() }
        .filter { it.isAfter(now) }
        .map { at -> Notice(NoticeKind.FILL_REMINDER, calendar.id, calendar.title, null, at) }
        .toList()
}
