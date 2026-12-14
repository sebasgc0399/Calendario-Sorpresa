package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.account.PaperDialog
import com.calendariosorpresas.app.surprises.ideas.EditorIdeasLine
import com.calendariosorpresas.app.surprises.ideas.EditorIdeasList
import com.calendariosorpresas.app.surprises.ideas.IdeaTarget
import com.calendariosorpresas.app.surprises.ideas.clearsIdeasLineOnTap
import com.calendariosorpresas.app.surprises.ideas.rememberEditorIdeas
import com.calendariosorpresas.app.surprises.ideas.rememberIdeasSettled
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TITLE_MAX = 80
private const val BODY_MAX = 2000

private val seenFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale.forLanguageTag("es"))

internal sealed interface BuilderState {
    data object Loading : BuilderState
    data object Error : BuilderState

    /** No type yet: the roulette, or the picker on a special day. */
    data object Empty : BuilderState

    /** A day without content that can no longer be filled: see [isClosedForFilling]; [mark] once the server judged it. */
    data class EmptyForGood(val mark: EmptyMark?) : BuilderState
    /** A drawn surprise; [closed] once its day can no longer be changed ([isClosedForFilling]). */
    data class Typed(val surprise: Surprise, val seen: SeenState, val closed: Boolean = false) : BuilderState
}

/**
 * What the builder's day makes of its read ([DayContent]) at [now]: a filled
 * surprise as sent, closed only while unseen once its day can't be changed;
 * an unfilled day empty for good once closed ([isClosedForFilling], the
 * server's mark winning over a phone clock running late), else the roulette
 * (no type) or the editor. The rules always let the builder read, so a denial
 * is a failure, as is a day missing the empty mark it needs
 * ([DayContent.markUnread]).
 */
internal fun builderState(content: DayContent, unlockAt: Instant, now: Instant): BuilderState {
    if (content.markUnread) return BuilderState.Error
    val mark = content.mark
    val closed = isClosedForFilling(unlockAt, now, mark != null)
    return when (val result = content.surprise) {
        is SurpriseResult.Ready -> when {
            result.surprise.isFilled -> BuilderState.Typed(result.surprise, content.seen, closed = !content.seen.isSeen && closed)
            closed -> BuilderState.EmptyForGood(mark)
            result.surprise.type == null -> BuilderState.Empty
            // Drawn, not filled, and still open: the editor.
            else -> BuilderState.Typed(result.surprise, content.seen)
        }
        SurpriseResult.Empty -> if (closed) BuilderState.EmptyForGood(mark) else BuilderState.Empty
        SurpriseResult.Locked -> BuilderState.Error
    }
}

/**
 * Whether the builder's day keeps its read for the next visit: only a day
 * that can no longer change ([showsEditor] false, or empty for good) and
 * that nothing on this phone [changed] (a draw, a redemption). An editable
 * day's next visit reads it afresh, so the editor never starts from a
 * surprise older than the last save.
 */
internal fun builderKeepsRead(state: BuilderState, changed: Boolean): Boolean = !changed && when (state) {
    is BuilderState.EmptyForGood -> true
    is BuilderState.Typed -> !showsEditor(state.seen.isSeen, state.closed)
    else -> false
}

private enum class SaveStatus { Idle, Saving, Saved, Failed }

/**
 * What the builder sees in a day: the draw, the editor, and whether it was
 * seen. Once seen, or once its midnight has passed, the surprise is final
 * (`firestore.rules` refuses any change but redeeming a seen voucher), so the
 * editor gives way to the surprise as it was sent ([showsEditor]), with the
 * voucher's redemption or the challenge's proof.
 *
 * The day's header is the shared [DayHeader], above this view: the roulette's
 * winner flies into its glyph [header] slot, and [onHeader] tells it the saved
 * type ([builderHeader]).
 *
 * The day comes from its shared read ([DayReadCache]: started at the cell's
 * touch-down; the surprise, the empty mark and the seen mark read together).
 * Once the builder changes the day here, the read no longer replaces what
 * they see, and a day that can still change is read afresh next time
 * ([builderKeepsRead]). The read's wait is the [contentSlot]'s
 * ([DayContentSlot]): its skeleton, and its error row with «Reintentar». A
 * day left empty for good centres its sheet ([EmptyDay]) in the [stateHeight]
 * under the header, as the recipient's does.
 */
