package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the album says of a day the midnight job left empty: whose X it was
 * (answer 57), or, in a grace month, that it cost none, in the words the user
 * approved («Déjalo así»).
 */
class AlbumDayTextTest {
    @Test
    fun aGraceDaySaysItCostNoXAndNamesNoOne() {
        val approved = "Este día quedó vacío. Era el mes de gracia: no costó X."
        assertEquals(approved, emptyDayText(grace = true, isBuilder = true))
        assertEquals(approved, emptyDayText(grace = true, isBuilder = false))
    }

    @Test
    fun anEmptyDayOutsideAGraceMonthStillSaysWhoseXItWas() {
        assertEquals("Este día quedó vacío: te costó una X.", emptyDayText(grace = false, isBuilder = true))
        assertEquals("Este día quedó vacío: a tu pareja le costó una X.", emptyDayText(grace = false, isBuilder = false))
    }
}
