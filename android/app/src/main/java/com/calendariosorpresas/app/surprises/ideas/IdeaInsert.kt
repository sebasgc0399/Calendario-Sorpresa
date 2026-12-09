package com.calendariosorpresas.app.surprises.ideas

/** A field's text after an idea went in, and where its cursor goes. */
data class Inserted(val text: String, val cursor: Int)

/**
 * [idea] put into [text] at the cursor (otras-ideas SPEC, section 3): "La idea
 * se inserta en el cursor; nunca reemplaza lo que ya está escrito" (answer
 * 15). With a range selected ([selectionStart] to [selectionEnd], in either
 * direction) it goes after the range, which stays. A space goes before it when
 * the character before is not whitespace, and after it when the next one is
 * not (answer 4); a line start, a line break or the end take none. The cursor
 * lands just after the idea. Within the field's [max] characters only the
 * idea is cut: nothing already written is removed or moved before it (SPEC
 * section 3), and a full field takes nothing.
 */
fun insertIdea(text: String, selectionStart: Int, selectionEnd: Int, idea: String, max: Int): Inserted {
    val at = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val before = if (at > 0 && !text[at - 1].isWhitespace()) " " else ""
    val after = if (at < text.length && !text[at].isWhitespace()) " " else ""
    val add = (before + idea + after).take((max - text.length).coerceAtLeast(0))
    val cursor = at + minOf(add.length, before.length + idea.length)
    return Inserted(text.substring(0, at) + add + text.substring(at), cursor)
}
