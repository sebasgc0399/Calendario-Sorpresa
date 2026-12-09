package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import com.calendariosorpresas.app.surprises.ideas.quickRepliesLine

/*
 * The quick messages ("la app tendrá 5 respuestas/mensajes rápidas",
 * requirement 10; "Creador y receptor pueden utilizarlos", 52) are the AI's
 * (point 4): in the day's conversation, replies to the partner's last message
 * (or, for the recipient, to the surprise), written by the server. With no AI
 * there are no suggestions and no fixed fallback (L20). The builder's editor
 * takes its own from the day's ideas (surprises/ideas).
 */

/**
 * The quick replies as chips; [onPick] gets the one tapped. While they load,
 * fail or hit the daily cap a line says so in their place; with nothing to
 * answer, or no AI, nothing shows.
 */
@Composable
internal fun QuickMessageChips(replies: QuickRepliesState, enabled: Boolean, onPick: (String) -> Unit) {
    if (replies == QuickRepliesState.Hidden) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Mensajes rápidos",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (replies is QuickRepliesState.Ready) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                replies.replies.forEach { message ->
                    SuggestionChip(enabled = enabled, onClick = { onPick(message) }, label = { Text(message) })
                }
            }
        }
        quickRepliesLine(replies)?.let { line ->
            Text(
                line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** [draft] with [quick] added: alone when the draft is empty, after a space otherwise. */
internal fun withQuickMessage(draft: String, quick: String): String =
    if (draft.isBlank()) quick else "${draft.trimEnd()} $quick"