@Composable
internal fun BuilderDay(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    unlockAt: Instant,
    isSpecialDay: Boolean,
    header: DayHeaderSlot,
    contentSlot: DaySlot = DaySlot(),
    stateHeight: Dp = 0.dp,
    onHeader: (BuilderHeader) -> Unit,
) {
    val key = DayReadKey(calendarId, dayId, isBuilder = true)
    val read = remember(key) { DayReadCache.reads.open(key) }
    val readState = read.state
    // The clock is read once per read, as the day was read once before.
    val fromRead = remember(readState) {
        when (readState) {
            DayReadState.Waiting -> BuilderState.Loading
            DayReadState.Failed -> BuilderState.Error
            is DayReadState.Ready -> builderState(readState.value, unlockAt, Instant.now())
        }
    }
    // The builder's own change on this phone: a draw, a redemption.
    var changed by remember(key) { mutableStateOf<BuilderState?>(null) }
    val state = changed ?: fromRead
    val kept by rememberUpdatedState(builderKeepsRead(state, changed != null))
    DisposableEffect(key) {
        onDispose { if (!kept) DayReadCache.reads.forget(key) }
    }

    val save: suspend (SurpriseType) -> SurpriseType = { type ->
        saveSurpriseType(calendarId, dayId, dayNumber, unlockAt, type)
    }
    // A day that was just drawn cannot have been seen yet.
    val onTyped: (SurpriseType) -> Unit = { type ->
        changed = BuilderState.Typed(Surprise(type, "", ""), SeenState.Loaded(null))
    }
    // The roulette's saved type, once its winner has flown into the header (R5d).
    var flownIn by remember(calendarId, dayId) { mutableStateOf<SurpriseType?>(null) }
    // The header fills only with a saved type: once the day is read, and in the
    // frame the roulette's winner lands in its slot, with no gap after the flight.
    val shownHeader = builderHeader(state, flownIn)
    LaunchedEffect(shownHeader) { shownHeader?.let(onHeader) }
    val onFilled: (SurpriseType) -> Unit = { type ->
        flownIn = type
        onHeader(BuilderHeader(type, fillable = true))
    }

    val phase = when (state) {
        BuilderState.Loading -> SlotPhase.WAITING
        // A read the rules refused is a failure too, which «Reintentar» reads again.
        BuilderState.Error -> SlotPhase.FAILED
        else -> SlotPhase.READY
    }
    DayContentSlot(
        phase = phase,
        slot = contentSlot,
        error = "No se pudo abrir el día. Inténtalo de nuevo.",
        onRetry = read::restart,
    ) {
        when (val current = state) {
            // The slot shows its skeleton or its error row.
            BuilderState.Loading, BuilderState.Error -> Unit
            is BuilderState.EmptyForGood -> EmptyDay(
                unlockAt = unlockAt,
                mark = current.mark,
                headline = "Este día quedó vacío: pasó su medianoche sin sorpresa y ya no se puede armar.",
                isBuilder = true,
                room = stateHeight,
            )
            BuilderState.Empty, is BuilderState.Typed -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when {
                    current is BuilderState.Typed -> TypedDay(calendarId, dayId, unlockAt, current) { changed = it }
                    isSpecialDay -> TypePicker(dayNumber, save, onTyped)
                    else -> Roulette(save, header, onFilled = onFilled, onLanded = onTyped, room = stateHeight)
                }
            }
        }
    }
}

/**
 * A day with its type: its seen mark on top (board Armar-Visto), then the
 * editor or the final surprise, and the conversation once seen.
 */
@Composable
private fun TypedDay(
    calendarId: String,
    dayId: String,
    unlockAt: Instant,
    current: BuilderState.Typed,
    onState: (BuilderState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val seen = current.seen.isSeen
        SeenStatus(current.seen)
        // When the mark cannot be read before midnight, the editor stays: the rules still refuse a change after seen.
        if (showsEditor(seen, current.closed)) {
            SurpriseEditor(calendarId, dayId, unlockAt, current.surprise)
        } else {
            SeenSurprise(
                calendarId = calendarId,
                dayId = dayId,
                unlockAt = unlockAt,
                surprise = current.surprise,
                seen = seen,
                onRedeemed = { at ->
                    onState(current.copy(surprise = current.surprise.copy(redeemedAt = at)))
                },
            )
        }
        // The conversation opens with the seen mark (firestore.rules), so only a seen day has one.
        if (seen) {
            DashedRule()
            DayConversation(calendarId, dayId, unlockAt, isRecipient = false)
        }
    }
}

/**
 * What the builder's day tells the shared header ([dayTypeLine]): nothing
 * while it loads or failed (the header keeps the type known before), no line
 * once it is empty for good, and else its saved type: the stored one, or the
 * roulette's winner once its save confirmed ([flownIn]).
 */
