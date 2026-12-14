package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * What the calendar makes of the day fills (L23): the type's glyph on the days
 * the person opened (board Main), the builder's «Lleno», «Sorteado» and «Por
 * llenar» (board Cal-Armo), its «Por llenar» card, and which days are read.
 */
class CalendarFillTest {
    private val zone = ZoneId.of("America/Bogota")
    private val today = LocalDate.of(2026, 12, 9)

    // 10:00 in Bogotá on Wednesday the 9th: days 1 to 9 are open.
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val emptied = Instant.parse("2026-12-08T05:00:00Z")

    private fun day(number: Int, emptyAt: Instant? = null, grace: Boolean = false): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        return CalendarDay(dayId(number), number, date, opensAt(date, zone), emptyAt, grace)
    }

    private val december = Calendar(
        id = "cal-dic",
        title = "Navidad",
        occasion = "navidad",
        builderUid = "ana",
        recipientUid = "beto",
        targetDate = YearMonth.of(2026, 12).atDay(24).atStartOfDay(zone).toInstant(),
        timeZone = zone,
        palette = null,
    )

    private val message = DayFill(SurpriseType.MESSAGE, filled = true)
    private val voucherDrawn = DayFill(SurpriseType.VOUCHER, filled = false)
    private val photo = DayFill(SurpriseType.PHOTO, filled = true)

    // Days 4 and 9 filled, 11 drawn, 12 filled; every other day has no surprise (or its read failed).
    private val fills = mapOf(dayId(4) to message, dayId(9) to message, dayId(11) to voucherDrawn, dayId(12) to photo)

    private fun look(
        number: Int,
        isBuilder: Boolean = false,
        special: Boolean = false,
        blocked: Boolean = false,
        emptyAt: Instant? = null,
        fills: Map<String, DayFill>? = this.fills,
    ) = dayLook(day(number, emptyAt), isBuilder, now, today, special, blocked, fills)

    @Test
    fun `a day's fill state - no entry is to fill, a type not filled yet is drawn, then it is filled`() {
        assertEquals(FillState.TO_FILL, fillState(null))
        assertEquals(FillState.DRAWN, fillState(voucherDrawn))
        assertEquals(FillState.FILLED, fillState(photo))
    }

    @Test
    fun `on the builder's grid a filled day is its number in ink over its type, gold on a special day`() {
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.PHOTO, fill = FillState.FILLED), look(12, isBuilder = true))
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE, fill = FillState.FILLED), look(4, isBuilder = true))
        assertEquals(
            DayLook(DayTone.ACCENT, glyph = SurpriseType.PHOTO, fill = FillState.FILLED),
            look(12, isBuilder = true, special = true),
        )
    }

    @Test
    fun `on the builder's grid a drawn day is its number outlined in ink over its type`() {
        assertEquals(
            DayLook(DayTone.INK, outlined = true, glyph = SurpriseType.VOUCHER, fill = FillState.DRAWN),
            look(11, isBuilder = true),
        )
        assertEquals(
            DayLook(DayTone.ACCENT, outlined = true, glyph = SurpriseType.VOUCHER, fill = FillState.DRAWN),
            look(11, isBuilder = true, special = true),
        )
    }

    @Test
    fun `on the builder's grid a day still open to filling with no surprise, or whose read failed, is to fill - outlined and muted, gold on a special day`() {
        assertEquals(DayLook(DayTone.MUTED, outlined = true, fill = FillState.TO_FILL), look(20, isBuilder = true))
        assertEquals(DayLook(DayTone.ACCENT, outlined = true, fill = FillState.TO_FILL), look(24, isBuilder = true, special = true))
        assertEquals(DayLook(DayTone.MUTED, outlined = true, fill = FillState.TO_FILL), look(13, isBuilder = true))
    }

    @Test
    fun `the builder's today keeps its pencil circle in its fill state`() {
        assertEquals(
            DayLook(DayTone.INK, overlay = DayOverlay.TODAY_CIRCLE, glyph = SurpriseType.MESSAGE, fill = FillState.FILLED),
            look(9, isBuilder = true),
        )
    }

    @Test
    fun `while the fills load each grid shows no glyph and no fill state`() {
        listOf(true, false).forEach { isBuilder ->
            (1..31).forEach { number ->
                val loading = look(number, isBuilder = isBuilder, fills = null)
                assertEquals("day $number", dayLook(day(number), isBuilder, now, today, special = false), loading)
                assertNull("day $number", loading.glyph)
                assertNull("day $number", loading.fill)
            }
        }
        assertEquals(DayLook(DayTone.INK), look(4, fills = null))
    }

    @Test
    fun `until the builder's fills are in, each day waits faint with no state, today in its circle (L41)`() {
        (1..31).filter { it != 9 }.forEach { number ->
            assertEquals("day $number", DayLook(DayTone.FAINT), look(number, isBuilder = true, fills = null))
        }
        assertEquals(DayLook(DayTone.FAINT_ACCENT), look(24, isBuilder = true, special = true, fills = null))
        assertEquals(DayLook(DayTone.FAINT, overlay = DayOverlay.TODAY_CIRCLE), look(9, isBuilder = true, fills = null))
        // A day the midnight job left empty is known without its fill: it keeps its look.
        assertEquals(
            DayLook(DayTone.MUTED, overlay = DayOverlay.X, empty = true),
            look(7, isBuilder = true, emptyAt = emptied, fills = null),
        )
        assertEquals("Día 5", dayDescription(day(5), null, false, look(5, isBuilder = true, fills = null)))
    }

    @Test
    fun `while the builder's fills load a special day keeps its gold at the other days' faint strength (L55)`() {
        val loading = look(24, isBuilder = true, special = true, fills = null)
        assertEquals(DayLook(DayTone.FAINT_ACCENT), loading)
        // Being special is the calendar's, not a fill state: gold, as faint as the other days waiting.
        assertEquals(DayTone.ACCENT, toneHue(loading.tone))
        assertTrue(loading.tone.faint)
        assertEquals(DayTone.FAINT.faint, loading.tone.faint)
        // So the fade into its fill state changes the state, not the hue.
        assertEquals(toneHue(loading.tone), toneHue(look(24, isBuilder = true, special = true).tone))
        // Today stays faint like the other days: its pencil circle marks it.
        assertEquals(DayLook(DayTone.FAINT, overlay = DayOverlay.TODAY_CIRCLE), look(9, isBuilder = true, fills = null))
    }

    @Test
    fun `while the builder's reading is incomplete, a closed day whose read failed waits faint, never spoken «quedó vacío»`() {
        // A partial reading: day 5's read failed, so it is absent (it may have been filled);
        // day 6's went through: a type drawn, never filled.
        val partial = fills + (dayId(6) to voucherDrawn)
        fun partialLook(number: Int, special: Boolean = false, read: Map<String, DayFill> = partial) =
            dayLook(day(number), isBuilder = true, now = now, today = today, special = special, fills = read, fillsComplete = false)
        assertEquals(DayLook(DayTone.FAINT), partialLook(5))
        assertEquals("Día 5", dayDescription(day(5), null, false, partialLook(5)))
        assertEquals(DayLook(DayTone.FAINT_ACCENT), partialLook(5, special = true))
        // Today, the 9th, closed once it opened, its read failed too: faint in its circle.
        assertEquals(DayLook(DayTone.FAINT, overlay = DayOverlay.TODAY_CIRCLE), partialLook(9, read = partial - dayId(9)))
        // A read that went through and says not filled keeps the empty look.
        assertEquals(DayLook(DayTone.MUTED, empty = true), partialLook(6))
        assertEquals("Día 6, quedó vacío", dayDescription(day(6), null, false, partialLook(6)))
        // A filled day, and a day still open to filling, keep their states.
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE, fill = FillState.FILLED), partialLook(4))
        assertEquals(DayLook(DayTone.MUTED, outlined = true, fill = FillState.TO_FILL), partialLook(20))
        // Once a complete reading has it, a closed day with no surprise is empty.
        assertEquals(DayLook(DayTone.MUTED, empty = true), dayLook(day(5), true, now, today, false, fills = partial, fillsComplete = true))
    }

    @Test
    fun `the builder's numbers keep their place as the fills come in - the same room under each`() {
        val read = fills + (dayId(6) to voucherDrawn)
        val waiting = (1..31).map { look(it, isBuilder = true, fills = null) }
        val shown = (1..31).map { look(it, isBuilder = true, fills = read) } + look(7, isBuilder = true, emptyAt = emptied)
        (waiting + shown).forEach { assertEquals("$it", 12f, underNumberDp(it, isBuilder = true), 0f) }
        // The recipient's grid keeps its rooms: the lock's, the glyph's (shown or loading), or none.
        assertEquals(9f, underNumberDp(look(20), isBuilder = false), 0f)
        assertEquals(12f, underNumberDp(look(4), isBuilder = false), 0f)
        assertEquals(12f, underNumberDp(look(5), isBuilder = false), 0f)
        assertEquals(0f, underNumberDp(look(7, emptyAt = emptied), isBuilder = false), 0f)
        assertEquals(0f, underNumberDp(look(9, fills = null), isBuilder = false), 0f)
    }

    @Test
    fun `an empty day shows no glyph and no fill state, its X only when it cost one`() {
        val crossed = DayLook(DayTone.MUTED, overlay = DayOverlay.X, empty = true)
        assertEquals(crossed, look(4, emptyAt = emptied))
        assertEquals(crossed, look(4, isBuilder = true, emptyAt = emptied))
        assertEquals(DayLook(DayTone.MUTED, empty = true), dayLook(day(4, emptied, grace = true), true, now, today, false, fills = fills))
    }

    @Test
    fun `the recipient's opened day shows its type in primary, gold number on a special day`() {
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE), look(4))
        assertEquals(DayLook(DayTone.ACCENT, glyph = SurpriseType.MESSAGE), look(4, special = true))
        // A type drawn but not filled still shows: the recipient's grid has no fill states.
        val drawnOpened = mapOf(dayId(4) to voucherDrawn)
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.VOUCHER), look(4, fills = drawnOpened))
    }

    @Test
    fun `the recipient sees no glyph on a closed day, a blocked day or a day whose read is absent`() {
        assertEquals(DayLook(DayTone.MUTED, outlined = true, lock = true), look(11))
        assertEquals(DayLook(DayTone.PRIMARY, lock = true, tinted = true), look(4, blocked = true))
        assertEquals(DayLook(DayTone.INK), look(5))
    }

    @Test
    fun `before it opens the builder's today keeps its fill state, without the circle`() {
        assertEquals(
            DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE, fill = FillState.FILLED),
            lookBeforeOpening(day(9), isBuilder = true, special = false, fills = fills),
        )
        assertEquals(
            DayLook(DayTone.MUTED, outlined = true, lock = true),
            lookBeforeOpening(day(9), isBuilder = false, special = false, fills = fills),
        )
    }

    @Test
    fun `under the number - the glyph, the dash to fill, the lock, or the glyph's room on an opened day`() {
        assertEquals(UnderNumber.GLYPH, underNumber(look(4)))
        assertEquals(UnderNumber.GLYPH, underNumber(look(11, isBuilder = true)))
        assertEquals(UnderNumber.DASH, underNumber(look(20, isBuilder = true)))
        assertEquals(UnderNumber.LOCK, underNumber(look(20)))
        assertEquals(UnderNumber.LOCK, underNumber(look(4, blocked = true)))
        // An opened day keeps its glyph's room while the fills load, or when its read is absent.
        assertEquals(UnderNumber.GLYPH_ROOM, underNumber(look(4, fills = null)))
        assertEquals(UnderNumber.GLYPH_ROOM, underNumber(look(5)))
        // Today in its circle: nothing under it until the person opened it, then its glyph.
        assertEquals(UnderNumber.NONE, underNumber(look(9, fills = emptyMap())))
        assertEquals(UnderNumber.GLYPH, underNumber(look(9)))
        assertEquals(UnderNumber.NONE, underNumber(look(7, emptyAt = emptied)))
        assertEquals(UnderNumber.NONE, underNumber(look(20, isBuilder = true, fills = null)))
    }

    @Test
    fun `the builder reads every day not left empty, the recipient only the open days they opened`() {
        val loaded = LoadedCalendar(december, listOf(day(7, emptyAt = emptied), day(8), day(9), day(10), day(11)))
        assertEquals(listOf("08", "09", "10", "11"), fillDayIds(loaded, isBuilder = true, now = now, opened = null))
        assertEquals(listOf("08", "09", "10", "11"), fillDayIds(loaded, isBuilder = true, now = now, opened = setOf("08")))
        // Day 8 open but never opened: its type is not even read. Day 7 is empty, day 11 not open yet.
        assertEquals(listOf("09"), fillDayIds(loaded, isBuilder = false, now = now, opened = setOf("07", "09", "11")))
        // While the opened days load, nothing is read.
        assertEquals(emptyList<String>(), fillDayIds(loaded, isBuilder = false, now = now, opened = null))
    }

    @Test
    fun `the recipient's grid shows and speaks a type only on the days they opened, today included (blocker 1)`() {
        // Days 4 and 9 (today) hold a message, 8 a challenge; the recipient opened 4 and 9, not 8.
        val read = mapOf(dayId(4) to message, dayId(8) to DayFill(SurpriseType.CHALLENGE, filled = true), dayId(9) to message)
        val shown = fillsShown(read, isBuilder = false, opened = setOf(dayId(4), dayId(9)))
        assertEquals(DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE), look(4, fills = shown))
        assertEquals(DayLook(DayTone.INK), look(8, fills = shown))
        assertEquals("Día 8", dayDescription(day(8), null, false, look(8, fills = shown)))
        assertEquals(
            DayLook(DayTone.PRIMARY, overlay = DayOverlay.TODAY_CIRCLE, glyph = SurpriseType.MESSAGE),
            look(9, fills = shown),
        )
        assertEquals("Día 9, un mensaje", dayDescription(day(9), null, false, look(9, fills = shown)))
        // Today not opened yet: its circle and no type.
        val todayUnopened = fillsShown(read, isBuilder = false, opened = setOf(dayId(4)))
        assertEquals(DayLook(DayTone.PRIMARY, overlay = DayOverlay.TODAY_CIRCLE), look(9, fills = todayUnopened))
        assertEquals("Día 9", dayDescription(day(9), null, false, look(9, fills = todayUnopened)))
        // While the opened days load: no type anywhere.
        assertNull(fillsShown(read, isBuilder = false, opened = null))
    }

    @Test
    fun `the builder keeps every filled day's type, whatever the recipient opened`() {
        assertEquals(fills, fillsShown(fills, isBuilder = true, opened = emptySet()))
        assertEquals(fills, fillsShown(fills, isBuilder = true, opened = null))
        assertNull(fillsShown(null, isBuilder = true, opened = null))
    }

    @Test
    fun `on the builder's grid a day whose midnight passed without a complete surprise is empty, its X only when it cost one (L41)`() {
        // Day 5: no surprise; day 6: a type drawn, never filled; today, the 9th, with no surprise.
        val read = fills + (dayId(6) to voucherDrawn) - dayId(9)
        val empty = DayLook(DayTone.MUTED, empty = true)
        assertEquals(empty, look(5, isBuilder = true, fills = read))
        assertEquals(empty, look(6, isBuilder = true, fills = read))
        assertEquals(empty, look(5, isBuilder = true, special = true, fills = read))
        assertEquals(
            DayLook(DayTone.MUTED, overlay = DayOverlay.TODAY_CIRCLE, empty = true),
            look(9, isBuilder = true, fills = read),
        )
        // Once the midnight job marks it: the X only where it cost one, never in a grace month.
        assertEquals(
            DayLook(DayTone.MUTED, overlay = DayOverlay.X, empty = true),
            look(5, isBuilder = true, emptyAt = emptied, fills = read),
        )
        assertEquals(DayLook(DayTone.MUTED, empty = true), dayLook(day(5, emptied, grace = true), true, now, today, false, fills = read))
        // A filled day stays filled after its midnight.
        assertEquals(
            DayLook(DayTone.INK, glyph = SurpriseType.MESSAGE, fill = FillState.FILLED),
            look(4, isBuilder = true, fills = read),
        )
        // Spoken as an empty day, never «por llenar».
        assertEquals("Día 5, quedó vacío", dayDescription(day(5), null, false, look(5, isBuilder = true, fills = read)))
        assertEquals("Día 9, quedó vacío", dayDescription(day(9), null, false, look(9, isBuilder = true, fills = read)))
        // The «Por llenar» card counts none of them: 10, and 11 to 31 but 12.
        val days = (1..31).map { day(it) }
        assertEquals(ToFill(count = 21, next = day(10), nextType = null), toFill(days, read, now))
    }

    @Test
    fun `the to-fill card counts the days still to fill, drawn ones included, and names the next`() {
        val days = (1..31).map { number -> if (number == 7) day(7, emptyAt = emptied) else day(number) }
        // As on the board: days 10 to 31 may still be filled; 10 and 12 are, so 20 remain, the 11th, drawn, first.
        val tenthFilled = fills + (dayId(10) to message)
        assertEquals(ToFill(count = 20, next = day(11), nextType = SurpriseType.VOUCHER), toFill(days, tenthFilled, now))
        // A day with no surprise is next with no type.
        assertEquals(ToFill(count = 21, next = day(10), nextType = null), toFill(days, fills, now))
        val withEleventhFilled = tenthFilled + (dayId(11) to photo)
        assertEquals(ToFill(count = 19, next = day(13), nextType = null), toFill(days, withEleventhFilled, now))
        val allFilled = days.associate { it.id to message }
        assertEquals(ToFill(count = 0, next = null, nextType = null), toFill(days, allFilled, now))
    }

    @Test
    fun `the card's words - its count's unit and the next day, as on board Cal-Armo`() {
        assertEquals("días", daysWord(20))
        assertEquals("día", daysWord(1))
        assertEquals("días", daysWord(0))
        assertEquals("El próximo: viernes 11, un vale", nextToFillLine(day(11), SurpriseType.VOUCHER))
        assertEquals("El próximo: viernes 11, una foto", nextToFillLine(day(11), SurpriseType.PHOTO))
        assertEquals("El próximo: domingo 13", nextToFillLine(day(13), null))
    }

    @Test
    fun `a day's spoken description keeps its words and adds its type, and the builder's fill state`() {
        assertEquals("Día 4, un mensaje", dayDescription(day(4), null, locked = false, look = look(4)))
        assertEquals("Día 5", dayDescription(day(5), null, locked = false, look = look(5)))
        assertEquals(
            "Día 24, Navidad, cerrado",
            dayDescription(day(24), SpecialDay(CHRISTMAS_DATE.atYear(2026), Occasion.CHRISTMAS), locked = true, look = look(24)),
        )
        assertEquals("Día 7, quedó vacío", dayDescription(day(7, emptied), null, false, look(7, emptyAt = emptied)))
        val graceDay = day(7, emptied, grace = true)
        assertEquals("Día 7, quedó vacío", dayDescription(graceDay, null, false, dayLook(graceDay, false, now, today, false)))
        assertEquals("Día 12, lleno, una foto", dayDescription(day(12), null, false, look(12, isBuilder = true)))
        assertEquals("Día 11, sorteado, un vale", dayDescription(day(11), null, false, look(11, isBuilder = true)))
        assertEquals("Día 20, por llenar", dayDescription(day(20), null, false, look(20, isBuilder = true)))
        assertEquals("Día 20", dayDescription(day(20), null, false, look(20, isBuilder = true, fills = null)))
    }
}
