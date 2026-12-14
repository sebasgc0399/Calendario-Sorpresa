package com.calendariosorpresas.app.account

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.calendariosorpresas.app.calendar.AnnualDate
import com.calendariosorpresas.app.calendar.PersonalDay
import com.calendariosorpresas.app.couple.birthdayLabel
import java.time.format.TextStyle
import java.util.Locale

/*
 * «Días que celebras» in «Tu cuenta» (special-day-names S9, answer 110): the
 * personal days a member marks for themselves, and the country their dates
 * follow. The country is not stored: it is read from the member's own ids.
 */

/** Answer 110: the row under «Tu cumpleaños», and its page's header. */
internal const val CELEBRATED_DAYS_ENTRY = "Días que celebras"

/** Answer 110: the page's intro. */
internal const val CELEBRATED_DAYS_INTRO = "Marca los que celebras. Cada uno será un día especial en el calendario que te arma tu pareja."

/** Answer 110: the question over the two countries. */
internal const val DATES_COUNTRY_QUESTION = "¿De qué país son tus fechas?"

/** A switch's failed save, under the last row. */
internal const val CELEBRATED_DAYS_SAVE_FAILED = "No se pudo guardar. Revisa tu conexión."

/** The country a member's dates follow, as the page offers it. */
internal enum class DatesCountry(val label: String) {
    COLOMBIA("Colombia"),
    MEXICO("México"),
}

/**
 * One switch of the page, in the page's fixed order, and the [PersonalDay] it
 * marks in each country: [colombia]'s and [mexico]'s are the same day where
 * both countries keep one date.
 */
internal enum class CelebratedDay(private val colombia: PersonalDay, private val mexico: PersonalDay) {
    WOMENS(PersonalDay.WOMENS_DAY, PersonalDay.WOMENS_DAY),
    MENS(PersonalDay.MENS_DAY_CO, PersonalDay.MENS_DAY_MX),
    MOTHERS(PersonalDay.MOTHERS_DAY_CO, PersonalDay.MOTHERS_DAY_MX),
    ENGINEERS(PersonalDay.ENGINEERS_DAY_CO, PersonalDay.ENGINEERS_DAY_MX),
    ;

    /** Its name, its occasion's title, which never names the country (answer 111). */
    val title: String get() = colombia.occasion.title

    /** The personal day it marks in [country]. */
    fun personalDay(country: DatesCountry): PersonalDay = when (country) {
        DatesCountry.COLOMBIA -> colombia
        DatesCountry.MEXICO -> mexico
    }

    /** Whether the countries keep different dates for it. */
    val varies: Boolean get() = colombia != mexico
}

/** The switches on for a member's [stored] days, whichever country's date each one is. */
internal fun celebratedOf(stored: List<PersonalDay>): Set<CelebratedDay> =
    CelebratedDay.entries.filter { day -> DatesCountry.entries.any { day.personalDay(it) in stored } }.toSet()

/**
 * The row's summary: the [stored] days' names in the page's order, joined by
 * «, »; none when nothing is marked. Each name's words are glued with no-break
 * spaces (U+00A0), so a wrapped summary breaks only between names (UX 1.1.0,
 * item e): «Día del Hombre, Día de la Madre, / Día del Ingeniero».
 */
internal fun celebratedDaysSummary(stored: List<PersonalDay>): String? =
    celebratedOf(stored).sorted().joinToString(", ") { it.title.replace(' ', ' ') }.ifEmpty { null }

/**
 * The country a member's dates follow, read when the page opens: the one of
 * any [stored] day whose date differs between the countries (Colombia's
 * first); with none, the phone's [region] (CO or MX), otherwise Colombia.
 * Nothing is written for it.
 */
internal fun datesCountry(stored: List<PersonalDay>, region: String?): DatesCountry =
    DatesCountry.entries.firstOrNull { country -> CelebratedDay.entries.any { it.varies && it.personalDay(country) in stored } }
        ?: if (region == "MX") DatesCountry.MEXICO else DatesCountry.COLOMBIA

