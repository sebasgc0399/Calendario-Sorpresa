package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import com.calendariosorpresas.app.surprises.ideas.rememberQuickReplies
import com.calendariosorpresas.app.surprises.ideas.replyTarget
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

private enum class SendStatus { Idle, Sending, Failed }

/**
 * The day's conversation ("una conversación con varios mensajes", 31), for
 * both members once the recipient has opened the day. Both write ("los dos",
 * 46), only that day ("solo eso día", 48); the recipient's first reply has 100
 * to 200 characters (47). The phone's clock only decides whether the box to
 * write shows: `firestore.rules` holds the window on the server clock.
 */
@Composable
internal fun DayConversation(calendarId: String, dayId: String, unlockAt: Instant, isRecipient: Boolean) {
    val myUid = rememberCurrentUser()?.uid
    var messages by remember(calendarId, dayId) { mutableStateOf<List<DayMessage>?>(null) }
    var failed by remember(calendarId, dayId) { mutableStateOf(false) }
    LaunchedEffect(calendarId, dayId) {
        try {
            dayMessages(calendarId, dayId).collect { messages = it }
        } catch (e: FirebaseFirestoreException) {
            Log.w("DayConversation", "Could not listen to the conversation of $dayId", e)
            failed = true
        }
    }
    val isOpen = isConversationOpen(unlockAt, Instant.now())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("La conversación del día", style = MaterialTheme.typography.titleSmall)
        val current = messages
        when {
            failed -> Text("No se pudo cargar la conversación.")
            current == null -> Text("Cargando la conversación…")
            current.isEmpty() -> Text(if (isOpen) "Todavía no hay mensajes." else "Nadie escribió ese día.")
            else -> current.forEach { MessageBubble(it, isMine = it.authorUid == myUid) }
        }
        when {
            !isOpen -> Text(
                "La conversación de este día ya se cerró.",
                style = MaterialTheme.typography.bodySmall,
            )
            current != null && myUid != null -> {
                val isFirstReply = isRecipient && current.none { it.id == FIRST_REPLY_ID }
                // The AI's quick replies to the partner's last message (to the surprise, before the first reply).
                val replies = rememberQuickReplies(calendarId, dayId, replyTarget(current, myUid, isRecipient))
                MessageComposer(isFirstReply, replies) { text -> sendMessage(calendarId, dayId, myUid, text, isFirstReply) }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: DayMessage, isMine: Boolean) {
    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Text(message.text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
        val time = message.sentAt?.let { timeFormat.format(it.atZone(ZoneId.systemDefault())) }
        Text(
            text = listOfNotNull(if (isMine) "Tú" else "Tu pareja", time).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The box to write a message, with the quick [replies] above it. [send]
 * throws [FirebaseFirestoreException]; the box is emptied once the message is
 * stored.
 */
@Composable
private fun MessageComposer(isFirstReply: Boolean, replies: QuickRepliesState, send: suspend (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf(SendStatus.Idle) }
    val message = text.trim()
    val problem = messageProblem(message, isFirstReply)
    val max = if (isFirstReply) FIRST_REPLY_MAX else MESSAGE_MAX

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isFirstReply) {
            Text("Tu primera respuesta va de $FIRST_REPLY_MIN a $FIRST_REPLY_MAX caracteres. Después, escribe lo que quieras.")
        }
        QuickMessageChips(replies, enabled = status != SendStatus.Sending) { quick ->
            text = withQuickMessage(text, quick)
            status = SendStatus.Idle
        }
        // No truncation while typing: cutting at the maximum could split an emoji in half.
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                status = SendStatus.Idle
            },
            label = { Text(if (isFirstReply) "Tu respuesta" else "Escribe un mensaje") },
            supportingText = { Text(composerHint(message, problem, isFirstReply, max)) },
            isError = message.isNotEmpty() && (problem == MessageProblem.TOO_LONG || problem == MessageProblem.NOT_ENOUGH_TEXT),
            minLines = if (isFirstReply) 3 else 1,
            modifier = Modifier.fillMaxWidth(),
        )
        if (status == SendStatus.Failed) {
            Text(
                text = "No se pudo enviar. Revisa tu conexión: solo se puede escribir el mismo día.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            enabled = problem == null && status != SendStatus.Sending,
            onClick = {
                status = SendStatus.Sending
                scope.launch {
                    status = try {
                        send(message)
                        text = ""
                        SendStatus.Idle
                    } catch (e: FirebaseFirestoreException) {
                        Log.w("MessageComposer", "Could not send the message", e)
                        SendStatus.Failed
                    }
                }
            },
        ) { Text("Enviar") }
    }
}

/** The line under the box: the count, or what is missing. */
private fun composerHint(message: String, problem: MessageProblem?, isFirstReply: Boolean, max: Int): String {
    val count = messageLength(message)
    return when {
        problem == MessageProblem.NOT_ENOUGH_TEXT && message.isNotEmpty() ->
            "Más del 60 % tiene que ser texto: no se puede responder solo con emoji."
        // The maximum counts UTF-16 units, where many emoji take two or more.
        problem == MessageProblem.TOO_LONG && count <= max -> "Demasiado largo: algunos emoji ocupan más de un carácter."
        isFirstReply -> "$count / $max (mínimo $FIRST_REPLY_MIN)"
        else -> "$count / $max"
    }
}
