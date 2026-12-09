package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.Calendar
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.month
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** What a local notice tells. */
enum class NoticeKind {
    /** To the recipient, when a day opens: its surprise is waiting (requirement 7). */
    SURPRISE_WAITING,

    /**
     * To the builder, every evening from [REMINDER_LEAD_DAYS] days before the
     * month: the calendar still has empty days (requirement 4, answers 40 and 54).
     */
    FILL_REMINDER,

    /**
     * To the builder, every [HEADS_UP_INTERVAL_DAYS] days before the daily
     * reminders start: the calendar is coming and has empty days (requirement 4,
     * answer 40: "Un aviso cada dos semanas").
     */
    FILL_HEADS_UP,
}

/**
 * How late after its time a notice of this kind may go off, so the phone can
 * batch it with other alarms; null for as close to its time as an inexact
 * alarm allows.
 */
val NoticeKind.window: Duration?
    get() = when (this) {
        NoticeKind.SURPRISE_WAITING -> null
        NoticeKind.FILL_REMINDER, NoticeKind.FILL_HEADS_UP -> REMINDER_WINDOW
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

/**
 * "La cuenta empieza desde 15 días antes de que inicie el mes" (requirement
 * 4); the daily reminder starts then ("15 días antes", answer 54).
 */
const val REMINDER_LEAD_DAYS = 15L

/**
 * "todos los días entre 6 y 7 pm" (answer 40): the builder's notices go off
 * between [REMINDER_TIME] and [REMINDER_WINDOW] later, in the phone's zone.
 * One hour is also what Android 12 and later promise for an inexact alarm.
 */
val REMINDER_TIME: LocalTime = LocalTime.of(18, 0)

/** The width of the builder's evening window, from [REMINDER_TIME]. */
val REMINDER_WINDOW: Duration = Duration.ofHours(1)

/** "Un aviso cada dos semanas" (answer 40): the days between two heads-ups. */
const val HEADS_UP_INTERVAL_DAYS = 14L

/**
 * The heads-ups before the daily reminders start: the first one comes
 * 43 days before the month ("en noviembre para diciembre, se daría desde
 * octubre un aviso", requirement 4).
 */
const val HEADS_UP_COUNT = 2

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
 * For the builder, in time order, at [REMINDER_TIME] in [zone]: one
 * [NoticeKind.FILL_REMINDER] each evening from [REMINDER_LEAD_DAYS] days
 * before the month of [calendar] starts until the eve of its last day, and
 * before the first one [HEADS_UP_COUNT] [NoticeKind.FILL_HEADS_UP] notices,
 * [HEADS_UP_INTERVAL_DAYS] days apart. Only the ones still ahead of [now];
 * whether empty days remain is checked again when each one goes off.
 */
fun fillReminders(calendar: Calendar, now: Instant, zone: ZoneId): List<Notice> {
    val month = calendar.month()
    val firstEvening = month.atDay(1).minusDays(REMINDER_LEAD_DAYS)
    val lastEvening = month.atEndOfMonth().minusDays(1)
    val headsUps = (HEADS_UP_COUNT downTo 1).map { n ->
        NoticeKind.FILL_HEADS_UP to firstEvening.minusDays(n * HEADS_UP_INTERVAL_DAYS)
    }
    val daily = generateSequence(firstEvening) { it.plusDays(1) }
        .takeWhile { !it.isAfter(lastEvening) }
        .map { NoticeKind.FILL_REMINDER to it }
    return (headsUps + daily)
        .map { (kind, date) -> kind to date.atTime(REMINDER_TIME).atZone(zone).toInstant() }
        .filter { (_, at) -> at.isAfter(now) }
        .map { (kind, at) -> Notice(kind, calendar.id, calendar.title, null, at) }
}
