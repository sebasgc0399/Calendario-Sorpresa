package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant

private sealed interface RecipientState {
    data object Loading : RecipientState
    data object Error : RecipientState

    /**
     * Nothing to read: not open yet, or open with nothing stored or nothing filled;
     * [isEmpty] once the server marked it empty.
     */
    data class Locked(val isEmpty: Boolean) : RecipientState

    /** The type is drawn but the builder has not filled it yet, and the server has not marked the day empty. */
    data object Waiting : RecipientState
    data class Ready(val surprise: Surprise) : RecipientState
}

/**
 * What the recipient sees in a day: the surprise, once the server lets it be
 * read. Opening a filled surprise writes the "seen" mark, which opens the
 * day's conversation. [onType] hears the opened surprise's type, for the day's
 * header.
 */
@Composable
internal fun RecipientDay(calendarId: String, dayId: String, unlockAt: Instant, onType: (SurpriseType) -> Unit = {}) {
    var state by remember(calendarId, dayId) { mutableStateOf<RecipientState>(RecipientState.Loading) }
    var open by remember(calendarId, dayId) { mutableStateOf<DayOpen?>(null) }
    LaunchedEffect(calendarId, dayId) {
        state = try {
            when (val result = fetchSurprise(calendarId, dayId)) {
                // Drawn but never filled: once the server marked it empty, it says so.
                is SurpriseResult.Ready -> when {
                    result.surprise.isFilled -> RecipientState.Ready(result.surprise)
                    isDayEmpty(calendarId, dayId) -> RecipientState.Locked(isEmpty = true)
                    else -> RecipientState.Waiting
                }
                // The rules deny a day with nothing stored, so it reads as locked;
                // a day the server judged at its midnight has emptyAt.
                SurpriseResult.Locked, SurpriseResult.Empty -> RecipientState.Locked(isDayEmpty(calendarId, dayId))
            }
        } catch (e: FirebaseFirestoreException) {
            Log.w("RecipientDay", "Could not read surprise $dayId", e)
            RecipientState.Error
        }
        if (state is RecipientState.Ready) {
            open = try {
                markSeen(calendarId, dayId)
            } catch (e: FirebaseFirestoreException) {
                Log.w("RecipientDay", "Could not mark $dayId as seen", e)
                null
            }
        }
    }
    val openedType = (state as? RecipientState.Ready)?.surprise?.type
    val currentOnType by rememberUpdatedState(onType)
    LaunchedEffect(openedType) { openedType?.let(currentOnType) }

    when (val current = state) {
        RecipientState.Loading -> Text("Abriendo…")
        RecipientState.Error -> Text("No se pudo abrir la sorpresa. Inténtalo de nuevo.")
        is RecipientState.Locked -> Text(closedDayText(unlockAt, Instant.now(), current.isEmpty))
        RecipientState.Waiting -> Text("Tu sorpresa aún se está preparando. Vuelve más tarde.")
        is RecipientState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SurpriseContent(current.surprise, canSave = true, showsType = false)
            if (open != null) {
                if (current.surprise.type == SurpriseType.CHALLENGE) {
                    HorizontalDivider()
                    ProofUpload(calendarId, dayId, unlockAt, current.surprise.dueAt)
                }
                HorizontalDivider()
                DayConversation(calendarId, dayId, unlockAt, isRecipient = true)
            }
        }
    }
}

/**
 * What the recipient reads on a day with no surprise to show. A day the server
 * marked empty ([isEmpty], "ese día queda vacío para siempre", 29) says so,
 * whatever the phone's clock; otherwise the phone's clock only picks the
 * wording, since the server decided the lock.
 */
internal fun closedDayText(unlockAt: Instant, now: Instant, isEmpty: Boolean): String = when {
    isEmpty -> "Este día quedó vacío."
    unlockAt.isAfter(now) -> "Todavía no. Esta sorpresa aún está cerrada."
    else -> "Aquí todavía no hay sorpresa. Vuelve más tarde."
}

/**
 * The type line at the top of a filled surprise, as the album shows it; none
 * without [showsType] (the full-screen day, whose header names the type).
 */
internal fun contentTypeLabel(type: SurpriseType?, showsType: Boolean): String? = type?.label?.takeIf { showsType }

/**
 * A filled surprise as it reads once opened: the recipient's view, and the
 * builder's after it was seen. With [canSave] (the recipient), each photo and
 * a video can be saved to the phone's gallery. [showsType]: its own type line
 * ([contentTypeLabel]), which the album keeps and the day view leaves to its
 * header.
 */
@Composable
internal fun SurpriseContent(surprise: Surprise, canSave: Boolean = false, showsType: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        contentTypeLabel(surprise.type, showsType)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (surprise.title.isNotBlank()) {
            Text(
                text = surprise.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (surprise.type == SurpriseType.PHOTO) {
            PhotoAlbum(surprise.photos, description = "Una foto de la sorpresa") { path ->
                if (canSave) SaveToGalleryButton(path, photoContentType(path))
            }
        } else {
            surprise.media?.let { media ->
                RemoteMedia(media, description = "El archivo de la sorpresa")
                // "Descargarlas" (53) is about photos and videos, not audio.
                if (canSave && media.contentType.startsWith("video/")) SaveToGalleryButton(media.path, media.contentType)
            }
        }
        if (surprise.body.isNotBlank()) {
            Text(text = surprise.body, modifier = Modifier.padding(top = 4.dp))
        }
        if (surprise.type == SurpriseType.VOUCHER) VoucherState(surprise.redeemedAt, surprise.expiresAt)
        if (surprise.type == SurpriseType.CHALLENGE) surprise.dueAt?.let { ChallengeDeadline(it) }
    }
}
