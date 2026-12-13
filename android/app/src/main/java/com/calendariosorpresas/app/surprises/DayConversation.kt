package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.surprises.ideas.IdeaTarget
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import com.calendariosorpresas.app.surprises.ideas.rememberQuickReplies
import com.calendariosorpresas.app.surprises.ideas.replyTarget
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

/** The box's last send: none, one running, or one that failed. */
internal enum class SendStatus { Idle, Sending, Failed }

/** The status once new text goes in: it clears a failed send, never a running one. */
internal fun SendStatus.withNewText(): SendStatus = if (this == SendStatus.Failed) SendStatus.Idle else this

/**
 * The box and its status after [edit] of [draft]. While a send runs the text stays as it was sent
 * (a moved cursor still goes through), so «Enviar» can't send it twice; otherwise the edit goes
 * in, and only new text clears a failed send.
 */
internal fun editedDraft(draft: TextFieldValue, edit: TextFieldValue, status: SendStatus): Pair<TextFieldValue, SendStatus> {
    val newText = edit.text != draft.text
    return when {
        status == SendStatus.Sending && newText -> draft to status
        newText -> edit to status.withNewText()
        else -> edit to status
    }
}

/** A message's corners (boards Abrir-Audio and Abrir-Fotos): the one at its author's side is sharp. */
private val MineShape = RoundedCornerShape(topStart = 10.dp, topEnd = 2.dp, bottomEnd = 10.dp, bottomStart = 10.dp)
private val TheirsShape = RoundedCornerShape(topStart = 2.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 10.dp)

/** What goes under the day's messages (boards Abrir-Mensaje, Abrir-Audio and Abrir-Fotos). */
internal sealed interface ConversationFooter {
    /** Whether the day is over: «Cerrada» goes beside the title. */
    val isClosed: Boolean get() = this == Closed

    /** The day is over: «La conversación de este día ya se cerró.» */
    data object Closed : ConversationFooter

    /** Nothing yet: the messages are loading, or no one is signed in. */
    data object None : ConversationFooter

    /** The box to write as [myUid] under [messages]; [isFirstReply] gives it the first reply's 100 to 200 characters (47). */
    data class Write(val myUid: String, val messages: List<DayMessage>, val isFirstReply: Boolean) : ConversationFooter
}

/**
 * What goes under the [messages] (null while they load) for [myUid]: the
 * phone's clock ([isOpen]) closes the day whatever has loaded; the recipient's
 * ([isRecipient]) first reply is the message with [FIRST_REPLY_ID].
 */
internal fun conversationFooter(
    isOpen: Boolean,
    messages: List<DayMessage>?,
    myUid: String?,
    isRecipient: Boolean,
): ConversationFooter = when {
    !isOpen -> ConversationFooter.Closed
    messages == null || myUid == null -> ConversationFooter.None
    else -> ConversationFooter.Write(myUid, messages, isFirstReply = isRecipient && messages.none { it.id == FIRST_REPLY_ID })
}

/**
 * The line beside «Enviar» (board Abrir-Mensaje): the [count] and the [words]
 * after it («98» and « / 200 (mínimo 100)»), the number drawn in ink; or,
 * with no count, what keeps the message from going. [isError] draws it in the
 * error color.
 */
internal data class ComposerHint(val count: Int?, val words: String, val isError: Boolean) {
    /** The whole line, as it reads. */
    val text: String get() = if (count == null) words else "$count$words"
}

/**
 * Whether «Enviar» works: the message has no [problem], none is [sending], and
 * no chosen quick reply is [flying] (it is not in the draft until its ink lands).
 */
internal fun canSend(problem: MessageProblem?, sending: Boolean, flying: Boolean): Boolean =
    problem == null && !sending && !flying

/** The line beside «Enviar» for [message] (trimmed) and its [problem], up to [max]. */
internal fun composerHint(message: String, problem: MessageProblem?, isFirstReply: Boolean, max: Int): ComposerHint {
    val count = messageLength(message)
    // Too short is not an error: the count says how far it is.
    val isError = message.isNotEmpty() && (problem == MessageProblem.TOO_LONG || problem == MessageProblem.NOT_ENOUGH_TEXT)
    return when {
        problem == MessageProblem.NOT_ENOUGH_TEXT && message.isNotEmpty() ->
            ComposerHint(null, "Más del 60 % tiene que ser texto: no se puede responder solo con emoji.", isError)
        // The maximum counts UTF-16 units, where many emoji take two or more.
        problem == MessageProblem.TOO_LONG && count <= max ->
            ComposerHint(null, "Demasiado largo: algunos emoji ocupan más de un carácter.", isError)
        isFirstReply -> ComposerHint(count, " / $max (mínimo $FIRST_REPLY_MIN)", isError)
        else -> ComposerHint(count, " / $max", isError)
    }
}

