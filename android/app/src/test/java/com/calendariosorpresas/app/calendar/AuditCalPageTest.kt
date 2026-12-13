package com.calendariosorpresas.app.calendar

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * The calendar page's unfinished states (UX batch S4, K10): the skeleton while
 * it loads, a failure with «Reintentar», and the calendars kept on screen when
 * a failure comes after them; the builder's waiting days and the tabs' size (S6).
 */
class AuditCalPageTest {

    private val christmas = Calendar(
        id = "christmas-2026",
        title = "Navidad",
        occasion = "navidad",
        builderUid = "ana",
        recipientUid = "beto",
        targetDate = Instant.parse("2026-12-24T05:00:00Z"),
        timeZone = ZoneId.of("America/Bogota"),
        palette = null,
    )

    private val calendarsShown = ScreenState.Ready(
        shown = mapOf(Role.BUILDER to LoadedCalendar(christmas, emptyList())),
        all = UserCalendars(building = listOf(christmas), opening = emptyList()),
        provisional = false,
    )

    // Loaded, with no calendar to show: the pairing screens.
    private val nothingShown = ScreenState.Ready(
        shown = emptyMap(),
        all = UserCalendars(building = emptyList(), opening = emptyList()),
        provisional = false,
    )

    @Test
    fun `while the calendars load the page shows the sheet and grid skeleton`() {
        assertEquals(CalendarPage.SKELETON, calendarPage(ScreenState.Loading))
        assertNull(calendarsOnScreen(ScreenState.Loading))
    }

    @Test
    fun `a failure with no calendars on screen before it is a StateBlock with «Reintentar»`() {
        assertEquals(CalendarPage.FAILED, calendarPage(ScreenState.Error(before = null)))
        assertEquals(CalendarPage.FAILED, calendarPage(ScreenState.Error(before = nothingShown)))
        assertNull(calendarsOnScreen(ScreenState.Error(before = nothingShown)))
        assertEquals("No se pudo cargar el calendario.", CALENDAR_LOAD_FAILED)
    }

    @Test
    fun `a failure after the calendars showed keeps them on screen, with the failure as a status line`() {
        val failed = ScreenState.Error(before = calendarsShown)
        assertEquals(CalendarPage.CALENDARS_FAILED, calendarPage(failed))
        assertSame(calendarsShown, calendarsOnScreen(failed))
    }

    @Test
    fun `loaded calendars, or the pairing screens, show as before`() {
        assertEquals(CalendarPage.CALENDARS, calendarPage(calendarsShown))
        assertEquals(CalendarPage.CALENDARS, calendarPage(nothingShown))
        assertSame(calendarsShown, calendarsOnScreen(calendarsShown))
        assertSame(nothingShown, calendarsOnScreen(nothingShown))
    }

    @Test
    fun `a failure keeps what showed before it, even after a «Reintentar» that failed again`() {
        val first = failedFrom(calendarsShown)
        assertEquals(ScreenState.Error(before = calendarsShown), first)
        assertEquals(first, failedFrom(first))
        assertEquals(ScreenState.Error(before = null), failedFrom(ScreenState.Loading))
    }

    @Test
    fun `«Reintentar» shows the skeleton again, unless calendars stay on screen while they reload`() {
        assertEquals(ScreenState.Loading, retriedState(ScreenState.Error(before = null)))
        assertEquals(ScreenState.Loading, retriedState(ScreenState.Error(before = nothingShown)))
        val kept = ScreenState.Error(before = calendarsShown)
        assertSame(kept, retriedState(kept))
    }

    @Test
    fun `a builder's day waiting for its fill keeps at least 70 percent of its hue`() {
        assertTrue("faint alpha $FAINT_ALPHA", FAINT_ALPHA >= 0.7f)
    }

    @Test
    fun `the role tabs are at least 48 dp tall`() {
        assertEquals(48.dp, TabMinHeight)
    }
}
