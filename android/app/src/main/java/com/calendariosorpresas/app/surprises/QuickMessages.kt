package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import com.calendariosorpresas.app.surprises.ideas.quickRepliesLine
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import com.calendariosorpresas.app.ui.theme.LocalPalette

/*
 * The quick messages ("la app tendrá 5 respuestas/mensajes rápidas",
 * requirement 10; "Creador y receptor pueden utilizarlos", 52) are the AI's
 * (point 4): in the day's conversation, replies to the partner's last message
 * (or, for the recipient, to the surprise), written by the server. With no AI
 * there are no suggestions and no fixed fallback (L20). The builder's editor
 * takes its own from the day's ideas (surprises/ideas).
 */

/** A quick reply's pill (board Abrir-Mensaje): 36 high, fully rounded. */
private val ChipShape = RoundedCornerShape(18.dp)

/**
 * The quick replies as chips; [onPick] gets the one tapped. While they load,
 * fail or hit the daily cap a line says so in their place; with nothing to
 * answer, or no AI, nothing shows.
 */
@Composable
internal fun QuickMessageChips(replies: QuickRepliesState, enabled: Boolean, onPick: (String) -> Unit) {
    if (replies == QuickRepliesState.Hidden) return
    val muted = LocalPalette.current.muted
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Mensajes rápidos", style = MaterialTheme.typography.labelMedium, color = muted)
        if (replies is QuickRepliesState.Ready) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                replies.replies.forEach { message -> QuickMessageChip(message, enabled) { onPick(message) } }
            }
        }
        quickRepliesLine(replies)?.let { line ->
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/**
 * One quick reply as board Abrir-Mensaje draws it: Roboto 14 in ink on the
 * notebook's paper, in a pill with a muted border, pressed with the press veil
 * in place of the ripple. It grows with the font, and its touch target is 48
 * high. Disabled (while a message goes), the text and the border fade.
 */
@Composable
private fun QuickMessageChip(text: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .background(palette.almanac.notebook, ChipShape)
            .border(1.dp, palette.muted.copy(alpha = if (enabled) 0.5f else 0.25f), ChipShape)
            .clickable(
                interactionSource = source,
                indication = rememberPressVeil(ChipShape),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else palette.muted,
        )
    }
}

/** [draft] with [quick] added: alone when the draft is empty, after a space otherwise. */
internal fun withQuickMessage(draft: String, quick: String): String =
    if (draft.isBlank()) quick else "${draft.trimEnd()} $quick"