/**
 * The day's conversation ("una conversación con varios mensajes", 31), for
 * both members once the recipient has opened the day. Both write ("los dos",
 * 46), only that day ("solo eso día", 48); the recipient's first reply has 100
 * to 200 characters (47). The phone's clock only decides whether the box to
 * write shows: `firestore.rules` holds the window on the server clock. Each
 * message goes once [beforeSend] returns (the recipient's seen mark, which the
 * rules need to take a message: [SeenGate]); a throw there fails the send.
 */
@Composable
internal fun DayConversation(
    calendarId: String,
    dayId: String,
    unlockAt: Instant,
    isRecipient: Boolean,
    beforeSend: suspend () -> Unit = {},
) {
    val myUid = rememberCurrentUser()?.uid
    var messages by remember(calendarId, dayId) { mutableStateOf<List<DayMessage>?>(null) }
    var failed by remember(calendarId, dayId) { mutableStateOf(false) }
    // «Reintentar» bumps it, which starts the listener again.
    var listening by remember(calendarId, dayId) { mutableIntStateOf(0) }
    LaunchedEffect(calendarId, dayId, listening) {
        failed = false
        try {
            dayMessages(calendarId, dayId).collect { messages = it }
        } catch (e: FirebaseFirestoreException) {
            Log.w("DayConversation", "Could not listen to the conversation of $dayId", e)
            failed = true
        }
    }
    val isOpen = isConversationOpen(unlockAt, Instant.now())
    val current = messages
    val footer = conversationFooter(isOpen, current, myUid, isRecipient)
    val muted = LocalPalette.current.muted

    Column {
        ConversationTitle(closed = footer.isClosed)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 14.dp)) {
            val status = MaterialTheme.typography.bodyMedium
            when {
                failed -> RetryStatus("No se pudo cargar la conversación.", onRetry = { listening++ })
                current == null -> Text("Cargando la conversación…", style = status, color = muted)
                current.isEmpty() ->
                    Text(if (isOpen) "Todavía no hay mensajes." else "Nadie escribió ese día.", style = status, color = muted)
                else -> current.forEach { MessageBubble(it, isMine = it.authorUid == myUid) }
            }
        }
        when (footer) {
            ConversationFooter.Closed -> Text(
                text = "La conversación de este día ya se cerró.",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
            ConversationFooter.None -> Unit
            is ConversationFooter.Write -> {
                // The AI's quick replies to the partner's last message (to the surprise, before the first reply).
                val replies = rememberQuickReplies(calendarId, dayId, replyTarget(footer.messages, footer.myUid, isRecipient))
                MessageComposer(footer.isFirstReply, replies, Modifier.padding(top = 14.dp)) { text ->
                    beforeSend()
                    sendMessage(calendarId, dayId, footer.myUid, text, footer.isFirstReply)
                }
            }
        }
    }
}

/**
 * «La conversación del día» in Alfa Slab One, a heading, with «Cerrada» at
 * the line's end once the day is over (boards Abrir-Audio and Abrir-Fotos).
 */
