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
 * lands just after the idea. The result keeps the field's [max] characters,
 * cutting the end, and the cursor stays inside it.
 */
fun insertIdea(text: String, selectionStart: Int, selectionEnd: Int, idea: String, max: Int): Inserted {
    val at = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val before = if (at > 0 && !text[at - 1].isWhitespace()) " " else ""
    val after = if (at < text.length && !text[at].isWhitespace()) " " else ""
    val joined = text.substring(0, at) + before + idea + after + text.substring(at)
    val cursor = at + before.length + idea.length
    return Inserted(joined.take(max), cursor.coerceAtMost(max))
}
