package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.calendar.Occasion
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.MAX_ANNIVERSARIES
import com.calendariosorpresas.app.couple.anniversaryNameOf
import com.calendariosorpresas.app.couple.birthdayLabel
import com.calendariosorpresas.app.ui.picker.PickerMode
import com.calendariosorpresas.app.ui.picker.ResultLayout
import com.calendariosorpresas.app.ui.picker.formatPickerDate
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import java.time.MonthDay

/*
 * «Tu cuenta»'s date rows and their pages (U2.5, U2.6; selector-cumple's SPEC,
 * A17-A19 and T40): the person's own birthday and the couple's anniversaries,
 * set with the month-day picker. The texts are the ticket's answers (S7: 80 A,
 * 81 A, 85 A) and the occasion's own label (A18).
 */

/** Answer 81 A: the row that opens the person's own birthday. */
internal const val BIRTHDAY_ENTRY = "Tu cumpleaños"

/** Answer 85 A: the row that adds an anniversary, while the couple has fewer than two. */
internal const val ADD_ANNIVERSARY_ENTRY = "Agregar aniversario"

/** Answer 80 A: the birthday page's question line, as on P1 and P4. */
internal const val BIRTHDAY_QUESTION = "¿Cuál es tu cumpleaños?"

/** An anniversary's row and its page's title (A18): the occasion's own label, «Aniversario». */
internal val ANNIVERSARY_TITLE: String = Occasion.ANNIVERSARY.title

/** A date row of «Tu cuenta»'s home list (A19). */
internal sealed interface DateRow {
    /** «Tu cumpleaños», with the person's own saved [date], if any. */
    data class Birthday(val date: MonthDay?) : DateRow

    /** One saved anniversary, on [date]. */
    data class Anniversary(val date: MonthDay) : DateRow

    /** «Agregar aniversario». */
    data object AddAnniversary : DateRow
}

/**
 * The date rows for [uid] (A19): their own birthday, each of the couple's
 * anniversaries sorted by month and day, then «Agregar aniversario» while
 * there are fewer than [MAX_ANNIVERSARIES]. None without a couple of two
 * ([ledger] null): there is nowhere to store the dates.
 */
internal fun dateRows(ledger: Ledger?, uid: String): List<DateRow> {
    val dates = ledger?.dates ?: return emptyList()
    val anniversaries = dates.anniversaries.distinct().sorted()
    return buildList {
        add(DateRow.Birthday(dates.birthdays[uid]))
        anniversaries.forEach { add(DateRow.Anniversary(it)) }
        if (anniversaries.size < MAX_ANNIVERSARIES) add(DateRow.AddAnniversary)
    }
}

/** [row]'s title. */
internal fun dateRowTitle(row: DateRow): String = when (row) {
    is DateRow.Birthday -> BIRTHDAY_ENTRY
    is DateRow.Anniversary -> ANNIVERSARY_TITLE
    DateRow.AddAnniversary -> ADD_ANNIVERSARY_ENTRY
}

/** [row]'s secondary text: its date, «7 de abril»; none with nothing saved and on «Agregar aniversario». */
internal fun dateRowSummary(row: DateRow): String? = when (row) {
    is DateRow.Birthday -> row.date?.let(::birthdayLabel)
    is DateRow.Anniversary -> birthdayLabel(row.date)
    DateRow.AddAnniversary -> null
}

/** One row of the home list: a date row, or one of the entries that follow them. */
internal sealed interface HomeRow {
    data class Date(val row: DateRow) : HomeRow

    data class Entry(val entry: AccountEntry) : HomeRow
}

/** The home list (A19): the [dates] first, with no heading of their own, then the [entries] as before. */
internal fun homeRows(dates: List<DateRow>, entries: List<AccountEntry>): List<HomeRow> =
    dates.map(HomeRow::Date) + entries.map(HomeRow::Entry)

/** «Tu cuenta»'s pages, shown in place inside its sheet. */
internal sealed interface AccountPage {
    data object Home : AccountPage

    data object Notices : AccountPage

    /** «Tu cumpleaños». */
    data object Birthday : AccountPage

    /** An anniversary's page, opened on [opened]; null opens it for «Agregar aniversario». */
    data class Anniversary(val opened: MonthDay?) : AccountPage
}

