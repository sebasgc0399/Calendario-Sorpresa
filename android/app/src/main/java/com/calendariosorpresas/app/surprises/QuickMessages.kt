package com.calendariosorpresas.app.surprises

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.calendariosorpresas.app.surprises.ideas.IdeaTarget
import com.calendariosorpresas.app.surprises.ideas.PencilIdeasList
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import com.calendariosorpresas.app.surprises.ideas.ideaOffset
import com.calendariosorpresas.app.surprises.ideas.ideasHeading
import com.calendariosorpresas.app.surprises.ideas.ideasHeadingSpoken
import com.calendariosorpresas.app.surprises.ideas.insertIdea
import com.calendariosorpresas.app.surprises.ideas.quickRepliesLine
import com.calendariosorpresas.app.surprises.ideas.withIdea
import com.calendariosorpresas.app.ui.theme.LocalPalette

/*
 * The quick messages ("la app tendrá 5 respuestas/mensajes rápidas",
 * requirement 10; "Creador y receptor pueden utilizarlos", 52) are the AI's
 * (point 4): in the day's conversation, replies to the partner's last message
 * (or, for the recipient, to the surprise), written by the server. With no AI
 * there are no suggestions and no fixed fallback (L20). The builder's editor
 * takes its own from the day's ideas (surprises/ideas). Both show them in the
 * same pencil list (otras-ideas SPEC.md:14-15, the judge's verdict on B4).
 */

/** What arrives: `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)` (DEC). */
private val LineIn = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * What the conversation's pencil list gets after each of the quick replies'
 * states, folded over them in order. With no «Otras ideas», a request (a new
 * message to answer) starts a phase: the eraser wipes the replies on the
 * paper, the pencil waits on the first row, then writes the new ones. Replies
 * already known show at rest, with no phase.
 */
internal data class QuickReplyPage(
    /** Whether the list shows: not with nothing to answer, nor with no AI. */
    val visible: Boolean = false,
    /** The replies the pencil writes or shows; none while a request runs; after a failure, the ones its eraser wiped. */
    val lines: List<String> = emptyList(),
    /** True while a request runs. */
    val writing: Boolean = false,
    /** The list's phase: a new number for each request; 0 for a list that first shows at rest. */
    val phase: Int = 0,
    /** How many requests so far, so that no phase number comes back. */
    val requests: Int = 0,
    /** The replies on the paper when the running request began: its eraser wipes them. */
    val erasing: List<String> = emptyList(),
    /** The failure's or the cap's line, under the list. */
    val line: String? = null,
) {
    /** Whether the running phase starts with the eraser. */
    val erase: Boolean get() = erasing.isNotEmpty()

    /** What is on the paper when the list first shows: while a request runs, the replies its eraser wipes. */
    val paper: List<String> get() = if (writing) erasing else lines

    fun next(state: QuickRepliesState): QuickReplyPage = when (state) {
        // The list goes. Replies left at rest stay on the paper for the next request's eraser.
        QuickRepliesState.Hidden -> copy(
            visible = false,
            writing = false,
            phase = 0,
            lines = if (writing) emptyList() else lines,
            erasing = emptyList(),
            line = null,
        )
        QuickRepliesState.Loading -> copy(
            visible = true,
            writing = true,
            phase = requests + 1,
            requests = requests + 1,
            erasing = lines,
            lines = emptyList(),
            line = null,
        )
        is QuickRepliesState.Ready -> when {
            // The running phase writes them.
            writing -> copy(lines = state.replies, writing = false)
            // A list already showing keeps its phase: a new number would cancel one still writing.
            visible -> copy(lines = state.replies, line = null)
            else -> copy(visible = true, lines = state.replies, phase = 0, erasing = emptyList(), line = null)
        }
        // The running phase ends with nothing written: the eraser is undone, so the replies it
        // wiped come back (otras-ideas E3, SPEC.md:348), and the line says why. A missing
        // function is not a failure: it comes as Hidden, and the list goes with no line.
        QuickRepliesState.Failed, QuickRepliesState.Cap ->
            copy(visible = true, writing = false, lines = if (writing) erasing else lines, line = quickRepliesLine(state))
    }
}

/** The page folded over the states as they come, kept while the list is hidden; a state seen twice in a row counts once. */
private class QuickReplyPages {
    private var last: QuickRepliesState? = null
    private var page = QuickReplyPage()

    fun after(state: QuickRepliesState): QuickReplyPage {
        if (state != last) {
            page = page.next(state)
            last = state
        }
        return page
    }
}

/**
 * The quick replies in pencil, above the reply field: «MENSAJES RÁPIDOS»
 * (read «Mensajes rápidos») with «Escribiendo…» on its right while they come
 * and are written, the replies' rows, and under them the failure's or the
 * cap's line, read out. A chosen reply flies to [draft]'s cursor in the field
 * laid out through [target] ([quickMessageOffset]), and [onPick] gets it when
 * its ink lands; [onFlying] follows the flight. Nothing shows with nothing to
 * answer, or with no AI. Give it a higher `zIndex` than the field below.
 */
@Composable
internal fun QuickMessageList(
    replies: QuickRepliesState,
    enabled: Boolean,
    draft: () -> TextFieldValue,
    target: IdeaTarget,
    onFlying: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    val pages = remember { QuickReplyPages() }
    val page = remember(replies) { pages.after(replies) }
    if (!page.visible) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        PencilIdeasList(
            heading = ideasHeading(SurpriseType.MESSAGE),
            headingSpoken = ideasHeadingSpoken(SurpriseType.MESSAGE),
            lines = page.lines,
            writing = page.writing,
            phase = page.phase,
            erase = page.erase,
            enabled = enabled,
            onOtherIdeas = null,
            target = target,
            insertionOffset = { reply -> quickMessageOffset(draft(), reply) },
            onChosen = onPick,
            // The chosen reply's copy flies over the line below.
            modifier = Modifier.zIndex(1f),
            onFlying = onFlying,
            showsWriting = true,
            startLines = page.paper,
        )
        page.line?.let { line ->
            // Otras-ideas E5: the line fades in over 150 ms (a cut with "Quitar animaciones").
            val shown = remember(line) { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(visibleState = shown, enter = fadeIn(tween(150, easing = LineIn))) {
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalPalette.current.muted,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/**
 * [draft] with the chosen [quick] reply at its cursor, as the editor puts an
 * idea ([withIdea], [insertIdea]): "La idea se inserta en el cursor; nunca
 * reemplaza lo que ya está escrito" (answer 15), a space where the
 * neighbouring character is not one (answer 4), the cursor just after it.
 * With no limit: the conversation never cuts text, and its count line flags
 * a message too long.
 */
internal fun withQuickMessage(draft: TextFieldValue, quick: String): TextFieldValue = draft.withIdea(quick, max = Int.MAX_VALUE)

/** Where [quick] starts once [withQuickMessage] puts it in [draft]: where its copy flies. */
internal fun quickMessageOffset(draft: TextFieldValue, quick: String): Int = ideaOffset(draft, quick)
