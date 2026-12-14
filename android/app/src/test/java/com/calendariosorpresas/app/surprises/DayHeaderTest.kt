package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The full-screen day's top bar and header, the same for both roles (boards
 * Abrir-*, Armar-Ruleta, Armar-Visto; doc L49): the caps line, the title, the
 * type line per role and state, the number's tone and what TalkBack reads.
 */
class DayHeaderTest {
    private fun december(day: Int) = LocalDate.of(2026, 12, day)

    @Test
    fun theCapsLineNamesTheWeekdayAndTheMonthInCapitals() {
        // The boards' dates in December 2026, accents kept.
        assertEquals("MIÉRCOLES · DICIEMBRE", dayCapsLine(december(2)))
        assertEquals("SÁBADO · DICIEMBRE", dayCapsLine(december(12)))
        assertEquals("LUNES · DICIEMBRE", dayCapsLine(december(7)))
        assertEquals("MARTES · DICIEMBRE", dayCapsLine(december(8)))
        assertEquals("JUEVES · SEPTIEMBRE", dayCapsLine(LocalDate.of(2026, 9, 3)))
    }

    @Test
    fun theTopBarNamesTheCalendarAndTellsTheBuilderItIsTheirs() {
        assertEquals("Navidad 2026", dayTopBarTitle("Navidad 2026", isBuilder = false))
        // «Tú lo armas» is glued with no-break spaces (U+00A0), and so is the space before «·», so a wrapped title
        // breaks only after «·» (UX window 2, item 13), as the colors page's context line does.
        val nbsp = Char(0xA0).toString()
        val glued = listOf("Tú", "lo", "armas").joinToString(nbsp)
        assertEquals("Navidad 2026$nbsp· $glued", dayTopBarTitle("Navidad 2026", isBuilder = true))
        // No title known: the builder's words alone, and nothing for the recipient.
        assertEquals(glued, dayTopBarTitle(" ", isBuilder = true))
        assertEquals("", dayTopBarTitle("", isBuilder = false))
    }

    @Test
    fun theRecipientSeesTheTypeOnlyWhenItIsKnown() {
        assertEquals(TypeLine.Known(SurpriseType.PHOTO), dayTypeLine(isBuilder = false, knownType = SurpriseType.PHOTO))
        // The opened surprise's own type wins, and stands in when the grid had none.
        assertEquals(
            TypeLine.Known(SurpriseType.MESSAGE),
            dayTypeLine(isBuilder = false, knownType = null, openedType = SurpriseType.MESSAGE),
        )
        // No type: no line, never «Por llenar» (board Abrir-Estados).
        assertEquals(TypeLine.None, dayTypeLine(isBuilder = false, knownType = null))
    }

    @Test
    fun theRecipientsLineWaitsHeldForATypeOnlyTheReadKnows() {
        // A first open from the grid: the row keeps its place until the read brings the type.
        assertEquals(TypeLine.Pending, dayTypeLine(isBuilder = false, knownType = null, recipientRead = false))
        assertEquals(
            TypeLine.Known(SurpriseType.PHOTO),
            dayTypeLine(isBuilder = false, knownType = SurpriseType.PHOTO, recipientRead = false),
        )
        // Read with no surprise to show: no line.
        assertEquals(TypeLine.None, dayTypeLine(isBuilder = false, knownType = null, recipientRead = true))
        // The builder's day never waits held: before its read, no line.
        assertEquals(TypeLine.None, dayTypeLine(isBuilder = true, knownType = null, recipientRead = false))
        // A day the grid already shows as left empty has no type to wait for: no line from the start.
        assertEquals(TypeLine.None, dayTypeLine(isBuilder = false, knownType = null, recipientRead = false, knownEmpty = true))
        // TalkBack says no type for a held line.
        assertEquals("Lunes 7 de diciembre", dayHeaderDescription(7, december(7), TypeLine.Pending, isSpecial = false))
    }

