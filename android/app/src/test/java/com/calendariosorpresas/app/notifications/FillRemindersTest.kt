package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The builder's fill reminders (requirement 4, answers 40 and 54): every
 * evening between 18:00 and 19:00 from 15 days before the month to the eve of
 * its last day, and before that a heads-up every two weeks.
 */
class FillRemindersTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val madrid = ZoneId.of("Europe/Madrid")

    private val christmas = Calendar(
        id = "c1",
        title = "Navidad 2026",
        occasion = "christmas",
        builderUid = "builder",
        recipientUid = "recipient",
        targetDate = Instant.parse("2026-12-24T05:00:00Z"),
        timeZone = bogota,
        palette = null,
    )

    @Test
    fun dailyFromFifteenDaysBeforeTheMonthToTheEveOfItsLastDay() {
        val daily = fillReminders(christmas, Instant.parse("2026-10-01T12:00:00Z"), bogota)
            .filter { it.kind == NoticeKind.FILL_REMINDER }
            .map { it.at.atZone(bogota).toLocalDate() }

        val expected = generateSequence(LocalDate.of(2026, 11, 16)) { it.plusDays(1) }
            .takeWhile { !it.isAfter(LocalDate.of(2026, 12, 30)) }
            .toList()
        assertEquals(expected, daily)
    }

    @Test
    fun twoHeadsUpsTwoWeeksApartBeforeTheDailyReminders() {
        val headsUps = fillReminders(christmas, Instant.parse("2026-10-01T12:00:00Z"), bogota)
            .filter { it.kind == NoticeKind.FILL_HEADS_UP }
            .map { it.at.atZone(bogota).toLocalDate() }

        // "en noviembre para diciembre, se daría desde octubre un aviso".
        assertEquals(listOf(LocalDate.of(2026, 10, 19), LocalDate.of(2026, 11, 2)), headsUps)
    }

    @Test
    fun everyNoticeOpensTheSixToSevenWindowInThePhoneZone() {
        // Madrid leaves summer time on 25 October 2026: 18:00 stays 18:00 on both sides.
        val notices = fillReminders(christmas, Instant.parse("2026-10-01T12:00:00Z"), madrid)

        assertTrue(notices.all { it.at.atZone(madrid).toLocalTime() == LocalTime.of(18, 0) })
        assertEquals(Instant.parse("2026-10-19T16:00:00Z"), notices.first().at)
        assertEquals(Instant.parse("2026-11-02T17:00:00Z"), notices[1].at)
        assertEquals(Duration.ofHours(1), NoticeKind.FILL_REMINDER.window)
        assertEquals(Duration.ofHours(1), NoticeKind.FILL_HEADS_UP.window)
        assertEquals(null, NoticeKind.SURPRISE_WAITING.window)
    }

    @Test
    fun onlyTheNoticesStillAhead() {
        // 18:30 on 20 November in Bogotá: that evening's window has started.
        val notices = fillReminders(christmas, Instant.parse("2026-11-20T23:30:00Z"), bogota)

        assertTrue(notices.none { it.kind == NoticeKind.FILL_HEADS_UP })
        assertEquals(LocalDate.of(2026, 11, 21), notices.first().at.atZone(bogota).toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 30), notices.last().at.atZone(bogota).toLocalDate())
    }

    @Test
    fun nothingOnceTheLastEveningHasPassed() {
        assertEquals(emptyList<Notice>(), fillReminders(christmas, Instant.parse("2026-12-31T00:00:00Z"), bogota))
    }
}