/** What a member's list is for the [marked] switches in [country]: their ids, in [PersonalDay]'s order. */
internal fun personalDaysOf(marked: Set<CelebratedDay>, country: DatesCountry): List<PersonalDay> =
    marked.map { it.personalDay(country) }.distinct().sorted()

/** A switch's date line in [country]: «8 de marzo», «Segundo domingo de mayo». */
internal fun celebratedDateLine(day: CelebratedDay, country: DatesCountry): String = annualDateLabel(day.personalDay(country).date)

private val spanish = Locale.forLanguageTag("es")

/** «Primer» to «Cuarto», the weekdays [AnnualDate.NthWeekday] counts. */
private val ordinals = listOf("Primer", "Segundo", "Tercer", "Cuarto")

/** A yearly date as the page says it: «8 de marzo», «Segundo domingo de mayo». */
internal fun annualDateLabel(date: AnnualDate): String = when (date) {
    is AnnualDate.Fixed -> birthdayLabel(date.day)
    is AnnualDate.NthWeekday -> "${ordinals[date.ordinal - 1]} ${date.weekday.getDisplayName(TextStyle.FULL, spanish)} de " +
        date.month.getDisplayName(TextStyle.FULL, spanish)
}

/** A write of the member's whole list of [days]; [onFailed] runs when it fails. */
internal typealias PersonalDaysSave = (days: List<PersonalDay>, onFailed: () -> Unit) -> Unit

/**
 * The page's choices (answer 110): the [country] its dates follow and the
 * switches [marked], shown at once. Each switch saves at once, the member's
 * whole list in one write; a country changed with days on whose date differs
 * rewrites those ids, in one write. When a write fails, its own control goes
 * back, the others stay as they show, and [problem] says so until the next save.
 */
@Stable
internal class CelebratedDaysChoice(country: DatesCountry, marked: Set<CelebratedDay>) {
    var country: DatesCountry by mutableStateOf(country)
        private set

    var marked: Set<CelebratedDay> by mutableStateOf(marked)
        private set

    var problem: String? by mutableStateOf(null)
        private set

    /** [day]'s switch set [on], saved through [save]; nothing is written when it already reads so. */
    fun set(day: CelebratedDay, on: Boolean, save: PersonalDaysSave) {
        if ((day in marked) == on) return
        marked = if (on) marked + day else marked - day
        write(personalDaysOf(marked, country), save) {
            // A switch has two states: going back is its state before this write.
            marked = if (on) marked - day else marked + day
        }
    }

    /** The dates of [chosen]; the marked days whose date differs are written again, and nothing when there are none. */
    fun choose(chosen: DatesCountry, save: PersonalDaysSave) {
        val before = country
        if (chosen == before) return
        country = chosen
        if (marked.none(CelebratedDay::varies)) return
        write(personalDaysOf(marked, chosen), save) { country = before }
    }

    private fun write(days: List<PersonalDay>, save: PersonalDaysSave, revert: () -> Unit) {
        problem = null
        save(days) {
            revert()
            problem = CELEBRATED_DAYS_SAVE_FAILED
        }
    }

    companion object {
        /** The page as it opens on a member's [stored] days, with the phone's [region]. */
        fun opened(stored: List<PersonalDay>, region: String?): CelebratedDaysChoice =
            CelebratedDaysChoice(datesCountry(stored, region), celebratedOf(stored))

        /** Keeps the page's choices through a configuration change; a failure's message is not kept. */
        val Saver: Saver<CelebratedDaysChoice, Any> = listSaver(
            save = { listOf(it.country.name) + it.marked.map(CelebratedDay::name) },
            restore = { saved -> CelebratedDaysChoice(DatesCountry.valueOf(saved[0]), saved.drop(1).map(CelebratedDay::valueOf).toSet()) },
        )
    }
}