    @Test
    fun aHeldRowStaysWhenTheReadFindsNoTypeSoNothingMoves() {
        // Held from the start, the row keeps its place whatever the read finds (U1.8).
        assertTrue(keepsHeldRow(TypeLine.Pending, held = true))
        assertTrue(keepsHeldRow(TypeLine.None, held = true))
        // A type that comes in takes the row itself.
        assertFalse(keepsHeldRow(TypeLine.Known(SurpriseType.PHOTO), held = true))
        // A header that never held its row shows no line, as before.
        assertFalse(keepsHeldRow(TypeLine.None, held = false))
    }

    @Test
    fun theBuilderSeesTheTypeOrADayStillToFill() {
        assertEquals(TypeLine.Known(SurpriseType.VOUCHER), dayTypeLine(isBuilder = true, knownType = SurpriseType.VOUCHER))
        // Board Armar-Ruleta, once the day is read: the dashed box and «Por llenar».
        assertEquals(
            TypeLine.ToFill,
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(type = null, fillable = true)),
        )
        // Before the read, a type the grid didn't know is not claimed: no line.
        assertEquals(TypeLine.None, dayTypeLine(isBuilder = true, knownType = null))
        // A day left empty for good, once read, can no longer be filled: no line.
        assertEquals(
            TypeLine.None,
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(type = null, fillable = false)),
        )
    }

    @Test
    fun theBuildersHeaderFillsOnlyWithASavedType() {
        // Read, nothing saved: «Por llenar», whatever the grid showed before.
        val empty = BuilderHeader(type = null, fillable = true)
        assertEquals(TypeLine.ToFill, dayTypeLine(isBuilder = true, knownType = null, builderRead = empty))
        assertEquals(TypeLine.ToFill, dayTypeLine(isBuilder = true, knownType = SurpriseType.PHOTO, builderRead = empty))
        // The save confirmed (the roulette's winner landed, or the special day's pick): the type.
        assertEquals(
            TypeLine.Known(SurpriseType.AUDIO),
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(SurpriseType.AUDIO, fillable = true)),
        )
        assertEquals(
            TypeLine.Known(SurpriseType.AUDIO),
            dayTypeLine(isBuilder = true, knownType = SurpriseType.AUDIO, builderRead = null),
        )
    }

    @Test
    fun theNumberIsPrimaryTodayMutedWhenEmptyAndInkOtherwise() {
        assertEquals(HeaderTone.PRIMARY, headerTone(isToday = true, isEmptyDay = false))
        assertEquals(HeaderTone.INK, headerTone(isToday = false, isEmptyDay = false))
        assertEquals(HeaderTone.MUTED, headerTone(isToday = false, isEmptyDay = true))
    }

    @Test
    fun theHeaderReadsAsOneSentence() {
        assertEquals("Miércoles 2 de diciembre. Fotos", dayHeaderDescription(2, december(2), TypeLine.Known(SurpriseType.PHOTO), isSpecial = false))
        assertEquals("Sábado 12 de diciembre. Por llenar", dayHeaderDescription(12, december(12), TypeLine.ToFill, isSpecial = false))
        assertEquals("Lunes 7 de diciembre", dayHeaderDescription(7, december(7), TypeLine.None, isSpecial = false))
        // No date known: the day's number alone.
        assertEquals("Día 9. Un mensaje", dayHeaderDescription(9, null, TypeLine.Known(SurpriseType.MESSAGE), isSpecial = false))
    }

    @Test
    fun aSpecialDayIsSaidAndTaggedButKeepsItsTypeLine() {
        // Board Abrir-Audio: «★ ESPECIAL» beside the type; the line itself is any day's.
        assertEquals(
            "Viernes 4 de diciembre. Un audio. Día especial",
            dayHeaderDescription(4, december(4), TypeLine.Known(SurpriseType.AUDIO), isSpecial = true),
        )
        assertEquals("ESPECIAL", specialTag(isSpecial = true))
        assertNull(specialTag(isSpecial = false))
        assertEquals(
            TypeLine.ToFill,
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(type = null, fillable = true)),
        )
    }

    @Test
    fun theBuildersDayClaimsNoTypeBeforeItsRead() {
        // A configuration change reopens a filled day (L57's F2): while its read
        // is on the way and the grid didn't know its type, the header shows the
        // neutral look, not «Por llenar», and TalkBack doesn't say it either.
        val waiting = dayTypeLine(isBuilder = true, knownType = null, builderRead = null)
        assertEquals(TypeLine.None, waiting)
        assertEquals("Jueves 24 de diciembre. Día especial", dayHeaderDescription(24, december(24), waiting, isSpecial = true))
        // The type the grid knew still shows before the read.
        assertEquals(TypeLine.Known(SurpriseType.PHOTO), dayTypeLine(isBuilder = true, knownType = SurpriseType.PHOTO, builderRead = null))
        // Once read: today's rules.
        assertEquals(
            TypeLine.ToFill,
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(type = null, fillable = true)),
        )
        assertEquals(
            TypeLine.Known(SurpriseType.PHOTO),
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(SurpriseType.PHOTO, fillable = true)),
        )
        assertEquals(
            TypeLine.None,
            dayTypeLine(isBuilder = true, knownType = null, builderRead = BuilderHeader(type = null, fillable = false)),
        )
    }

    @Test
    fun aHeaderLineWrapsOnlyBetweenWords() {
        // Widths in px, 5 px of space between two words on a line.
        assertEquals(listOf(0..2), wrapAtSpaces(listOf(60, 10, 90), space = 5, maxWidth = 200))
        // Exactly full still fits (60 + 5 + 90); one px less sends the next word, whole, to the next line.
        assertEquals(listOf(0..1), wrapAtSpaces(listOf(60, 90), space = 5, maxWidth = 155))
        assertEquals(listOf(0..0, 1..1), wrapAtSpaces(listOf(60, 90), space = 5, maxWidth = 154))
        // A word wider than the line sits alone on its own line, never split (its text ends in «…»).
        assertEquals(listOf(0..0, 1..1, 2..2), wrapAtSpaces(listOf(30, 150, 30), space = 5, maxWidth = 100))
        assertEquals(emptyList<IntRange>(), wrapAtSpaces(emptyList(), space = 5, maxWidth = 100))
    }

    @Test
    fun theCapsLineWrapsAfterItsDotAndTheTypeAtItsSpace() {
        // «·» stays with the word before it, so no line starts with it.
        assertEquals(listOf("JUEVES ·", "DICIEMBRE"), headerWords(dayCapsLine(december(24))))
        assertEquals(listOf("MIÉRCOLES ·", "SEPTIEMBRE"), headerWords(dayCapsLine(LocalDate.of(2026, 9, 2))))
        assertEquals(listOf("Por", "llenar"), headerWords("Por llenar"))
        assertEquals(listOf("Fotos"), headerWords("Fotos"))
    }

    @Test
    fun theCapsLinesDotIsDrawnApartFromTheWordItWrapsWith() {
        // UX window 2, item 14: the dot is its own untracked element, a space from the words on each side.
        assertEquals("MARTES" to "·", headerWordParts(headerWords(dayCapsLine(december(8))).first()))
        assertEquals("MIÉRCOLES" to "·", headerWordParts("MIÉRCOLES ·"))
        // A word with no mark is drawn whole.
        assertEquals("DICIEMBRE" to null, headerWordParts("DICIEMBRE"))
        assertEquals("Por" to null, headerWordParts("Por"))
    }

    @Test
    fun theSpecialTagTakesItsOwnLineRatherThanSqueezeTheColumn() {
        // Widths in dp from the bundled fonts at 100 %: the caps line «VIERNES · DICIEMBRE» 146,
        // «★ ESPECIAL» about 80, the 16 dp gap. Board Abrir-Audio, day 4 at 412 dp: about 300 dp beside the number.
        assertFalse(specialTagOnOwnLine(width = 300, metaWidth = 146, tagWidth = 80, gap = 16))
        // Exactly full still fits; one dp short (a larger font, a narrower screen), the tag
        // takes its own line and the column keeps its whole width.
        assertFalse(specialTagOnOwnLine(width = 242, metaWidth = 146, tagWidth = 80, gap = 16))
        assertTrue(specialTagOnOwnLine(width = 241, metaWidth = 146, tagWidth = 80, gap = 16))
    }

    @Test
    fun theDayIsNamedForItsPane() {
        assertEquals("Miércoles 9 de diciembre", daySpoken(9, december(9)))
        assertEquals("Día 9", daySpoken(9, null))
    }
}
