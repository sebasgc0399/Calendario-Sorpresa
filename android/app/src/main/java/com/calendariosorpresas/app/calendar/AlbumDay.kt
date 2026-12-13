package com.calendariosorpresas.app.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.DayContent
import com.calendariosorpresas.app.surprises.DayContentSlot
import com.calendariosorpresas.app.surprises.DayConversation
import com.calendariosorpresas.app.surprises.DayOpen
import com.calendariosorpresas.app.surprises.DayReadCache
import com.calendariosorpresas.app.surprises.DayReadKey
import com.calendariosorpresas.app.surprises.DayReadState
import com.calendariosorpresas.app.surprises.ProofView
import com.calendariosorpresas.app.surprises.SeenState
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

/**
 * One day of the album, as it was: the surprise (its photos, a voucher's state
 * and expiry, a challenge's deadline), the challenge's proof and the day's
 * conversation; or, for a day that holds nothing, why. Read-only: it writes no
 * seen mark and offers no redemption or proof upload, and the conversation of a
 * past day is already closed. The recipient can save the photos and a video to
 * the phone, as on the day itself.
 *
 * The album's only per-day rendering, built on front B's surprise display
 * ([SurpriseContent], [ProofView], [DayConversation]). When a day holds more,
 * this is the one place to extend.
 *
 * A day the midnight job left empty ([CalendarDay.emptyAt]) shows as empty,
 * without reading anything, with [emptyDayText]. [owesDebt]: the user has an
 * open debt; the rules then keep a day they never opened closed, here too.
 *
 * It reads the day's shared read ([DayReadCache]), the same one the day's
 * own screen reads: a day seen there shows at once, refreshed behind it.
 */
@Composable
internal fun AlbumDay(calendarId: String, day: CalendarDay, isBuilder: Boolean, owesDebt: Boolean) {
    if (day.emptyAt != null) {
        Text(emptyDayText(grace = day.grace, isBuilder = isBuilder))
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
            is AlbumDayState.Loaded -> when (val result = current.surprise) {
                is SurpriseResult.Ready -> if (result.surprise.isFilled) {
                    FilledDay(calendarId, day, result.surprise, isBuilder)
                } else {
                    Text("Se sorteó, pero quedó sin llenar.")
                }
                // The builder reads every day; nothing stored means nothing was built. No X is
                // named: without emptyAt the midnight job did not charge this day.
                SurpriseResult.Empty -> Text("Este día quedó vacío.")
                // The rules deny the recipient a day with nothing stored, and a debtor a day never opened.
                SurpriseResult.Locked -> Text(
                    if (!isBuilder && owesDebt && current.open == null) {
                        "Bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó»."
                    } else {
                        "Este día quedó vacío."
                    },
                )
            }
        }
    }
}

/**
 * What the album says of a day the midnight job left empty. Front B's dialog
 * says "Este día quedó vacío" on the same day; the album adds whose X it was
 * (answer 57), or, for a day of a grace month ([grace]), that it cost none and
 * no one, in the words the user approved.
 */
internal fun emptyDayText(grace: Boolean, isBuilder: Boolean): String = when {
    grace -> "Este día quedó vacío. Era el mes de gracia: no costó X."
    isBuilder -> "Este día quedó vacío: te costó una X."
    else -> "Este día quedó vacío: a tu pareja le costó una X."
}

/** The surprise, a challenge's proof and the day's conversation (closed by now). */
@Composable
private fun FilledDay(calendarId: String, day: CalendarDay, surprise: Surprise, isBuilder: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurpriseContent(surprise, canSave = !isBuilder)
        if (surprise.type == SurpriseType.CHALLENGE) {
            HorizontalDivider()
            ProofView(calendarId, day.id, surprise.dueAt)
        }
        HorizontalDivider()
        DayConversation(calendarId, day.id, day.unlockAt, isRecipient = !isBuilder)
    }
}
