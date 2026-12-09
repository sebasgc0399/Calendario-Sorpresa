package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.DayOpen
import com.calendariosorpresas.app.surprises.ProofView
import com.calendariosorpresas.app.surprises.Reaction
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseContent
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.fetchOpen
import com.calendariosorpresas.app.surprises.fetchSurprise
import com.google.firebase.firestore.FirebaseFirestoreException

private const val TAG = "AlbumDay"

private sealed interface AlbumDayState {
    data object Loading : AlbumDayState
    data object Error : AlbumDayState
    data class Loaded(val surprise: SurpriseResult, val open: DayOpen?) : AlbumDayState
}

/**
 * One day of the album, as it was: the surprise with its voucher state, the
 * challenge's proof and the reaction; or, for a day that holds nothing, why.
 * Read-only: it writes no seen mark and offers no reaction or redemption.
 *
 * The album's only per-day rendering, built on front B's surprise display
 * ([SurpriseContent], [ProofView]). When a day holds more (a conversation
 * instead of one reaction, several photos, a voucher's expiry, a challenge's
 * deadline), this is the one place to extend.
 *
 * A day the midnight job left empty ([CalendarDay.emptyAt]) shows as empty with
 * the X it cost its builder, without reading anything. [owesDebt]: the user has
 * an open debt; the rules then keep a day they never opened closed, here too.
 */
@Composable
internal fun AlbumDay(calendarId: String, day: CalendarDay, isBuilder: Boolean, owesDebt: Boolean) {
    if (day.emptyAt != null) {
        Text(if (isBuilder) "Quedó vacío: te costó una X." else "Quedó vacío: a tu pareja le costó una X.")
        return
    }
    val state by produceState<AlbumDayState>(AlbumDayState.Loading, calendarId, day.id) {
        value = try {
            AlbumDayState.Loaded(fetchSurprise(calendarId, day.id), readOpen(calendarId, day.id))
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not read day ${day.id} of $calendarId", e)
            AlbumDayState.Error
        }
    }
    when (val current = state) {
        AlbumDayState.Loading -> Text("Abriendo…")
        AlbumDayState.Error -> Text("No se pudo abrir el día. Inténtalo de nuevo.")
        is AlbumDayState.Loaded -> when (val result = current.surprise) {
            is SurpriseResult.Ready -> if (result.surprise.isFilled) {
                FilledDay(calendarId, day.id, result.surprise, current.open, isBuilder)
            } else {
                Text("Se sorteó, pero quedó sin llenar.")
            }
            // The builder reads every day; nothing stored means nothing was built.
            SurpriseResult.Empty -> Text("Quedó vacío.")
            // The rules deny the recipient a day with nothing stored, and a debtor a day never opened.
            SurpriseResult.Locked -> Text(
                if (!isBuilder && owesDebt && current.open == null) {
                    "Bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó»."
                } else {
                    "Quedó vacío."
                },
            )
        }
    }
}

/** The seen mark, or null when there is none or it cannot be read: the day still shows. */
private suspend fun readOpen(calendarId: String, dayId: String): DayOpen? =
    try {
        fetchOpen(calendarId, dayId)
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "Could not read the seen mark of $dayId", e)
        null
    }

@Composable
private fun FilledDay(calendarId: String, dayId: String, surprise: Surprise, open: DayOpen?, isBuilder: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurpriseContent(surprise)
        if (surprise.type == SurpriseType.CHALLENGE) {
            HorizontalDivider()
            ProofView(calendarId, dayId)
        }
        open?.reaction?.let { reaction ->
            HorizontalDivider()
            when (reaction) {
                is Reaction.Emoji -> Text(if (isBuilder) "Su reacción: ${reaction.value}" else "Tu reacción: ${reaction.value}")
                is Reaction.Text -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (isBuilder) "Su respuesta:" else "Tu respuesta:", style = MaterialTheme.typography.labelLarge)
                    Text(reaction.value)
                }
            }
        }
    }
}
