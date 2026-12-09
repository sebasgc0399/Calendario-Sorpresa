package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant

private val QUICK_EMOJIS = listOf("❤️", "😍", "🥰", "😂", "😭", "👏", "🔥", "🎁")

private sealed interface RecipientState {
    data object Loading : RecipientState
    data object Error : RecipientState
    data object Locked : RecipientState

    /** The type is drawn but the builder has not filled it yet. */
    data object Waiting : RecipientState
    data class Ready(val surprise: Surprise) : RecipientState
}

private enum class SendStatus { Idle, Sending, Sent, Failed }

/**
 * What the recipient sees in a day: the surprise, once the server lets it be
 * read. Opening a filled surprise writes the "seen" mark, after which the
 * recipient can react.
 */
@Composable
internal fun RecipientDay(calendarId: String, dayId: String, unlockAt: Instant) {
    var state by remember(calendarId, dayId) { mutableStateOf<RecipientState>(RecipientState.Loading) }
    var open by remember(calendarId, dayId) { mutableStateOf<DayOpen?>(null) }
    LaunchedEffect(calendarId, dayId) {
        state = try {
            when (val result = fetchSurprise(calendarId, dayId)) {
                is SurpriseResult.Ready ->
                    if (result.surprise.isFilled) RecipientState.Ready(result.surprise) else RecipientState.Waiting
                // The rules deny a day with nothing stored, so it reads as locked.
                SurpriseResult.Locked, SurpriseResult.Empty -> RecipientState.Locked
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

    when (val current = state) {
        RecipientState.Loading -> Text("Abriendo…")
        RecipientState.Error -> Text("No se pudo abrir la sorpresa. Inténtalo de nuevo.")
        RecipientState.Locked -> Text(
            // The phone's clock only picks the wording; the server decided the lock.
            if (unlockAt.isAfter(Instant.now())) {
                "Todavía no. Esta sorpresa aún está cerrada."
            } else {
                "Aquí todavía no hay sorpresa. Vuelve más tarde."
            },
        )
        RecipientState.Waiting -> Text("Tu sorpresa aún se está preparando. Vuelve más tarde.")
        is RecipientState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SurpriseContent(current.surprise)
            open?.let { seen ->
                if (current.surprise.type == SurpriseType.CHALLENGE) {
                    HorizontalDivider()
                    ProofUpload(calendarId, dayId)
                }
                HorizontalDivider()
                ReactionPicker(
                    current = seen.reaction,
                    send = { reaction ->
                        saveReaction(calendarId, dayId, reaction)
                        open = seen.copy(reaction = reaction)
                    },
                )
            }
        }
    }
}

/** A filled surprise as it reads once opened: the recipient's view, and the builder's after it was seen. */
@Composable
internal fun SurpriseContent(surprise: Surprise) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        surprise.type?.let {
            Text(
                text = it.label,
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
        surprise.media?.let { RemoteMedia(it, description = "La foto de la sorpresa") }
        if (surprise.body.isNotBlank()) {
            Text(text = surprise.body, modifier = Modifier.padding(top = 4.dp))
        }
        if (surprise.type == SurpriseType.VOUCHER) VoucherState(surprise.redeemedAt)
    }
}

/**
 * An emoji or a text of 100 to 200 characters, like WhatsApp. Sending again
 * replaces the earlier reaction. [send] throws [FirebaseFirestoreException].
 */
@Composable
private fun ReactionPicker(current: Reaction?, send: suspend (Reaction) -> Unit) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(SendStatus.Idle) }
    var otherEmoji by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }

    fun submit(reaction: Reaction) {
        status = SendStatus.Sending
        scope.launch {
            status = try {
                send(reaction)
                SendStatus.Sent
            } catch (e: FirebaseFirestoreException) {
                Log.w("ReactionPicker", "Could not save the reaction", e)
                SendStatus.Failed
            }
        }
    }

    val idle = status != SendStatus.Sending
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = when (current) {
                null -> "Reacciona a tu sorpresa"
                is Reaction.Emoji -> "Tu reacción: ${current.value}"
                is Reaction.Text -> "Tu respuesta: ${current.value}"
            },
            style = MaterialTheme.typography.titleSmall,
        )
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            QUICK_EMOJIS.forEach { emoji ->
                TextButton(enabled = idle, onClick = { submit(Reaction.Emoji(emoji)) }) {
                    Text(emoji, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = otherEmoji,
                onValueChange = { otherEmoji = it.trim() },
                label = { Text("Otro emoji") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                enabled = idle && isValidReactionEmoji(otherEmoji),
                onClick = { submit(Reaction.Emoji(otherEmoji)) },
            ) { Text("Enviar") }
        }
        // The counter uses the minimum's unit (an emoji counts once). The maximum
        // counts UTF-16 units, where many emoji take two or more, so that case
        // gets its own message instead of a count under 200 beside a disabled button.
        val reply = text.trim()
        val count = reactionTextLength(reply)
        val tooLong = reply.length > REACTION_TEXT_MAX
        // No truncation while typing: cutting at 200 could split an emoji in half.
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("O escribe una respuesta") },
            supportingText = {
                Text(
                    if (tooLong && count <= REACTION_TEXT_MAX) {
                        "Demasiado larga: algunos emoji ocupan más de un carácter."
                    } else {
                        "$count / $REACTION_TEXT_MAX (mínimo $REACTION_TEXT_MIN)"
                    },
                )
            },
            isError = tooLong,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = idle && isValidReactionText(reply),
            onClick = { submit(Reaction.Text(reply)) },
        ) { Text("Enviar respuesta") }
        when (status) {
            SendStatus.Sent -> Text(
                text = "¡Enviado!",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            SendStatus.Failed -> Text(
                text = "No se pudo enviar. Inténtalo de nuevo.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            SendStatus.Idle, SendStatus.Sending -> Unit
        }
    }
}
