package com.calendariosorpresas.app.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.DashedRule
import com.calendariosorpresas.app.surprises.DayContent
import com.calendariosorpresas.app.surprises.DayContentSlot
import com.calendariosorpresas.app.surprises.DayConversation
import com.calendariosorpresas.app.surprises.DayOpen
import com.calendariosorpresas.app.surprises.DayReadCache
import com.calendariosorpresas.app.surprises.DayReadKey
import com.calendariosorpresas.app.surprises.DayReadState
import com.calendariosorpresas.app.surprises.EmptyDay
import com.calendariosorpresas.app.surprises.EmptyMark
import com.calendariosorpresas.app.surprises.ProofView
import com.calendariosorpresas.app.surprises.SeenState
import com.calendariosorpresas.app.surprises.StateLine
import com.calendariosorpresas.app.surprises.StateTile
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseContent
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.slotPhaseOf

internal sealed interface AlbumDayState {
    data object Loading : AlbumDayState
    data object Error : AlbumDayState
    data class Loaded(val surprise: SurpriseResult, val open: DayOpen?) : AlbumDayState
}

/** The album's day from the day's shared read: its surprise and seen mark, one that can't be read counting as none. */
internal fun albumDayState(content: DayContent): AlbumDayState.Loaded =
    AlbumDayState.Loaded(content.surprise, (content.seen as? SeenState.Loaded)?.open)

/** The empty day's headline, the day's own ([com.calendariosorpresas.app.surprises.closedDayText]). */
internal const val ALBUM_EMPTY_HEADLINE = "Este día quedó vacío."

/** What the album shows of a day (UX batch S4): the day's own empty sheet and state lines, never bare text. */
internal sealed interface AlbumDayShows {
    /** The day's empty sheet under [ALBUM_EMPTY_HEADLINE] ([EmptyDay]); the server's [mark] says whose X it was. */
    data class Empty(val mark: EmptyMark?) : AlbumDayShows

    /** One of the day's state lines ([StateLine]): its [tile] and its [text]. */
    data class Line(val tile: StateTile, val text: String) : AlbumDayShows

    /** The surprise, a challenge's proof and the day's conversation. */
    data object Filled : AlbumDayShows
}

/**
 * A day the midnight job left empty ([CalendarDay.emptyAt]): its sheet, with
 * the X it cost, or the grace month's none. A day that opened before its
 * calendar was made ([CalendarDay.beforeCalendar]): its sheet, naming no X.
 * Null for any other day, which is read.
 */
internal fun albumEmptyDay(day: CalendarDay): AlbumDayShows.Empty? = when {
    day.emptyAt != null -> AlbumDayShows.Empty(EmptyMark(grace = day.grace))
    day.beforeCalendar -> AlbumDayShows.Empty(mark = null)
    else -> null
}

/**
 * A read day: its surprise; a drawn day never filled; or, with nothing stored,
 * the empty sheet naming no X, since the midnight job did not charge it. The
 * rules deny the recipient a day with nothing stored, and a debtor ([owesDebt])
 * a day they never opened, which says so.
 */
internal fun albumDayShows(loaded: AlbumDayState.Loaded, isBuilder: Boolean, owesDebt: Boolean): AlbumDayShows =
    when (val result = loaded.surprise) {
        is SurpriseResult.Ready -> if (result.surprise.isFilled) {
            AlbumDayShows.Filled
        } else {
            AlbumDayShows.Line(StateTile.PREPARING, "Se sorteó, pero quedó sin llenar.")
        }
        SurpriseResult.Empty -> AlbumDayShows.Empty(mark = null)
        SurpriseResult.Locked -> if (!isBuilder && owesDebt && loaded.open == null) {
            AlbumDayShows.Line(StateTile.LOCKED, "Bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó».")
        } else {
            AlbumDayShows.Empty(mark = null)
        }
    }

/**
 * One day of the album, as it was: the surprise (its photos, a voucher's state
 * and expiry, a challenge's deadline), the challenge's proof and the day's
 * conversation; or, for a day that holds nothing, why. Read-only: it writes no
 * seen mark and offers no redemption or proof upload, and the conversation of a
 * past day is already closed. The recipient can save the photos and a video to
 * the phone, as on the day itself.
 *
 * The album's only per-day rendering, built on front B's surprise display
 * ([SurpriseContent], [ProofView], [DayConversation]) and the day's own empty
 * sheet and state lines ([EmptyDay], [StateLine]). When a day holds more, this
 * is the one place to extend.
 *
 * A day the midnight job left empty ([CalendarDay.emptyAt]) shows as empty,
 * without reading anything ([albumEmptyDay]). [owesDebt]: the user has an
 * open debt; the rules then keep a day they never opened closed, here too.
 *
 * It reads the day's shared read ([DayReadCache]), the same one the day's
 * own screen reads: a day seen there shows at once, refreshed behind it.
 */
@Composable
internal fun AlbumDay(calendarId: String, day: CalendarDay, isBuilder: Boolean, owesDebt: Boolean) {
    albumEmptyDay(day)?.let { empty ->
        AlbumDayShown(empty, calendarId, day, null, isBuilder)
        return
    }
    val key = DayReadKey(calendarId, day.id, isBuilder)
    val read = remember(key) { DayReadCache.reads.open(key) }
    val readState = read.state
    val state = when (readState) {
        DayReadState.Waiting -> AlbumDayState.Loading
        DayReadState.Failed -> AlbumDayState.Error
        is DayReadState.Ready -> albumDayState(readState.value)
    }
    // The day's skeleton and its error row (abrir-dia §4); the album's day has no open to confirm.
    DayContentSlot(
        phase = slotPhaseOf(readState),
        error = "No se pudo abrir el día. Inténtalo de nuevo.",
        onRetry = read::restart,
    ) {
        when (val current = state) {
            AlbumDayState.Loading, AlbumDayState.Error -> Unit
            is AlbumDayState.Loaded -> {
                val surprise = (current.surprise as? SurpriseResult.Ready)?.surprise
                AlbumDayShown(albumDayShows(current, isBuilder, owesDebt), calendarId, day, surprise, isBuilder)
            }
        }
    }
}

/** What [albumDayShows] or [albumEmptyDay] chose; [surprise] is the one a filled day shows. */
@Composable
private fun AlbumDayShown(shows: AlbumDayShows, calendarId: String, day: CalendarDay, surprise: Surprise?, isBuilder: Boolean) {
    when (shows) {
        is AlbumDayShows.Empty -> EmptyDay(day.unlockAt, shows.mark, ALBUM_EMPTY_HEADLINE, isBuilder)
        is AlbumDayShows.Line -> StateLine(shows.tile, shows.text)
        AlbumDayShows.Filled -> surprise?.let { FilledDay(calendarId, day, it, isBuilder) }
    }
}

/** The surprise, a challenge's proof and the day's conversation (closed by now), apart by the boards' dashed rule. */
@Composable
private fun FilledDay(calendarId: String, day: CalendarDay, surprise: Surprise, isBuilder: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurpriseContent(surprise, canSave = !isBuilder)
        if (surprise.type == SurpriseType.CHALLENGE) {
            DashedRule()
            ProofView(calendarId, day.id, surprise.dueAt)
        }
        DashedRule()
        DayConversation(calendarId, day.id, day.unlockAt, isRecipient = !isBuilder)
    }
}
