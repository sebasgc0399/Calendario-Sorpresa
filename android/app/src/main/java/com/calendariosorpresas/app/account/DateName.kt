package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.calendar.CoupleDates
import com.calendariosorpresas.app.couple.MAX_ANNIVERSARY_NAME
import com.calendariosorpresas.app.couple.anniversaryNameOf
import com.calendariosorpresas.app.ui.picker.formatPickerDate
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import java.time.MonthDay

/*
 * The name page of the couple's own dates (special-day-names S6, answers 102
 * and 104): before the day when one is added, and for a rename. Its texts, what
 * its field keeps of each edit, and when a rename saves. The name is stored as
 * anniversaryNameOf reads it; the field only keeps it on one line and within
 * MAX_ANNIVERSARY_NAME code points, as the rules count them.
 */

/** Answer 104: the page's title. */
internal const val DATE_NAME_TITLE = "Fecha especial"

/** Answer 104: the page's question, over the field. */
internal const val DATE_NAME_QUESTION = "¿Cómo se llama esta fecha?"

/** Answer 104: the empty field's placeholder, the name of a date with none. */
internal val DATE_NAME_PLACEHOLDER: String = ANNIVERSARY_TITLE

/** Answer 104: the line under the field, beside the counter. */
internal const val DATE_NAME_HELPER = "Si lo dejas vacío, será «Aniversario»."

/** Answer 104: adding, the button that goes on to the picker. */
internal const val CHOOSE_DAY = "Elegir el día"

/** Answer 104: renaming, the button that saves. */
internal const val RENAME_SAVE = "Guardar"

/** «Guardar» while the rename saves, as the ledger page's says it. */
internal const val RENAME_SAVING = "Guardando…"

/** A rename that could not be saved, under the field. */
internal const val RENAME_FAILED = "No se pudo guardar. Revisa tu conexión."

/** What the name page is for: a date being added, before its day, or the rename of a saved [Rename.date]. */
internal sealed interface DateNaming {
    data object Add : DateNaming

    data class Rename(val date: MonthDay) : DateNaming
}

private const val ADD_KEY = "add"
private const val RENAME_KEY = "rename:"

/** [naming] as the text that keeps it through a configuration change. */
internal fun namingKey(naming: DateNaming): String = when (naming) {
    DateNaming.Add -> ADD_KEY
    is DateNaming.Rename -> RENAME_KEY + formatPickerDate(naming.date)
}

/** The name page kept as [key] ([namingKey]); none for anything else. */
internal fun namingFromKey(key: String?): DateNaming? = when {
    key == ADD_KEY -> DateNaming.Add
    key != null && key.startsWith(RENAME_KEY) -> parsePickerDate(key.removePrefix(RENAME_KEY))?.let(DateNaming::Rename)
    else -> null
}

/** The field's [text] after an edit, and the [cursor] after what the edit put in. */
internal data class NameFieldEdit(val text: String, val cursor: Int)

/** Every Unicode line break: CR LF as one, then LF, VT, FF, CR, NEL, LS and PS. */
private val LineBreak = Regex("\r\n|[\n\u000B\u000C\r\u0085  ]")

/**
 * What the name field keeps when an edit turns [before] into [typed] (answer
 * 104's limit): what the edit put in, each line break as a space, and of it
 * only what fits in [MAX_ANNIVERSARY_NAME] code points, whole: the text around
 * it stays, so typing or pasting stops at 30, and a surrogate pair is never
 * split. [before] is a text the field already kept.
 */
internal fun nameFieldEdit(before: String, typed: String): NameFieldEdit {
    val shortest = minOf(before.length, typed.length)
    var start = 0
    while (start < shortest && before[start] == typed[start]) start++
    if (start > 0 && typed[start - 1].isHighSurrogate()) start--
    var end = 0
    while (end < shortest - start && before[before.length - 1 - end] == typed[typed.length - 1 - end]) end++
    if (end > 0 && typed[typed.length - end].isLowSurrogate()) end--
    val head = typed.substring(0, start)
    val tail = typed.substring(typed.length - end)
    val inserted = typed.substring(start, typed.length - end).replace(LineBreak, " ")
    val room = MAX_ANNIVERSARY_NAME - head.codePointLength() - tail.codePointLength()
    val kept = inserted.takeCodePoints(room.coerceAtLeast(0))
    return NameFieldEdit(head + kept + tail, head.length + kept.length)
}

/** Answer 104's counter, «N/30»: the code points typed, always shown. */
internal fun nameCounter(text: String): String = "${text.codePointLength()}/$MAX_ANNIVERSARY_NAME"

private fun String.codePointLength(): Int = codePointCount(0, length)

private fun String.takeCodePoints(count: Int): String =
    if (codePointLength() <= count) this else substring(0, offsetByCodePoints(0, count))

/** What the field opens with for a rename of [date] (answer 104): its own name, or nothing, so the placeholder shows the default one. */
internal fun renameInitial(dates: CoupleDates, date: MonthDay): String = dates.anniversaryNames[date].orEmpty()

/** The name [typed] gives a date, as it is stored ([anniversaryNameOf]), or «Aniversario» with none. */
internal fun nameOrDefault(typed: String): String = anniversaryNameOf(typed) ?: ANNIVERSARY_TITLE

/** Whether a rename's «Guardar» saves: only when [date]'s name on [dates] would change ([anniversaryRename]). */
internal fun renameSaves(dates: CoupleDates, date: MonthDay, typed: String): Boolean =
    anniversaryRename(dates.anniversaries, dates.anniversaryNames, date, typed) is AnniversaryEdit.Write