/** The page [row] opens: its own, in place, like the other entries' pages. */
internal fun pageOf(row: DateRow): AccountPage = when (row) {
    is DateRow.Birthday -> AccountPage.Birthday
    is DateRow.Anniversary -> AccountPage.Anniversary(row.date)
    DateRow.AddAnniversary -> AccountPage.Anniversary(null)
}

private const val HOME_KEY = "home"
private const val NOTICES_KEY = "notices"
private const val BIRTHDAY_KEY = "birthday"
private const val ANNIVERSARY_KEY = "anniversary:"

/** [page] as the text that keeps it through a configuration change. */
internal fun pageKey(page: AccountPage): String = when (page) {
    AccountPage.Home -> HOME_KEY
    AccountPage.Notices -> NOTICES_KEY
    AccountPage.Birthday -> BIRTHDAY_KEY
    is AccountPage.Anniversary -> ANNIVERSARY_KEY + page.opened?.let(::formatPickerDate).orEmpty()
}

/** The page kept as [key] ([pageKey]); the home list for anything else. */
internal fun pageFromKey(key: String): AccountPage = when {
    key == NOTICES_KEY -> AccountPage.Notices
    key == BIRTHDAY_KEY -> AccountPage.Birthday
    key == ANNIVERSARY_KEY -> AccountPage.Anniversary(null)
    key.startsWith(ANNIVERSARY_KEY) -> parsePickerDate(key.removePrefix(ANNIVERSARY_KEY))
        ?.let { AccountPage.Anniversary(it) }
        ?: AccountPage.Home
    else -> AccountPage.Home
}

/** The page to show for [page]: a date page needs a couple of two ([paired]), and is the home list without one. */
internal fun shownPage(page: AccountPage, paired: Boolean): AccountPage = when (page) {
    AccountPage.Birthday, is AccountPage.Anniversary -> if (paired) page else AccountPage.Home
    AccountPage.Home, AccountPage.Notices -> page
}

/**
 * How a date page sets up its picker: the [question] line over it, the saved
 * [value] ("--MM-DD", or null), the [mode], and [startOnResult]: from «Tu
 * cuenta» a saved date opens on its result (U2.5), nothing saved on the grid.
 * Its result is the hero page ([resultLayout], B): the sheet × 1.38 over an
 * action block at the bottom, unlike P1's and P4's inline result.
 */
internal data class DatePicker(val question: String, val value: String?, val mode: PickerMode) {
    val startOnResult: Boolean get() = true

    val resultLayout: ResultLayout get() = ResultLayout.HERO
}

/** [page]'s picker on [date] (the saved birthday, or the anniversary the page shows); null for a page without one. */
internal fun datePicker(page: AccountPage, date: MonthDay?): DatePicker? = when (page) {
    AccountPage.Birthday -> DatePicker(BIRTHDAY_QUESTION, date?.let(::formatPickerDate), PickerMode.BIRTHDAY)
    is AccountPage.Anniversary -> DatePicker(ANNIVERSARY_TITLE, date?.let(::formatPickerDate), PickerMode.ANNIVERSARY)
    AccountPage.Home, AccountPage.Notices -> null
}

/** The birthday to write when [chosen] replaces [saved]; null when it is the same day. */
internal fun birthdayWrite(saved: MonthDay?, chosen: MonthDay): MonthDay? = chosen.takeUnless { it == saved }

/** What an anniversary page writes ([anniversaryEdit]). */
internal sealed interface AnniversaryEdit {
    /** The list already reads so: nothing is written. */
    data object Unchanged : AnniversaryEdit

    /** The couple's whole list, distinct and ascending, as the rules require, with the names of its dates. */
    data class Write(val anniversaries: List<MonthDay>, val names: Map<MonthDay, String> = emptyMap()) : AnniversaryEdit

    /** It would keep more than [MAX_ANNIVERSARIES] (the partner added one meanwhile): nothing is written. */
    data object Full : AnniversaryEdit
}

/**
 * The couple's anniversaries after a page that shows [replacing] (null for
 * «Agregar aniversario» before its first choice) sets [chosen] (null for
 * «Quitar»), from the [saved] list: the whole list, distinct and ascending,
 * since either member edits it and the last write wins (U2.6). A change onto
 * the other anniversary's date leaves one anniversary on it.
 *
 * The dates' [names] go with them (answer 102): a changed date keeps its name,
 * a removed one loses it, and a new date takes [newName] as typed
 * ([anniversaryNameOf]). A change onto the other date keeps the moved name, or
 * the other's when the moved one has none.
 */
