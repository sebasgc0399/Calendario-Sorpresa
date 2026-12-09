package com.calendariosorpresas.app.surprises

import java.time.Duration
import java.time.Instant

// The rules of a day's conversation (answers 30, 31, 46, 47 and 48), with the
// limits of `firestore.rules` (opens/{dayId}/messages). Pure logic, so it is
// unit-tested without a phone.

/** The recipient's first reply: 100 to 200 characters (47). */
const val FIRST_REPLY_MIN = 100
const val FIRST_REPLY_MAX = 200

/** Every other message: free, up to this bound. */
const val MESSAGE_MAX = 1000

/**
 * "Solo eso día" (48): from the day's unlockAt to the next local midnight. The
 * rules count 24 hours on the server clock, the same except on a
 * daylight-saving change (Colombia has none).
 */
val CONVERSATION_LENGTH: Duration = Duration.ofHours(24)

fun conversationClosesAt(unlockAt: Instant): Instant = unlockAt.plus(CONVERSATION_LENGTH)

/** Whether [now] falls in the day's conversation window. Only the wording uses the phone's clock. */
fun isConversationOpen(unlockAt: Instant, now: Instant): Boolean =
    !now.isBefore(unlockAt) && now.isBefore(conversationClosesAt(unlockAt))

/** The length the app shows and checks a minimum against: code points, so an emoji counts once. */
fun messageLength(text: String): Int = text.codePointCount(0, text.length)

enum class MessageProblem { EMPTY, TOO_SHORT, TOO_LONG, NOT_ENOUGH_TEXT }

/**
 * What stops [text] (already trimmed) from being sent, or null when it can go.
 * The minimum counts code points and the maximum counts UTF-16 units, so the
 * text passes the rules whichever of the two their `size()` counts.
 */
fun messageProblem(text: String, isFirstReply: Boolean): MessageProblem? {
    val min = if (isFirstReply) FIRST_REPLY_MIN else 1
    val max = if (isFirstReply) FIRST_REPLY_MAX else MESSAGE_MAX
    return when {
        text.isBlank() -> MessageProblem.EMPTY
        messageLength(text) < min -> MessageProblem.TOO_SHORT
        text.length > max -> MessageProblem.TOO_LONG
        !hasEnoughText(text) -> MessageProblem.NOT_ENOUGH_TEXT
        else -> null
    }
}

/**
 * "Debe tener más del 60% de texto" (30): more than 60% of what counts is
 * text. Letters, digits, punctuation and math or currency signs are text;
 * other symbols (the emoji) are not; spaces, joiners, variation selectors,
 * skin tones and other marks count for neither. A code point the phone does
 * not know yet (a newer emoji) counts as an emoji. A family emoji counts once
 * per person in it.
 */
fun hasEnoughText(text: String): Boolean {
    var textCount = 0
    var emojiCount = 0
    text.codePoints().forEach { codePoint ->
        when (kindOf(codePoint)) {
            CharKind.TEXT -> textCount++
            CharKind.EMOJI -> emojiCount++
            CharKind.NEITHER -> Unit
        }
    }
    // More than 60%, in whole numbers: text / (text + emoji) > 3 / 5.
    return textCount > 0 && textCount * 5 > (textCount + emojiCount) * 3
}

private enum class CharKind { TEXT, EMOJI, NEITHER }

private fun kindOf(codePoint: Int): CharKind = when (Character.getType(codePoint).toByte()) {
    Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
    Character.MODIFIER_LETTER, Character.OTHER_LETTER,
    Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER,
    Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
    Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
    Character.OTHER_PUNCTUATION, Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL,
    -> CharKind.TEXT
    Character.OTHER_SYMBOL, Character.UNASSIGNED, Character.PRIVATE_USE -> CharKind.EMOJI
    else -> CharKind.NEITHER
}
