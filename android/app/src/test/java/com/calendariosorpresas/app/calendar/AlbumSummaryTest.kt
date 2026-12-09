package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * «Lo que guardó diciembre» (board Album-Mes): how many days of the month held
 * each type, in the board's order, then the days left empty.
 */
class AlbumSummaryTest {
    private fun day(number: Int, empty: Boolean = false, grace: Boolean = false): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        val opens = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        return CalendarDay(
            id = dayId(number),
            number = number,
            date = date,
            unlockAt = opens,
            emptyAt = if (empty) opens.plusSeconds(86_460) else null,
            grace = grace,
        )
    }

    private fun spoken(tallies: List<AlbumTally>) = tallies.map { "${it.count} ${tallyLabel(it.type, it.count)}" }

    @Test
    fun theBoardsDecemberCountsEachTypeInTheBoardsOrderThenTheEmptyDays() {
        val board = mapOf(
            SurpriseType.MESSAGE to listOf(1, 6, 10, 13, 16, 21, 26, 29),
            SurpriseType.PHOTO to listOf(2, 9, 14, 18, 23, 27, 31),
            SurpriseType.VOUCHER to listOf(3, 11, 17, 25),
            SurpriseType.AUDIO to listOf(4, 24),
            SurpriseType.VIDEO to listOf(5, 12, 20, 28),
            SurpriseType.CHALLENGE to listOf(8, 15, 22, 30),
        )
        val types = board.flatMap { (type, numbers) -> numbers.map { dayId(it) to type } }.toMap()
        val days = (1..31).map { day(it, empty = it == 7 || it == 19) }
        assertEquals(
            listOf("8 mensajes", "7 fotos", "4 vídeos", "4 vales", "2 audios", "4 retos", "2 vacíos"),
            spoken(albumTallies(days, types)),
        )
    }

    @Test
    fun aKindTheMonthDidNotHoldIsLeftOutAndADayWithoutATypeCountsNowhere() {
        val days = (1..4).map { day(it) }
        val types = mapOf("01" to SurpriseType.PHOTO, "02" to SurpriseType.PHOTO, "03" to SurpriseType.AUDIO)
        assertEquals(listOf("2 fotos", "1 audio"), spoken(albumTallies(days, types)))
    }

    @Test
    fun anEmptyDayCountsAsEmptyWhateverTypeItWasGivenButAGraceDayCountsNowhere() {
        // A grace day cost no X, so it is not counted beside the ✕ (the user: «Sí, sácalos del conteo de vacíos»).
        val days = listOf(day(1, empty = true), day(2, empty = true, grace = true), day(3))
        val types = mapOf("01" to SurpriseType.MESSAGE, "02" to SurpriseType.PHOTO, "03" to SurpriseType.MESSAGE)
        assertEquals(listOf("1 mensaje", "1 vacío"), spoken(albumTallies(days, types)))
    }

    @Test
    fun aGraceMonthLeftEmptyHasNothingToCount() {
        val days = listOf(day(1, empty = true, grace = true), day(2, empty = true, grace = true))
        assertEquals(emptyList<AlbumTally>(), albumTallies(days, emptyMap()))
    }

    @Test
    fun aMonthWithASurpriseItCouldNotReadHasNoSummary() {
        // A member who owes reads only the days they opened: a count of those would pass for the month's.
        val days = (1..3).map { day(it) }
        val partial = DayFillReading(mapOf("01" to DayFill(SurpriseType.MESSAGE, filled = true)), complete = false)
        assertEquals(emptyList<AlbumTally>(), monthTallies(days, daysFailed = false, reading = partial))
    }

    @Test
    fun aMonthIsCountedOnlyOnceItsDaysAndEverySurpriseWereRead() {
        val days = listOf(day(1), day(2, empty = true))
        val complete = DayFillReading(mapOf("01" to DayFill(SurpriseType.PHOTO, filled = true)), complete = true)
        assertEquals(emptyList<AlbumTally>(), monthTallies(days, daysFailed = true, reading = complete))
        assertEquals(emptyList<AlbumTally>(), monthTallies(days, daysFailed = false, reading = null))
        assertEquals(listOf("1 foto", "1 vacío"), spoken(monthTallies(days, daysFailed = false, reading = complete)))
    }

    @Test
    fun oneOfAKindIsSingular() {
        assertEquals(
            listOf("mensaje", "foto", "vídeo", "vale", "audio", "reto", "vacío"),
            (SurpriseType.entries + null).map { tallyLabel(it, 1) },
        )
    }

    @Test
    fun theSummaryIsTitledWithItsMonth() {
        assertEquals("Lo que guardó diciembre", albumSummaryTitle(YearMonth.of(2026, 12)))
        assertEquals("Lo que guardó septiembre", albumSummaryTitle(YearMonth.of(2027, 9)))
    }
}
