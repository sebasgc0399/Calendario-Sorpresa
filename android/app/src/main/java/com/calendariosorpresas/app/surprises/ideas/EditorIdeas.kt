package com.calendariosorpresas.app.surprises.ideas

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.theme.LocalPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/*
 * The builder's ideas in a day's editor (AI points 1 and 3): the day's lines
 * of its type, prepared in the background by Opus, and «Otras ideas», which
 * Sonnet writes live. A chosen idea goes into the field at its cursor. When
 * the AI is not there (the functions or their rules not deployed), the list
 * does not show; when it fails or the cap is hit, there are no suggestions
 * and the person writes their own (L20).
 */

/** The field's placeholder while an idea line is on the paper or being written (board Armar-Ideas). */
const val IDEAS_PLACEHOLDER = "Escribe aquí, o toca una idea."

/** The field's placeholder while the list shows no idea line: there is none to tap (answer 101). */
const val IDEAS_PLACEHOLDER_NONE = "Escribe aquí."

/** How long a preparation's ideas may take to show in the document after the call returned. */
private const val PREPARED_GRACE_MS = 3_000L

/** The line under the editor after «Otras ideas»: [text], the cap's when [isCap]. */
data class IdeasLine(val text: String, val isCap: Boolean)

private fun nowMs(): Long = SystemClock.elapsedRealtime()

/**
 * The ideas of one day's editor, for surprises of [type]. [holdsSurprise]
 * when the day was opened already holding one: the server prepares no ideas
 * for a filled day, so none is asked for and «Escribiendo…» never shows.
 * [clock] (elapsed milliseconds) and [callOtherIdeas] are the device's clock
 * and the otherIdeas function, replaced in the JVM tests.
 */
