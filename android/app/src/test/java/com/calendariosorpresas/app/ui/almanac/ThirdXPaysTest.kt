package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «A la tercera, se paga» under «Las X» and the ledger's boxes: at a large font
 * size it wraps after the comma, never as «A la tercera, se / paga» (UX, A16).
 */
class ThirdXPaysTest {

    @Test
    fun itReadsAsTheRule() {
        assertEquals("A la tercera, se paga", THIRD_X_PAYS.replace(' ', ' '))
    }

    @Test
    fun seAndPagaStayOnOneLine() {
        assertTrue(THIRD_X_PAYS.endsWith("se paga"))
    }

    @Test
    fun itCanStillWrapAfterTheComma() {
        assertTrue(THIRD_X_PAYS.startsWith("A la tercera, "))
    }
}