private fun builderHeader(state: BuilderState, flownIn: SurpriseType?): BuilderHeader? = when (state) {
    BuilderState.Loading, BuilderState.Error -> null
    is BuilderState.EmptyForGood -> BuilderHeader(type = null, fillable = false)
    BuilderState.Empty -> BuilderHeader(flownIn, fillable = true)
    is BuilderState.Typed -> BuilderHeader(state.surprise.type ?: flownIn, fillable = true)
}

/**
 * Whether a day without content can no longer be filled: the server marked it
 * empty ([isEmpty], emptyAt), or its midnight ([unlockAt]) has passed on the
 * phone's clock. `firestore.rules` refuse a fill from that midnight on
 * (mayFillDay), so the builder reads the day closed instead of an editor whose
 * saves would fail. The server's mark wins over a phone clock running late.
 */
internal fun isClosedForFilling(unlockAt: Instant, now: Instant, isEmpty: Boolean): Boolean =
    isEmpty || hasPassed(unlockAt, now)

/**
 * Whether a drawn surprise opens in the editor: only while the recipient has not
 * [seen] it and its day is not [closed] ([isClosedForFilling]). From either on,
 * `firestore.rules` refuse any change but a seen voucher's redemption, so it
 * shows as it was sent instead of in an editor whose saves would fail.
 */
internal fun showsEditor(seen: Boolean, closed: Boolean): Boolean = !seen && !closed

/**
 * Whether a surprise of [type] can be saved: a written one needs its text
 * ([body]), a photo, video or audio does not; a voucher or a challenge also
 * needs its date ([hasDeadline]).
 */
internal fun canSaveSurprise(type: SurpriseType, body: String, hasDeadline: Boolean): Boolean =
    (type.hasMedia || body.isNotBlank()) && (type.deadlineField == null || hasDeadline)

/**
 * The line under «Guardar» (board Armar-Mensaje): why «Guardar» waits, one
 * thing at a time in the form's order (a message's text; a voucher's or a
 * challenge's text, then its date, [hasDeadline]), or, while what the day holds
 * as stored ([stored]) still shows nothing, what happens if day [dayNumber]
 * arrives so. The voucher and challenge wording is the user's («Sí, hazlo con
 * esas frases»). The board's «…y te suma una X» is left out: a grace month costs
 * no X, and the phone cannot know it beforehand (the user: «Sí, déjala así»).
 */
internal fun saveHint(type: SurpriseType, body: String, hasDeadline: Boolean, dayNumber: Int?, stored: Boolean): String? = when {
    type == SurpriseType.MESSAGE && body.isBlank() -> "Sin mensaje no se puede guardar."
    type == SurpriseType.VOUCHER && body.isBlank() -> "Sin decir para qué es el vale no se puede guardar."
    type == SurpriseType.VOUCHER && !hasDeadline -> "Sin fecha de vencimiento no se puede guardar."
    type == SurpriseType.CHALLENGE && body.isBlank() -> "Sin decir cuál es el reto no se puede guardar."
    type == SurpriseType.CHALLENGE && !hasDeadline -> "Sin plazo no se puede guardar."
    !stored && dayNumber != null -> "Si el $dayNumber llega sin sorpresa, el día queda vacío."
    else -> null
}

/** The special day's line over the types (board Armar-Especial), with the day's number. */
internal fun specialDayPrompt(dayNumber: Int): String = "El $dayNumber es un día especial: tú eliges el tipo de sorpresa."

/** Whether the recipient has seen the day, as the builder reads it; [zone] writes the moment. */
internal fun seenLine(open: DayOpen?, zone: ZoneId): String = when {
    open == null -> "Todavía no lo ha visto."
    open.seenAt == null -> "Ya lo vio."
    else -> "Lo vio el ${seenFormat.format(open.seenAt.atZone(zone))}."
}

/**
 * The album's fill bar (board Armar-Fotos): one slot per photo allowed
 * ([max]), 1 for each of the [count] photos, and the next one filled to the
 * [uploading] photo's progress while it goes up.
 */
internal fun photoSlotFills(count: Int, max: Int, uploading: Float?): List<Float> = List(max) { slot ->
    when {
        slot < count -> 1f
        slot == count && uploading != null -> uploading.coerceIn(0f, 1f)
        else -> 0f
    }
}