@Stable
class EditorIdeasState internal constructor(
    private val calendarId: String,
    private val dayId: String,
    val type: SurpriseType,
    private val holdsSurprise: Boolean = false,
    private val clock: () -> Long = ::nowMs,
    private val callOtherIdeas: suspend () -> Int = { requestOtherIdeas(calendarId, dayId, type) },
) {
    internal var ideas by mutableStateOf<DayIdeas?>(null)
    internal var available by mutableStateOf(true)
    internal var preparing by mutableStateOf(false)
    internal var request by mutableStateOf<IdeasRequest?>(null)
    internal var phase by mutableIntStateOf(0)
    internal var erase by mutableStateOf(false)
    internal var flying by mutableStateOf(false)

    /** Whether a chosen idea is on its way into the field: it is not in the text until it lands. */
    val isFlying: Boolean get() = flying

    /** The line under the editor (an error or the cap); it stays until the person's next action. */
    var line by mutableStateOf<IdeasLine?>(null)
        private set

    /** The lines the list shows: a running request's new ones, otherwise the stored ones. */
    internal val lines: List<String>
        get() = request?.takeIf { it.isRunning }?.arrived ?: ideas?.linesFor(type).orEmpty()

    internal val writing: Boolean get() = preparing || request?.isRunning == true

    /** Whether the list shows: the day's ideas can be read and the AI answers. */
    val visible: Boolean get() = available && ideas != null

    /**
     * Whether the list knows its rows: the day's ideas were read, or the AI is
     * not there and nothing will show. Until then the form under the list
     * waits ([rememberIdeasSettled]), so the list does not push it down.
     */
    val settled: Boolean get() = ideas != null || !available

    /**
     * The field's placeholder while the list shows: [IDEAS_PLACEHOLDER] once an
     * idea line is on the paper or being written, [IDEAS_PLACEHOLDER_NONE] before
     * (answer 101); none while an idea flies.
     */
    val placeholder: String?
        get() = when {
            !visible || flying -> null
            lines.isNotEmpty() || writing -> IDEAS_PLACEHOLDER
            else -> IDEAS_PLACEHOLDER_NONE
        }

    /** The person's next action (a tap, an edit, «Guardar») takes the line away (answer 6). */
    fun clearLine() {
        line = null
    }

    internal fun onIdeas(next: DayIdeas) {
        ideas = next
        update { it.onLines(next.linesFor(type), clock()) }
    }

    internal fun update(step: (IdeasRequest) -> IdeasRequest) {
        val current = request ?: return
        val next = step(current)
        request = next
        val outcome = next.outcome
        if (current.isRunning && outcome != null) {
            line = ideasLineText(outcome)?.let { IdeasLine(it, isCap = outcome == RequestOutcome.Cap) }
        }
    }

    /**
     * «Otras ideas»: erases the lines and asks Sonnet for new ones, which arrive
     * through the day's document. A cap already reached today shows its line
     * at once, with no eraser and no request (C1).
     */
    internal fun startOtherIdeas(scope: CoroutineScope) {
        clearLine()
        val today = LocalDate.now()
        if (OtherIdeasCap.isReached(today)) {
            line = IdeasLine(CAP_LINE, isCap = true)
            return
        }
        if (writing) return
        val baseline = lines
        val seq = ++requestSeq
        request = IdeasRequest.start(baseline, clock())
        erase = baseline.isNotEmpty()
        phase++
        scope.launch {
            // The server may answer long after the 8 s wait gave up; a newer
            // request is not this call's to end or to count.
            try {
                val count = callOtherIdeas()
                if (seq == requestSeq) update { it.onCallReturned(count, clock()) }
            } catch (e: IdeasCallFailed) {
                if (e.failure == IdeasFailure.MISSING) {
                    // No AI here: the list goes, with no line blaming the connection.
                    available = false
                    if (seq == requestSeq) request = null
                    return@launch
                }
                if (seq != requestSeq) return@launch
                if (e.failure == IdeasFailure.CAP) OtherIdeasCap.reached(today)
                update { it.onCallFailed(e.failure) }
            }
        }
    }

    /** Which «Otras ideas» request is the newest; a call answers only its own. */
    private var requestSeq = 0

    /**
     * Point 1 for this day: asks the server to prepare it (then the month, in
     * the background). With no line of [type] stored yet, the pencil waits on
     * the first row and writes the lines as they come. A day that already
     * holds a surprise asks nothing: the server skips filled days.
     */
    internal suspend fun prepare() {
        if (holdsSurprise) return
        val call = IdeasPreparer.prepareDay(calendarId, dayId) ?: return
        snapshotFlow { ideas != null || !available }.first { it }
        if (!available) return
        val waits = lines.isEmpty() && call.isActive
        if (waits) {
            preparing = true
            erase = false
            phase++
        }
        try {
            val result = call.await()
            if (waits && dayId in result.prepared) {
                withTimeoutOrNull(PREPARED_GRACE_MS) { snapshotFlow { lines.isNotEmpty() }.first { it } }
            }
        } catch (e: IdeasCallFailed) {
            if (e.failure == IdeasFailure.MISSING) available = false
        } finally {
            preparing = false
        }
    }
}

/**
 * The ideas of [dayId]'s editor in [calendarId] for a surprise of [type]: it
 * listens to the day's stored ideas, asks for the day to be prepared unless
 * it was opened already [holdsSurprise], and runs «Otras ideas»' wait.
 */
@Composable
fun rememberEditorIdeas(calendarId: String, dayId: String, type: SurpriseType, holdsSurprise: Boolean): EditorIdeasState {
    val state = remember(calendarId, dayId, type) { EditorIdeasState(calendarId, dayId, type, holdsSurprise) }
    LaunchedEffect(state) {
        try {
            dayIdeas(calendarId, dayId).collect { state.onIdeas(it) }
        } catch (e: IdeasCallFailed) {
            // Denied while the rules for ideas are not deployed: no list. Any
            // other failure keeps the lines already read, which can still be chosen.
            if (e.failure == IdeasFailure.MISSING) state.available = false
        }
    }
    LaunchedEffect(state) { state.prepare() }
    // «Otras ideas» waits 8 s for an idea, from the request and again from each arrival (answer 16).
    val deadline = state.request?.takeIf { it.isRunning }?.deadlineMs
    LaunchedEffect(state, deadline) {
        if (deadline == null) return@LaunchedEffect
        delay((deadline - nowMs()).coerceAtLeast(0))
        state.update { it.onTick(nowMs()) }
    }
    return state
}

/** How long the form under the ideas list waits for the day's ideas before it shows anyway. */
internal const val IDEAS_WAIT_MS = 500L