@Composable
private fun ConversationTitle(closed: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "La conversación del día",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
        )
        if (closed) {
            Text(
                text = "Cerrada",
                style = MaterialTheme.typography.labelMedium,
                color = LocalPalette.current.muted,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

/**
 * A message (boards Abrir-Audio and Abrir-Fotos): who wrote it and when, over
 * the text; one's own on the paper tinted with the primary, the partner's on
 * white paper with a muted edge (the notebook's paper on a dark palette).
 * TalkBack reads the two as one.
 */
@Composable
private fun MessageBubble(message: DayMessage, isMine: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val shape = if (isMine) MineShape else TheirsShape
    val paper = when {
        isMine -> lerp(scheme.surface, scheme.primary, 0.1f)
        palette.isDark -> palette.almanac.notebook
        else -> Color.White
    }
    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        val time = message.sentAt?.let { timeFormat.format(it.atZone(ZoneId.systemDefault())) }
        Text(
            text = listOfNotNull(if (isMine) "Tú" else "Tu pareja", time).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
        )
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(paper, shape)
                .then(if (isMine) Modifier else Modifier.border(1.dp, palette.muted.copy(alpha = 0.3f), shape))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

/**
 * The box to write a message (board Abrir-Mensaje): the first reply's line,
 * the quick [replies] in pencil, the notebook's ruled field, then the count
 * beside «Enviar». A chosen reply flies to the field's cursor and goes in
 * there when it lands ([withQuickMessage]). [send] throws [FirebaseFirestoreException]; while it
 * runs the box is read-only ([editedDraft]), and it is emptied once the message is stored. The
 * draft survives a configuration change.
 */
@Composable
private fun MessageComposer(
    isFirstReply: Boolean,
    replies: QuickRepliesState,
    modifier: Modifier = Modifier,
    send: suspend (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var status by remember { mutableStateOf(SendStatus.Idle) }
    var flying by remember { mutableStateOf(false) }
    val target = remember { IdeaTarget() }
    val message = text.text.trim()
    val problem = messageProblem(message, isFirstReply)
    val max = if (isFirstReply) FIRST_REPLY_MAX else MESSAGE_MAX
    val hint = composerHint(message, problem, isFirstReply, max)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier) {
        if (isFirstReply) {
            Text(
                text = "Tu primera respuesta va de $FIRST_REPLY_MIN a $FIRST_REPLY_MAX caracteres. Después, escribe lo que quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalPalette.current.muted,
            )
        }
        QuickMessageList(
            replies = replies,
            enabled = status != SendStatus.Sending,
            draft = { text },
            target = target,
            onFlying = { flying = it },
            // The chosen reply's copy flies over the field below.
            modifier = Modifier.zIndex(1f),
        ) { quick ->
            text = withQuickMessage(text, quick)
            status = status.withNewText()
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // No truncation while typing: cutting at the maximum could split an emoji in half.
            NotebookField(
                value = text,
                onValueChange = { edit ->
                    // A moved cursor is not an edit; while a send runs the text stays as sent.
                    val (next, nextStatus) = editedDraft(text, edit, status)
                    text = next
                    status = nextStatus
                },
                // Not read-only while sending: a focused field that stops being writeable ends the
                // keyboard session. editedDraft already keeps the text as sent until the send ends.
                label = if (isFirstReply) "Tu respuesta" else "Escribe un mensaje",
                ruled = true,
                minLines = if (isFirstReply) 4 else 1,
                onTextLayout = target::onTextLayout,
                onTextPositioned = target::onTextPositioned,
                // Too long or emoji only, as the count line says (the old field's isError).
                isError = hint.isError,
                errorText = hint.text,
            )
            // «Enviar» and the line about it under it, 8 dp apart (F5).
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ComposerHintText(hint, Modifier.weight(1f))
                    // The compact Primary: 44 drawn in its own 48 touch target.
                    EditorPrimaryButton(
                        text = "Enviar",
                        enabled = canSend(problem, sending = status == SendStatus.Sending, flying = flying),
                        compact = true,
                        busy = status == SendStatus.Sending,
                    ) {
                        status = SendStatus.Sending
                        scope.launch {
                            status = try {
                                send(message)
                                // The box held still while it went, so it holds just what was sent.
                                text = TextFieldValue("")
                                SendStatus.Idle
                            } catch (e: FirebaseFirestoreException) {
                                Log.w("MessageComposer", "Could not send the message", e)
                                SendStatus.Failed
                            }
                        }
                    }
                }
                if (status == SendStatus.Failed) {
                    EditorStatus(
                        "No se pudo enviar. Revisa tu conexión: solo se puede escribir el mismo día.",
                        failed = true,
                        placement = StatusPlacement.UNDER_CONTROL,
                    )
                }
            }
        }
    }
}

/** [hint] in Roboto 13, muted with its count in ink; all of it in the error color when it is one. */
@Composable
private fun ComposerHintText(hint: ComposerHint, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = buildAnnotatedString {
            hint.count?.let { count ->
                val ink = if (hint.isError) scheme.error else scheme.onSurface
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = ink)) { append("$count") }
            }
            append(hint.words)
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (hint.isError) scheme.error else LocalPalette.current.muted,
        modifier = modifier,
    )
}