/**
 * The [batch]'s photo going up, for its slot in the grid (number, total):
 * only while it is prepared or uploaded, so a removal, busy too, shows
 * neither the slot nor the reminder that comes with it.
 */
internal fun photoUploadSlot(batch: Pair<Int, Int>?, work: MediaWork): PhotoUpload? = batch?.let { (number, total) ->
    when (work) {
        is MediaWork.Preparing -> PhotoUpload(number, total, progress = null)
        is MediaWork.Uploading -> PhotoUpload(number, total, work.progress)
        else -> null
    }
}

/**
 * A final surprise: what was sent, plus the voucher's redemption or the
 * challenge's proof. Not yet [seen] (its midnight passed first), the voucher
 * cannot be redeemed yet: the rules redeem only a seen one. Whether it was
 * seen is [SeenStatus]'s, above it.
 */
@Composable
private fun SeenSurprise(
    calendarId: String,
    dayId: String,
    unlockAt: Instant,
    surprise: Surprise,
    seen: Boolean,
    onRedeemed: (Instant) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SurpriseContent(surprise, showsType = false, dayNumber = dayId.toIntOrNull())
        // The phone's clock only hides the button: the rules refuse an expired voucher, or one
        // whose month has ended (answer 61), on the server clock.
        val now = Instant.now()
        if (seen && surprise.type == SurpriseType.VOUCHER && surprise.redeemedAt == null) {
            if (canRedeem(unlockAt, surprise.expiresAt, now)) {
                RedeemVoucherButton(calendarId, dayId, onRedeemed)
            } else if (!hasPassed(surprise.expiresAt, now)) {
                Text(
                    "Este mes ya se cerró: el vale ya no se puede canjear.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalPalette.current.muted,
                )
            }
        }
        if (surprise.type == SurpriseType.CHALLENGE) {
            DashedRule()
            ProofView(calendarId, dayId, surprise.dueAt)
        }
    }
}

/**
 * On a special day the builder picks the type by hand instead of spinning
 * (board Armar-Especial): the six types as cards, three to a row.
 */
@Composable
private fun TypePicker(
    dayNumber: Int,
    save: suspend (SurpriseType) -> SurpriseType,
    onPicked: (SurpriseType) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<SurpriseType?>(null) }
    var status by remember { mutableStateOf(SaveStatus.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = specialDayPrompt(dayNumber),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SurpriseType.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { type ->
                        TypeCard(type, selected = selected == type, modifier = Modifier.weight(1f)) { selected = type }
                    }
                }
            }
        }
        // «Elegir» and, 8 dp under it, the line when the save fails (F5).
        Column {
            EditorPrimaryButton("Elegir", enabled = selected != null, busy = status == SaveStatus.Saving) {
                val type = selected ?: return@EditorPrimaryButton
                status = SaveStatus.Saving
                scope.launch {
                    try {
                        onPicked(save(type))
                    } catch (e: FirebaseFirestoreException) {
                        Log.w("TypePicker", "Could not save the type", e)
                        status = SaveStatus.Failed
                    }
                }
            }
            if (status == SaveStatus.Failed) {
                EditorStatus("No se pudo guardar. Revisa tu conexión.", failed = true, placement = StatusPlacement.UNDER_CONTROL)
            }
        }
    }
}

