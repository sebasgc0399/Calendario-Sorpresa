package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.DayContent
import com.calendariosorpresas.app.surprises.DayOpen
import com.calendariosorpresas.app.surprises.SeenState
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The album's day reads the same shared read as the day itself (U1): the
 * surprise and the seen mark, where a seen mark that can't be read counts as
 * none, as the album always had it.
 */
class AlbumDayReadTest {

    private val message = SurpriseResult.Ready(Surprise(SurpriseType.MESSAGE, "Hola", "Un mensaje"))

    @Test
    fun `the album shows the surprise with its seen mark`() {
        val open = DayOpen(seenAt = null)
        assertEquals(AlbumDayState.Loaded(message, open), albumDayState(DayContent(message, mark = null, seen = SeenState.Loaded(open))))
        assertEquals(AlbumDayState.Loaded(message, null), albumDayState(DayContent(message, mark = null, seen = SeenState.Loaded(null))))
    }

    @Test
    fun `an empty mark that can't be read leaves the album's day as it was read, offline included`() {
        assertEquals(
            AlbumDayState.Loaded(SurpriseResult.Locked, null),
            albumDayState(DayContent(SurpriseResult.Locked, mark = null, seen = SeenState.Loaded(null), markUnread = true)),
        )
        assertEquals(
            AlbumDayState.Loaded(SurpriseResult.Empty, null),
            albumDayState(DayContent(SurpriseResult.Empty, mark = null, seen = SeenState.Loaded(null), markUnread = true)),
        )
    }

    @Test
    fun `a seen mark that can't be read reads as none, and the day still shows`() {
        assertEquals(
            AlbumDayState.Loaded(SurpriseResult.Locked, null),
            albumDayState(DayContent(SurpriseResult.Locked, mark = null, seen = SeenState.Error)),
        )
    }
}