internal fun anniversaryEdit(
    saved: List<MonthDay>,
    replacing: MonthDay?,
    chosen: MonthDay?,
    names: Map<MonthDay, String> = emptyMap(),
    newName: String? = null,
): AnniversaryEdit {
    val before = saved.distinct().sorted()
    val after = (before.filter { it != replacing } + listOfNotNull(chosen)).distinct().sorted()
    val beforeNames = names.filterKeys { it in before }
    val carried = if (replacing == null) newName?.let(::anniversaryNameOf) else names[replacing]
    val afterNames = beforeNames.filterKeys { it in after && it != replacing } +
        listOfNotNull(chosen?.let { day -> (carried ?: beforeNames[day].takeIf { day != replacing })?.let { day to it } })
    return when {
        after == before && afterNames == beforeNames -> AnniversaryEdit.Unchanged
        after.size > MAX_ANNIVERSARIES -> AnniversaryEdit.Full
        else -> AnniversaryEdit.Write(after, afterNames)
    }
}

/**
 * What a rename of [date] to [typed] writes (answers 104, 105): the couple's
 * whole list with its names, [date]'s as stored ([anniversaryNameOf]; none
 * removes its entry). Nothing is written when the name would read the same,
 * so «Guardar» is enabled only for a [AnniversaryEdit.Write], nor when the date
 * was removed meanwhile.
 */
internal fun anniversaryRename(
    saved: List<MonthDay>,
    names: Map<MonthDay, String>,
    date: MonthDay,
    typed: String,
): AnniversaryEdit {
    val dates = saved.distinct().sorted()
    if (date !in dates) return AnniversaryEdit.Unchanged
    val before = names.filterKeys { it in dates }
    val after = anniversaryNameOf(typed)?.let { before + (date to it) } ?: (before - date)
    return if (after == before) AnniversaryEdit.Unchanged else AnniversaryEdit.Write(dates, after)
}

/** A date row's icon (T40): the picker's month sheet, and «Agregar aniversario»'s with a «+». */
internal enum class DateIcon { SHEET, SHEET_PLUS }

/** A straight stroke of an icon, in its viewport's units. */
internal data class IconLine(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

/** A rectangle of an icon with round [corner]s, in its viewport's units. */
internal data class IconRect(val left: Float, val top: Float, val width: Float, val height: Float, val corner: Float)

/**
 * The month sheet at icon size (T40, selector-cumple's "Decided for T39"), in
 * the other entries' style: a 24 viewport drawn at 24 dp, strokes of 1.8 with
 * round caps and joins, no fill.
 */
internal object DateIconGeometry {
    const val VIEWPORT = 24f
    const val STROKE = 1.8f

    /** The sheet. */
    val sheet = IconRect(left = 3.5f, top = 3.5f, width = 17f, height = 17.5f, corner = 1.5f)

    /** The band's lower edge, across the sheet. */
    val bandEdge = IconLine(3.5f, 8.5f, 20.5f, 8.5f)

    /** The band's two rings, short bars. */
    val rings = listOf(IconLine(7.5f, 6f, 9f, 6f), IconLine(15f, 6f, 16.5f, 6f))

    /** «Agregar aniversario»'s «+», 5.5 across, centred on the face. */
    val plus = listOf(IconLine(12f, 12f, 12f, 17.5f), IconLine(9.25f, 14.75f, 14.75f, 14.75f))
}

/** [icon]'s strokes besides the sheet: the band's edge, the rings, and the «+» on [DateIcon.SHEET_PLUS]. */
internal fun dateIconLines(icon: DateIcon): List<IconLine> =
    listOf(DateIconGeometry.bandEdge) + DateIconGeometry.rings + if (icon == DateIcon.SHEET_PLUS) DateIconGeometry.plus else emptyList()

/** [row]'s icon. */
internal fun dateRowIcon(row: DateRow): DateIcon = when (row) {
    DateRow.AddAnniversary -> DateIcon.SHEET_PLUS
    is DateRow.Birthday, is DateRow.Anniversary -> DateIcon.SHEET
}
