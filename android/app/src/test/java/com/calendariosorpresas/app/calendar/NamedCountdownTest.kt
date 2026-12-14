package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId

/**
 * The countdown of a calendar for one of the couple's own dates says the name
 * the couple gave it (answer 107): in running text, its first word lowercased
 * when it is an article or a possessive; with no name, «el aniversario», as
 * before. Christmas, Valentine's Day and the birthdays count down as they did.
 */
class NamedCountdownTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val jul9 = MonthDay.of(7, 9)

    private fun calendar(occasion: Occasion, target: LocalDate) = Calendar(
        id = "${target.year}-${target.monthValue}-luis",
        title = "${occasion.title} ${target.year}",
        occasion = occasion.id,
        builderUid = "luis",
        recipientUid = "ana",
        targetDate = target.atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
    )

    private val ownDate = calendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 7, 9))

    private fun named(name: String, date: MonthDay = jul9) =
        CoupleDates(anniversaries = listOf(date), anniversaryNames = mapOf(date to name))

    @Test
    fun `every article and possessive that starts a name is lowercased in running text`() {
        val words = listOf(
            "el", "la", "los", "las", "lo", "un", "una", "unos", "unas", "mi", "mis", "tu", "tus", "su", "sus",
            "nuestro", "nuestra", "nuestros", "nuestras",
        )
        words.forEach { word ->
            val name = word.replaceFirstChar { it.uppercase() } + " Día Que Nos Conocimos"
            assertEquals("$word Día Que Nos Conocimos", inRunningText(name))
        }
    }

    @Test
    fun `a name that does not start with an article or a possessive is said as written`() {
        assertEquals("Aniversario de novios", inRunningText("Aniversario de novios"))
        // Only a whole first word counts: «Elena» is not «el», «Lalo» is not «la».
        assertEquals("Elena y yo", inRunningText("Elena y yo"))
        assertEquals("Lalo y Ana", inRunningText("Lalo y Ana"))
        assertEquals("Boda", inRunningText("Boda"))
    }

    @Test
    fun `the countdown says the couple's name as answer 107 writes it`() {
        val metUs = named("El día que nos conocimos")
        assertEquals("Faltan 17 días para el día que nos conocimos", countdownSheetAt(ownDate, 17, metUs)!!.spoken.substringBefore(","))
        assertEquals("días para\nel día que nos conocimos", countdownSheetAt(ownDate, 17, metUs)!!.rest)
        assertEquals("¡Hoy es el día que nos conocimos!", countdownSheetAt(ownDate, 0, metUs)!!.rest)
        assertEquals("Falta 1 día para nuestra boda", countdownSheetAt(ownDate, 1, named("Nuestra boda"))!!.spoken.substringBefore(","))
        assertEquals(
            "Faltan 17 días para Aniversario de novios",
            countdownSheetAt(ownDate, 17, named("Aniversario de novios"))!!.spoken.substringBefore(","),
        )
    }

    @Test
    fun `a date with no name counts down to el aniversario, as before`() {
        val unnamed = CoupleDates(anniversaries = listOf(jul9))
        assertEquals("Faltan 17 días para el aniversario", countdownSheetAt(ownDate, 17, unnamed)!!.spoken.substringBefore(","))
        assertEquals("días para\nel aniversario", countdownSheetAt(ownDate, 17, unnamed)!!.rest)
        // A date the couple no longer has keeps the calendar, and its countdown is unnamed.
        assertEquals("días para\nel aniversario", countdownSheetAt(ownDate, 17, named("Nuestra boda", MonthDay.of(3, 1)))!!.rest)
        assertEquals("días para\nel aniversario", countdownSheetAt(ownDate, 17, CoupleDates.NONE)!!.rest)
    }

    @Test
    fun `a 29 February date is named on the 28th of a year without one`() {
        val feb29 = MonthDay.of(2, 29)
        val wedding = calendar(Occasion.ANNIVERSARY, LocalDate.of(2027, 2, 28))
        assertEquals("días para\nnuestra boda", countdownSheetAt(wedding, 3, named("Nuestra boda", feb29))!!.rest)
    }

    @Test
    fun `Christmas, Valentine's Day and the birthdays count down as before, whatever the couple's names`() {
        val dates = CoupleDates(
            birthdays = mapOf("ana" to MonthDay.of(4, 7)),
            anniversaries = listOf(MonthDay.of(12, 24), MonthDay.of(2, 14)),
            anniversaryNames = mapOf(MonthDay.of(12, 24) to "Nuestra boda", MonthDay.of(2, 14) to "La primera cita"),
        )
        assertEquals("días para\nNavidad", countdownSheetAt(calendar(Occasion.CHRISTMAS, LocalDate.of(2026, 12, 24)), 15, dates)!!.rest)
        assertEquals("días para\nSan Valentín", countdownSheetAt(calendar(Occasion.VALENTINES, LocalDate.of(2027, 2, 14)), 15, dates)!!.rest)
        assertEquals("días para\nel cumpleaños", countdownSheetAt(calendar(Occasion.BIRTHDAY, LocalDate.of(2027, 4, 7)), 15, dates)!!.rest)
    }

    @Test
    fun `the sheet's name shrinks 1 sp at a time, to 18 at most, to fit 4 lines`() {
        // 5 lines down to 22 sp, 4 from 21.
        assertEquals(21, sheetNameSizeSp(maxSp = 24) { sp -> SheetFit(lines = if (sp > 21) 5 else 4, overflows = false) })
        // Already on 3 lines at its size: no shrinking.
        assertEquals(24, sheetNameSizeSp(maxSp = 24) { SheetFit(lines = 3, overflows = false) })
        // A word wider than the block does not fit either.
        assertEquals(20, sheetNameSizeSp(maxSp = 24) { sp -> SheetFit(lines = 2, overflows = sp > 20) })
    }

    @Test
    fun `past 18 sp the sheet's name is never cut, it takes the lines it needs`() {
        val tried = mutableListOf<Int>()
        val size = sheetNameSizeSp(maxSp = 24) { sp ->
            tried += sp
            SheetFit(lines = 6, overflows = false)
        }
        assertEquals(18, size)
        assertEquals((24 downTo 18).toList(), tried)
    }
}
