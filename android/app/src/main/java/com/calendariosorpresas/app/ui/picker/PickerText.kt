package com.calendariosorpresas.app.ui.picker

import com.calendariosorpresas.app.couple.birthdayLabel
import com.calendariosorpresas.app.couple.pageMonth
import java.time.MonthDay
import java.util.Locale

/*
 * What the picker prints and says. The words come from the ticket's answers
 * (S7: 80 A «¿En qué mes?», «¿Qué día?» and «Cambiar», 86 A «Quitar»; answer
 * 105's «Cambiar nombre» and «Cambiar fecha» on an anniversary's page) and
 * from selector-cumple's layout (the sheets' ENE…DIC, the page's band, the
 * result «7 / ABRIL»). A date is said as the pairing pages already say it
 * ([birthdayLabel], «7 de abril»).
 */

private val spanish = Locale.forLanguageTag("es")

/** The grid sheets' faces (selector-cumple, "Layout", grid), in the boards' spelling. */
private val ABBREVIATIONS = listOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC")

/** Answer 80 A: the step caption while the grid of twelve is up. */
internal const val CAPTION_MONTH = "¿En qué mes?"

/** Answer 80 A: the step caption while a month's page is up. */
internal const val CAPTION_DAY = "¿Qué día?"

/** Answer 80 A: the result's button that opens the month again. */
internal const val CAMBIAR = "Cambiar"

/** Answer 86 A: an anniversary's button that deletes the date. */
internal const val QUITAR = "Quitar"

/**
 * The page's back arrow, for TalkBack. Placeholder: no approved copy names
 * this arrow (S7 has none); the app's other arrows say «Volver al …».
 */
internal const val MONTH_PAGE_BACK_LABEL = "Volver a los meses"

/** [month]'s abbreviation on its grid sheet (1-12): "ABR". */
internal fun monthAbbreviation(month: Int): String = ABBREVIATIONS[month - 1]

/** [month]'s grid sheet for TalkBack (1-12): its name, "abril", as «7 de abril» says it. */
internal fun monthDescription(month: Int): String = pageMonth(MonthDay.of(month, 1)).lowercase(spanish)

/** A day of a page for TalkBack: «7 de abril». */
internal fun dayDescription(date: MonthDay): String = birthdayLabel(date)

/** [month]'s name on its page's band (1-12): "ABRIL". */
internal fun pageBandLabel(month: Int): String = pageMonth(MonthDay.of(month, 1))

/** The result sheet: its [number] under its [month]'s caps, read «7 / ABRIL», and [spoken] «7 de abril». */
internal data class ResultText(val number: String, val month: String, val spoken: String) {
    /** The sheet as it reads: «7 / ABRIL». */
    val printed: String get() = "$number / $month"
}

/** [date]'s result sheet. */
internal fun resultText(date: MonthDay): ResultText =
    ResultText(number = "${date.dayOfMonth}", month = pageMonth(date), spoken = dayDescription(date))

/** Answer 105: an anniversary's «Cambiar», beside «Cambiar nombre», says that it changes the date. */
internal const val CAMBIAR_FECHA = "Cambiar fecha"

/** Answer 105: an anniversary's button that renames the date. */
internal const val CAMBIAR_NOMBRE = "Cambiar nombre"

/** [button]'s label in [mode]: a birthday's «Cambiar» stays bare, on P1, P4 and in «Tu cuenta». */
internal fun buttonLabel(button: ResultButton, mode: PickerMode): String = when (button) {
    ResultButton.CAMBIAR -> when (mode) {
        PickerMode.BIRTHDAY -> CAMBIAR
        PickerMode.ANNIVERSARY -> CAMBIAR_FECHA
    }
    ResultButton.RENAME -> CAMBIAR_NOMBRE
    ResultButton.QUITAR -> QUITAR
}

/**
 * The step caption under the screen's question line for [view] (selector-cumple,
 * "The step caption"): the grid asks for the month, a page for the day, the
 * result asks nothing (null), its line kept empty (A20).
 */
internal fun stepCaption(view: PickerView): String? = when (view) {
    PickerView.Grid -> CAPTION_MONTH
    is PickerView.Page -> CAPTION_DAY
    is PickerView.Result -> null
}