/** One type of the special day's picker: its glyph and name, with a radio dot; chosen, in the primary. */
@Composable
private fun TypeCard(type: SurpriseType, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(6.dp)
    val paper = palette.almanac.notebook
    val tint = if (selected) scheme.primary else scheme.onSurface
    Box(
        modifier = modifier
            .height(84.dp)
            .clip(shape)
            .background(if (selected) lerp(paper, scheme.primary, 0.06f) else paper)
            .border(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else palette.muted.copy(alpha = 0.45f), shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Canvas(Modifier.padding(8.dp).size(12.dp)) {
            val ring = 1.5.dp.toPx()
            drawCircle(if (selected) scheme.primary else palette.muted, radius = (size.minDimension - ring) / 2, style = Stroke(ring))
            if (selected) drawCircle(scheme.primary, radius = 3.dp.toPx())
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(painterResource(type.glyph), contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            Text(type.label, style = MaterialTheme.typography.labelLarge, color = tint)
        }
    }
}

/**
 * The builder fills the surprise: the photos, or the file of a video or an
 * audio, and the text, which is optional beside a file. A voucher needs its
 * expiry date and a challenge its deadline ("depende del creador").
 */
@Composable
private fun SurpriseEditor(calendarId: String, dayId: String, unlockAt: Instant, surprise: Surprise) {
    val type = surprise.type ?: return
    val scope = rememberCoroutineScope()
    var title by rememberSaveable(calendarId, dayId) { mutableStateOf(surprise.title) }
    // The text with its cursor, where a chosen idea goes (answer 15); it starts at the end.
    var bodyField by rememberSaveable(calendarId, dayId, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(surprise.body, TextRange(surprise.body.length)))
    }
    val body = bodyField.text
    // Whether the day held its surprise when it opened: the server prepares no ideas for a filled day.
    val ideas = rememberEditorIdeas(calendarId, dayId, type, holdsSurprise = surprise.isFilled)
    val ideaTarget = remember(calendarId, dayId) { IdeaTarget() }
    var media by remember(calendarId, dayId) { mutableStateOf(surprise.media) }
    var photos by remember(calendarId, dayId) { mutableStateOf(surprise.photos) }
    // Epoch milliseconds, so it survives a rotation.
    var deadline by rememberSaveable(calendarId, dayId) { mutableStateOf((surprise.expiresAt ?: surprise.dueAt)?.toEpochMilli()) }
    var status by remember { mutableStateOf(SaveStatus.Idle) }
    val deadlineField = type.deadlineField
    // What the day holds as stored: files are saved as they upload, the text on «Guardar».
    var savedBody by rememberSaveable(calendarId, dayId) { mutableStateOf(surprise.body) }
    val stored = surprise.copy(body = savedBody, media = media, photos = photos).isFilled

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Sorpresa: ${type.label}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        // A tap on the editor's controls takes the ideas' line away (answer 6), as do the fields below.
        when (val kind = type.mediaKind) {
            MediaKind.PHOTO -> Box(Modifier.clearsIdeasLineOnTap(ideas)) {
                PhotoAlbumEditor(calendarId, dayId, photos, onChanged = { photos = it })
            }
            null -> Unit
            else -> Box(Modifier.clearsIdeasLineOnTap(ideas)) {
                SurpriseMediaEditor(calendarId, dayId, kind, media, onUploaded = { media = it })
            }
        }
        // The ideas list and the form under it wait for the day's ideas, 500 ms at most, then
        // fade in together, so the list never pushes the fields down (window 2, X1).
        val formShows = rememberIdeasSettled(ideas)
        val formAlpha by animateFloatAsState(if (formShows) 1f else 0f, tween(150), label = "editor-form")
        // Ideas read after that wait (a slow first read) grow the list over 200 ms, so the fields
        // slide down instead of jumping (UX's condition on X1). Only for that growth: the size
        // animation clips, and a chosen idea's copy must fly out of the list over the fields.
        val arrivesLate = formShows && !ideas.settled
        var growing by remember(calendarId, dayId) { mutableStateOf(false) }
        LaunchedEffect(arrivesLate) { if (arrivesLate) growing = true }
        Column(Modifier.graphicsLayer { alpha = formAlpha }) {
            // The AI's ideas for the day and its type (the written message's are its quick
            // messages): a tapped one goes into the text at the cursor; the builder still saves it.
            // Under the list, 8 dp apart, how many «Otras ideas» brought or the daily cap (board
            // Armar-Ideas, F5): the line sits under the control it is about. Nothing shows while the
            // AI is not there; on top, so the chosen idea's copy flies over the fields below. The
            // list brings its own 16 dp gap to the fields, so without it the title sits on top.
            Column(
                Modifier
                    .zIndex(1f)
                    .then(
                        if (arrivesLate || growing) {
                            Modifier.animateContentSize(tween(200)) { _, _ -> growing = false }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (ideas.visible) {
                    EditorIdeasList(
                        state = ideas,
                        field = bodyField,
                        target = ideaTarget,
                        enabled = status != SaveStatus.Saving,
                        max = BODY_MAX,
                        onField = {
                            bodyField = it
                            status = SaveStatus.Idle
                        },
                    )
                    EditorIdeasLine(ideas)
                    Spacer(Modifier.height(16.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                NotebookField(
                    value = title,
                    onValueChange = {
                        title = it.take(TITLE_MAX)
                        status = SaveStatus.Idle
                        ideas.clearLine()
                    },
                    label = "Título (opcional)",
                    modifier = Modifier.onFocusChanged { if (it.isFocused) ideas.clearLine() },
                )
                NotebookField(
                    value = bodyField,
                    onValueChange = { next ->
                        // A moved cursor is not an edit: only a changed text unsaves the day.
                        // Either one is the person's next action, which takes the ideas' line away.
                        if (next.text != bodyField.text) status = SaveStatus.Idle
                        if (next.text != bodyField.text || next.selection != bodyField.selection) ideas.clearLine()
                        bodyField = if (next.text.length > BODY_MAX) next.copy(text = next.text.take(BODY_MAX)) else next
                    },
                    placeholder = ideas.placeholder,
                    onTextLayout = ideaTarget::onTextLayout,
                    onTextPositioned = ideaTarget::onTextPositioned,
                    label = when {
                        type == SurpriseType.VOUCHER -> "¿Para qué es el vale?"
                        type == SurpriseType.CHALLENGE -> "¿Cuál es el reto?"
                        type.hasMedia -> "Unas palabras (opcional)"
                        else -> "Tu mensaje"
                    },
                    ruled = true,
                    minLines = 4,
                )
                if (deadlineField != null) {
                    val isVoucher = type == SurpriseType.VOUCHER
                    Box(Modifier.clearsIdeasLineOnTap(ideas)) {
                        DeadlineField(
                            prompt = if (isVoucher) "¿Hasta cuándo vale? Elige su fecha de vencimiento." else "¿Hasta cuándo tiene para cumplirlo?",
                            title = if (isVoucher) "¿Hasta cuándo vale?" else "¿Hasta cuándo tiene para cumplirlo?",
                            chosen = { date -> if (isVoucher) "Vale hasta el $date." else "Plazo: hasta el $date." },
                            deadline = deadline?.let(Instant::ofEpochMilli),
                            firstDay = unlockAt.atZone(ZoneId.systemDefault()).toLocalDate(),
                            enabled = status != SaveStatus.Saving,
                            onPicked = {
                                deadline = it.toEpochMilli()
                                status = SaveStatus.Idle
                            },
                        )
                    }
                }
                // «Guardar» and, 8 dp under it, how the save went or what it still needs (F5).
                Column {
                    EditorPrimaryButton(
                        text = "Guardar",
                        enabled = canSaveSurprise(type, body, hasDeadline = deadline != null),
                        busy = status == SaveStatus.Saving,
                    ) {
                        ideas.clearLine()
                        // An idea still flying is not in the text yet: saving now would leave it out.
                        if (ideas.isFlying) return@EditorPrimaryButton
                        status = SaveStatus.Saving
                        val dated = deadlineField?.let { field -> deadline?.let { field to Instant.ofEpochMilli(it) } }
                        scope.launch {
                            status = try {
                                saveSurpriseText(calendarId, dayId, title.trim(), body.trim(), dated)
                                savedBody = body.trim()
                                SaveStatus.Saved
                            } catch (e: FirebaseFirestoreException) {
                                Log.w("SurpriseEditor", "Could not save surprise $dayId", e)
                                SaveStatus.Failed
                            }
                        }
                    }
                    when (status) {
                        SaveStatus.Saved -> EditorStatus("Guardado.", failed = false, placement = StatusPlacement.UNDER_CONTROL)
                        SaveStatus.Failed -> EditorStatus(
                            "No se pudo guardar. Inténtalo de nuevo.",
                            failed = true,
                            placement = StatusPlacement.UNDER_CONTROL,
                        )
                        SaveStatus.Idle, SaveStatus.Saving -> saveHint(type, body, hasDeadline = deadline != null, dayId.toIntOrNull(), stored)?.let { hint ->
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalPalette.current.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = Spacing.ControlToStatus),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The question a photo's ✕ asks before it takes the photo out (S5), and its confirming button. */
internal const val REMOVE_PHOTO_TITLE = "¿Quitar esta foto?"
internal const val REMOVE_PHOTO_CONFIRM = "Quitar"

/** The photo a tapped ✕ asks about: none while a change to the list is under way, which keeps the ✕ waiting. */
internal fun photoToConfirm(path: String, busy: Boolean): String? = path.takeUnless { busy }

/**
 * The photos of a photo surprise: the grid so far, each photo with its button
 * to take it out once «¿Quitar esta foto?» is confirmed, and the buttons to add more, up to
 * [MediaLimits.PHOTOS_MAX]. Several picked at once go up one by one; a failure
 * stops the rest and keeps the ones already added. Taking one out keeps the
 * others and the buttons waiting until the new list is back.
 */
@Composable
private fun PhotoAlbumEditor(
    calendarId: String,
    dayId: String,
    photos: List<String>,
    onChanged: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var work by remember(calendarId, dayId) { mutableStateOf<MediaWork>(MediaWork.Idle) }
    // Which photo of a batch is going up: (number, total).
    var batch by remember(calendarId, dayId) { mutableStateOf<Pair<Int, Int>?>(null) }
    // The list a change starts from, read when it is saved: the one the last save returned until the
    // next draw brings it. A ✕ lifted in the frame between a save and that draw would otherwise start
    // from the list before the save and write back a photo just taken out.
    val latest = remember(calendarId, dayId) { mutableStateOf(photos) }
    SideEffect { latest.value = photos }
    val room = MediaLimits.PHOTOS_MAX - photos.size
    // The photo whose ✕ was tapped, while «¿Quitar esta foto?» asks.
    var confirming by remember(calendarId, dayId) { mutableStateOf<String?>(null) }

    fun remove(path: String) {
        // One change to the list at a time: removeSurprisePhoto writes the whole list from `latest`,
        // so the other ✕ and the upload buttons wait until it is back. Read here as well, for a
        // confirmation that lands once another change has started.
        if (work.isBusy) return
        work = MediaWork.Removing
        scope.launch {
            work = try {
                // The new list is set before the builder is idle again, so the next change starts from it.
                latest.value = removeSurprisePhoto(calendarId, dayId, latest.value, path)
                onChanged(latest.value)
                MediaWork.Idle
            } catch (e: FirebaseFirestoreException) {
                Log.w("PhotoAlbumEditor", "Could not take a photo out of $dayId", e)
                MediaWork.Failed("No se pudo quitar la foto. Inténtalo de nuevo.")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (room <= 0) {
                Text(
                    text = "${MediaLimits.PHOTOS_MAX}",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 12.sp, lineHeight = 12.sp),
                    color = LocalPalette.current.muted,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            Text(
                text = when {
                    photos.isEmpty() -> "Sube de 1 a ${MediaLimits.PHOTOS_MAX} fotos: de tu galería o tomadas ahora."
                    room > 0 -> "Llevas ${photos.size} de ${MediaLimits.PHOTOS_MAX} fotos. Puedes agregar más o quitar alguna."
                    else -> "Ya tienes las ${MediaLimits.PHOTOS_MAX} fotos. Quita alguna para poner otra."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        PhotoFillBar(photoSlotFills(photos.size, MediaLimits.PHOTOS_MAX, (work as? MediaWork.Uploading)?.progress))
        // The grid of thumbnails (board Armar-Fotos): the batch's photo going up shows in the next
        // slot with its «Foto N de M» and progress, or under the grid when they don't fit the slot,
        // with «No cierres esta ventana…»; each photo has its own button to take it out.
        PhotoThumbnails(
            paths = photos,
            listName = "Las fotos de la sorpresa",
            description = "Una foto de tu sorpresa",
            upload = photoUploadSlot(batch, work),
            removeEnabled = !work.isBusy,
            max = MediaLimits.PHOTOS_MAX,
        ) { path ->
            // The ✕ asks first (S5); a tap that lands while a change is under way asks nothing.
            confirming = photoToConfirm(path, work.isBusy)
        }
        confirming?.let { path ->
            PaperDialog(
                title = REMOVE_PHOTO_TITLE,
                text = null,
                confirmText = REMOVE_PHOTO_CONFIRM,
                onConfirm = {
                    confirming = null
                    remove(path)
                },
                onDismissRequest = { confirming = null },
                destructive = true,
            )
        }
        // How it went, under the grid; while it works, the grid says it (PhotoThumbnails); a removal says nothing.
        when (val current = work) {
            MediaWork.Idle, is MediaWork.Preparing, is MediaWork.Uploading, MediaWork.Removing -> Unit
            MediaWork.Done -> EditorStatus("Fotos guardadas.", failed = false)
            is MediaWork.Failed -> EditorStatus(current.message, failed = true)
        }
        if (room > 0) {
            // The gallery and the camera side by side (board Armar-Fotos).
            MediaSources(
                kinds = setOf(MediaKind.PHOTO),
                enabled = !work.isBusy,
                videoMax = MediaLimits.VIDEO_MAX,
                maxPhotos = room,
                style = SourceStyle.Inline,
            ) { uris ->
                // A pick that comes back while a photo is being taken out would save a list still naming
                // it, and the removal's end would land in the middle of the upload: it is dropped.
                if (work.isBusy) return@MediaSources
                scope.launch {
                    val picked = uris.take(room)
                    for ((index, uri) in picked.withIndex()) {
                        batch = index + 1 to picked.size
                        prepareAndUpload(
                            context,
                            // The rules refuse a file over its size limit or a 16th photo.
                            storageDenied = "No se aceptó la foto. Prueba con otra.",
                            report = { work = it },
                            prepare = { onProgress -> prepareSurpriseMedia(context, MediaKind.PHOTO, uri, onProgress) },
                            upload = { file, onProgress ->
                                latest.value = uploadSurprisePhoto(calendarId, dayId, file, latest.value, onProgress)
                                onChanged(latest.value)
                            },
                        )
                        if (work is MediaWork.Failed) break
                    }
                    batch = null
                }
            }
        }
    }
}

/**
 * The file of a video or audio surprise: the one stored, and the buttons to
 * put another in its place (one file per day).
 */
@Composable
private fun SurpriseMediaEditor(
    calendarId: String,
    dayId: String,
    kind: MediaKind,
    current: SurpriseMedia?,
    onUploaded: (SurpriseMedia) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var work by remember(calendarId, dayId) { mutableStateOf<MediaWork>(MediaWork.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = mediaHint(kind, hasFile = current != null),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        current?.let { RemoteMedia(it, description = "El archivo de tu sorpresa") }
        MediaWorkStatus(work, doneText = "Archivo guardado.")
        // A video day draws its gallery and camera as the photo day does (no board draws the builder's
        // video day); the audio day keeps its recorder and file button (board Armar-Especial).
        MediaSources(kinds = setOf(kind), enabled = !work.isBusy, videoMax = MediaLimits.VIDEO_MAX, style = SourceStyle.Inline) { uris ->
            val uri = uris.first()
            scope.launch {
                prepareAndUpload(
                    context,
                    // The rules refuse a file of another type or over its size limit.
                    storageDenied = "No se aceptó el archivo. Prueba con otro.",
                    report = { work = it },
                    prepare = { onProgress -> prepareSurpriseMedia(context, kind, uri, onProgress) },
                    upload = { file, onProgress ->
                        onUploaded(uploadSurpriseMedia(calendarId, dayId, file, current, onProgress))
                    },
                )
            }
        }
    }
}

private fun mediaHint(kind: MediaKind, hasFile: Boolean): String = when (kind) {
    // Photos have their own editor (PhotoAlbumEditor).
    MediaKind.PHOTO -> ""
    MediaKind.VIDEO -> {
        val length = "de ${MediaLimits.VIDEO_MIN.toMinutes()} a ${MediaLimits.VIDEO_MAX.minutesLabel()}"
        if (hasFile) {
            "Este es el vídeo de la sorpresa. Puedes cambiarlo por otro $length."
        } else {
            "Sube un vídeo $length. Se comprime antes de subirlo."
        }
    }
    MediaKind.AUDIO -> {
        val length = "de ${MediaLimits.AUDIO_MIN.toMinutes()} a ${MediaLimits.AUDIO_MAX.minutesLabel()}"
        if (hasFile) {
            "Este es el audio de la sorpresa. Puedes cambiarlo por otro $length."
        } else {
            "Sube un audio $length: grábalo aquí o elige un archivo."
        }
    }
}

/** The album's fill bar: a slot per photo allowed, filled in the primary on the locked tone. */
@Composable
private fun PhotoFillBar(fills: List<Float>) {
    val primary = MaterialTheme.colorScheme.primary
    val empty = LocalPalette.current.locked
    // The line above says the count: the bar is drawing only.
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        fills.forEach { fill ->
            Canvas(Modifier.weight(1f).height(6.dp)) {
                val corner = CornerRadius(1.dp.toPx())
                drawRoundRect(empty, cornerRadius = corner)
                if (fill > 0f) drawRoundRect(primary, size = size.copy(width = size.width * fill), cornerRadius = corner)
            }
        }
    }
}

/**
 * Whether the recipient has seen the day (board Armar-Visto): seen, the pencil
 * check and the moment, with the reminder that it stays as it was sent.
 */
@Composable
private fun SeenStatus(seen: SeenState) {
    val scheme = MaterialTheme.colorScheme
    val muted = LocalPalette.current.muted
    when (val current = seen) {
        SeenState.Error -> EditorStatus("No se pudo saber si ya lo vio.", failed = true, announce = false)
        is SeenState.Loaded -> {
            val line = seenLine(current.open, ZoneId.systemDefault())
            if (current.open == null) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = muted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.armar_check),
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurface,
                        )
                    }
                    Text(
                        text = "Ya la vio: la sorpresa queda tal como la enviaste.",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        modifier = Modifier.padding(start = 30.dp),
                    )
                }
            }
        }
    }
}
