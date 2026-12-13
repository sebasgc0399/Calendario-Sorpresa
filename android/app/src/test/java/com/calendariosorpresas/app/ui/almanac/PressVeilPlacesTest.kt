package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * F3's one press rule: the press veil stays only on the drawn almanac
 * objects (the picker's sheets, days and its sheet's arrow, the grid's days
 * and the idea rows); every arrow, button, row and card takes Material's
 * ripple. A new use of the veil anywhere else fails here until it is one of
 * those objects.
 */
class PressVeilPlacesTest {
    private val veil = Regex("""\brememberPressVeil\(""")

    /** The files that draw an almanac object, and how many veils each asks for. */
    private val drawnObjects = mapOf(
        "MonthDayPicker.kt" to 3, // the month sheet, the days and the sheet's own arrow
        "CalendarScreen.kt" to 1, // the grid's day
        "PencilIdeasList.kt" to 1, // the idea row
    )

    @Test
    fun `the veil is only on the drawn almanac objects`() {
        // Unit tests run from the module's directory (android/app); the veil's own package defines it.
        val sources = File("src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.parentFile.name != "almanac" }
            .toList()
        assertTrue("no main sources found from ${File(".").absolutePath}", sources.isNotEmpty())
        val uses = sources
            .associate { file -> file.name to veil.findAll(file.readText()).count() }
            .filterValues { it > 0 }
        assertEquals(drawnObjects, uses)
    }
}
