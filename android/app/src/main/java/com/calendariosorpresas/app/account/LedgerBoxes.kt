package com.calendariosorpresas.app.account

import android.util.Log
import com.calendariosorpresas.app.calendar.Calendar
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.debtMonths
import com.calendariosorpresas.app.calendar.loadMonth
import com.calendariosorpresas.app.calendar.loadUserCalendars
import com.calendariosorpresas.app.calendar.xDays
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.X_FOR_DEBT
import com.calendariosorpresas.app.couple.debtCardMarks
import com.calendariosorpresas.app.couple.debtXDates
import com.calendariosorpresas.app.ui.almanac.MarkIds
import com.calendariosorpresas.app.ui.almanac.MarkSurface
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PendingMark
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant
import java.time.LocalDate

private const val TAG = "LedgerBoxes"

/**
 * Whose boxes, on board Cuenta-Monto, and what fills them: [uid]'s X, one box
 * each up to the third ([marks]: «A la tercera, se paga»), and, while they owe,
 * the opening of their debt ([since]), which the third X opened.
 */
internal data class BoxOwner(val uid: String, val marks: Int, val since: Instant?)

/** [uid]'s boxes as the [ledger] counts them. */
internal fun boxOwner(ledger: Ledger, uid: String): BoxOwner =
    BoxOwner(uid = uid, marks = debtCardMarks(ledger.xCount(uid)), since = ledger.debts[uid]?.since)

/** The days of a person's X found for their boxes, oldest first; [complete] once every month needed was read. */
internal data class XDates(val dates: List<LocalDate>, val complete: Boolean)

/**
 * The days of [owner]'s X, the way the calendar dates the debt card's: the
 * latest days that cost them an X ([xDays]: a grace month's empty days cost
 * none), up to their debt's opening while they owe ([debtXDates]). Read from
 * the months of the [calendars] they build, newest first ([debtMonths]), until
 * enough are found. [loadDays] gives a month's days, or null when it could not
 * be read, which ends the search with what was found.
 */
internal suspend fun findXDates(
    owner: BoxOwner,
    calendars: List<Calendar>,
    loadDays: suspend (Calendar) -> List<CalendarDay>?,
): XDates {
    if (owner.marks == 0) return XDates(emptyList(), complete = true)
    val found = mutableListOf<Pair<LocalDate, Instant>>()
    for (calendar in debtMonths(calendars.filter { it.builderUid == owner.uid }, owner.since)) {
        val days = loadDays(calendar) ?: return XDates(debtXDates(found, owner.since, owner.marks), complete = false)
        found += xDays(days)
        if (debtXDates(found, owner.since, owner.marks).size >= owner.marks) break
    }
    return XDates(debtXDates(found, owner.since, owner.marks), complete = true)
}

/**
 * The days of each of [owners]' X ([findXDates]), by uid, from the calendars
 * [viewer] belongs to: the ones they build and their partner's. When those
 * cannot be read, no X gets its day.
 */
internal suspend fun loadBoxDates(viewer: String, owners: List<BoxOwner>): Map<String, XDates> {
    val calendars = if (owners.all { it.marks == 0 }) {
        emptyList()
    } else {
        try {
            loadUserCalendars(viewer).let { it.building + it.opening }
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not load the calendars of the X boxes", e)
            return owners.associate { it.uid to XDates(emptyList(), complete = false) }
        }
    }
    return owners.associate { owner -> owner.uid to findXDates(owner, calendars, ::monthOrNull) }
}

/** A month's days ([loadMonth]), or null when Firestore fails. */
private suspend fun monthOrNull(calendar: Calendar): List<CalendarDay>? =
    try {
        loadMonth(calendar)
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "Could not load the days of the X boxes", e)
        null
    }

/** One account box (board Cuenta-Monto). */
internal sealed interface XBox {
    /** No X here. */
    data object Empty : XBox

    /** An X whose day is still loading: the box stays blank, so the X never shows whole and then draws. */
    data object Waiting : XBox

    /** An X whose day was not found: it shows whole, with no motion. */
    data object Still : XBox

    /** An X by the day it was earned, its own pencil mark: it draws on the first time the person sees it. */
    data class Marked(val mark: PendingMark) : XBox
}

/**
 * [owner]'s three boxes, left to right: one X per box up to their
 * [BoxOwner.marks], oldest on the left, each by its day from [dates] (null
 * while they load). The days found fill the newest places; an older place
 * without one shows its X still. The rest are empty.
 */
internal fun xBoxes(owner: BoxOwner, dates: XDates?): List<XBox> =
    List(X_FOR_DEBT) { place ->
        when {
            place >= owner.marks -> XBox.Empty
            dates == null -> XBox.Waiting
            else -> dates.dates.getOrNull(place + dates.dates.size - owner.marks)
                ?.let { XBox.Marked(boxMark(owner.uid, it)) }
                ?: XBox.Still
        }
    }

/** An X in [owner]'s box by its [date] (x-lapiz: `casilla/<who>/<date>`), theirs for the count. */
private fun boxMark(owner: String, date: LocalDate) =
    PendingMark(id = MarkIds.box(owner, date), date = date, surface = MarkSurface.CARD, draw = PencilDraw.X, owner = owner)

private const val BOX_MARK_PREFIX = "casilla/"

/**
 * Whether a seen mark stays once the boxes are known (x-lapiz: "Prune ids
 * whose X no longer exist (erased after «Ya me pagó»)"): a box X of an owner
 * whose days were all read ([complete], their uids) stays only while it is
 * among the boxes [shown]; a box X of an owner still loading or partly read
 * stays, and so does every mark of another surface.
 */
internal fun keepsBoxMark(id: String, complete: Set<String>, shown: Set<String>): Boolean {
    if (!id.startsWith(BOX_MARK_PREFIX)) return true
    val owner = id.removePrefix(BOX_MARK_PREFIX).substringBefore('/')
    return owner !in complete || id in shown
}

/** The pencil marks among [boxes], for the queue that draws the new ones in date order. */
internal fun boxMarks(boxes: List<XBox>): List<PendingMark> = boxes.filterIsInstance<XBox.Marked>().map { it.mark }

/** What a screen reader hears for both rows of boxes (board Cuenta-Monto): the words of «Las X». */
internal fun xBoxesDescription(mine: Long, theirs: Long): String =
    "Tienes $mine X y tu pareja $theirs. Cada tres X se debe el monto a la pareja."