/**
 * Whether the form under [state]'s list shows: once the list knows its rows
 * ([EditorIdeasState.settled]), or after [IDEAS_WAIT_MS] at the latest. The
 * list then arrives with the fields instead of pushing them down, which moved
 * «Guardar» 64 dp in one frame (window 2, X1). It stays true once true.
 */
@Composable
fun rememberIdeasSettled(state: EditorIdeasState): Boolean {
    var waited by remember(state) { mutableStateOf(false) }
    LaunchedEffect(state) {
        delay(IDEAS_WAIT_MS)
        waited = true
    }
    return state.settled || waited
}

/**
 * Takes [state]'s line away on a committed tap inside this element (answer
 * 6, L17 #6): a finger that goes down and comes up without moving past the
 * touch slop. It only watches, before the controls inside see the touch, so
 * their own taps work as before; a scroll leaves the line.
 */
fun Modifier.clearsIdeasLineOnTap(state: EditorIdeasState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var moved = false
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
            if (!change.pressed) {
                if (!moved) state.clearLine()
                break
            }
        }
    }
}

/** Where [idea] would go in [field]: at its cursor, after the space added before it (answer 4). */
fun ideaOffset(field: TextFieldValue, idea: String): Int =
    insertIdea(field.text, field.selection.start, field.selection.end, idea, Int.MAX_VALUE).cursor - idea.length

/** [field] with [idea] inserted at its cursor, never replacing anything ([insertIdea]), within [max] characters. */
fun TextFieldValue.withIdea(idea: String, max: Int): TextFieldValue {
    val inserted = insertIdea(text, selection.start, selection.end, idea, max)
    return TextFieldValue(inserted.text, TextRange(inserted.cursor))
}

/**
 * The editor's ideas list (boards Armar-Mensaje and Armar-Ideas), above the
 * fields. A chosen idea flies into [field] (laid out through [target]) and
 * [onField] gets the field with it at the cursor, within [max] characters.
 * Nothing shows while the AI is not there.
 */
@Composable
fun EditorIdeasList(
    state: EditorIdeasState,
    field: TextFieldValue,
    target: IdeaTarget,
    enabled: Boolean,
    max: Int,
    onField: (TextFieldValue) -> Unit,
) {
    if (!state.visible) return
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(field)
    PencilIdeasList(
        heading = ideasHeading(state.type),
        headingSpoken = ideasHeadingSpoken(state.type),
        lines = state.lines,
        writing = state.writing,
        phase = state.phase,
        erase = state.erase,
        enabled = enabled,
        onOtherIdeas = { state.startOtherIdeas(scope) },
        target = target,
        insertionOffset = { idea -> ideaOffset(current, idea) },
        onChosen = { idea ->
            state.clearLine()
            onField(current.withIdea(idea, max))
        },
        onFlying = { state.flying = it },
        // The chosen idea's copy flies over the fields below.
        modifier = Modifier.zIndex(1f),
    )
}

/** What leaves: ACC. What arrives: DEC (otras-ideas SPEC, Conventions). */
private val LineOut = CubicBezierEasing(0.3f, 0f, 1f, 1f)
private val LineIn = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * The line after «Otras ideas» (board Armar-Ideas), 8 dp under the ideas list
 * it is about (F5): how many ideas came, in the error's color, or the daily
 * cap, in muted pencil. It fades in over 150 ms and out over 150 ms.
 */
@Composable
fun EditorIdeasLine(state: EditorIdeasState) {
    var shown by remember { mutableStateOf<IdeasLine?>(null) }
    state.line?.let { shown = it }
    AnimatedVisibility(
        visible = state.line != null,
        enter = fadeIn(tween(150, easing = LineIn)),
        exit = fadeOut(tween(150, easing = LineOut)),
    ) {
        val line = shown ?: return@AnimatedVisibility
        if (line.isCap) {
            CapLine(line.text, Modifier.padding(top = Spacing.ControlToStatus))
        } else {
            EditorStatus(line.text, failed = true, placement = StatusPlacement.UNDER_CONTROL)
        }
    }
}

/** The cap's line: a pencil dash, then the text in the muted role. */
@Composable
private fun CapLine(text: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            painter = painterResource(R.drawable.ideas_cap_dash),
            contentDescription = null,
            tint = lerp(palette.muted, MaterialTheme.colorScheme.onSurface, 0.15f),
            modifier = Modifier.size(22.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    }
}
