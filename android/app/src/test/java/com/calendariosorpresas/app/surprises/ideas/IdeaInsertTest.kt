package com.calendariosorpresas.app.surprises.ideas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A chosen idea goes into the field (otras-ideas SPEC, section 3): "La idea se
 * inserta en el cursor; nunca reemplaza lo que ya está escrito" (answer 15),
 * with a space where the neighbouring character is not one (answer 4).
 */
class IdeaInsertTest {
    private val idea = "Gracias por reírte de mis chistes malos."

    @Test
    fun anEmptyFieldTakesTheIdeaAlone() {
        assertEquals(Inserted(idea, idea.length), insertIdea("", 0, 0, idea, max = 2_000))
    }

    @Test
    fun noSpaceGoesAfterALineBreakOrAtTheEnd() {
        val text = "Mi amor:\n"
        assertEquals(Inserted("Mi amor:\n$idea", text.length + idea.length), insertIdea(text, 9, 9, idea, max = 2_000))
    }

    @Test
    fun theCursorBetweenTwoLettersGetsASpaceOnEachSide() {
        assertEquals(Inserted("Hola $idea amor", 5 + idea.length), insertIdea("Holaamor", 4, 4, idea, max = 2_000))
    }

    @Test
    fun aSelectedRangeStaysAndTheIdeaGoesAfterIt() {
        // "Hola" selected, in either direction: the idea goes after it, before the space.
        val expected = Inserted("Hola $idea amor", 5 + idea.length)
        assertEquals(expected, insertIdea("Hola amor", 0, 4, idea, max = 2_000))
        assertEquals(expected, insertIdea("Hola amor", 4, 0, idea, max = 2_000))
    }

    @Test
    fun atTheEndTheFieldsLimitCutsTheIdeaAndKeepsTheCursorInside() {
        val text = "x".repeat(1_998)
        assertEquals(Inserted(text + " " + idea.take(1), 2_000), insertIdea(text, 1_998, 1_998, idea, max = 2_000))
    }

    @Test
    fun nearTheLimitOnlyTheIdeaIsCutAndNothingWrittenIsLost() {
        // "Insert, never replace … nothing already written is removed" (SPEC section 3).
        val sentence = "Te escribo esto porque hoy pensé en ti todo el día. "
        val letter = sentence.repeat(38) + "Te amo."
        val room = 2_000 - letter.length
        assertTrue(room in 1 until idea.length)
        val inserted = insertIdea(letter, sentence.length, sentence.length, idea, max = 2_000)
        assertTrue(inserted.text.endsWith("Te amo."))
        assertEquals(Inserted(sentence + idea.take(room) + letter.substring(sentence.length), sentence.length + room), inserted)
    }

    @Test
    fun aFullFieldTakesNothing() {
        val text = "x".repeat(2_000)
        assertEquals(Inserted(text, 1_000), insertIdea(text, 1_000, 1_000, idea, max = 2_000))
    }
}
