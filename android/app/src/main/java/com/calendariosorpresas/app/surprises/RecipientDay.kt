package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.StateAction
import com.calendariosorpresas.app.ui.StateBlock
import com.calendariosorpresas.app.ui.StateKind
import com.calendariosorpresas.app.ui.almanac.LockGlyph
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.theme.AppType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

internal sealed interface RecipientState {
    data object Loading : RecipientState
    data object Error : RecipientState

    /**
     * Nothing to read: not open yet, or open with nothing stored or nothing filled;
     * [mark], the server's, once it marked the day empty.
     */
    data class Locked(val mark: EmptyMark?) : RecipientState

    /** The type is drawn but the builder has not filled it yet, and the server has not marked the day empty. */
    data object Waiting : RecipientState
    data class Ready(val surprise: Surprise) : RecipientState
}

/**
 * What the recipient's day makes of its read ([DayContent]): a filled
 * surprise; else, drawn but never filled, the server's empty mark once it set
 * one, or the wait. The rules deny a day with nothing stored, so it reads as
 * locked; a day the server judged at its midnight has emptyAt, and grace in a
 * grace month. Without the mark it needed ([DayContent.markUnread]) the day
 * can't say which, so it could not be opened.
 */
internal fun recipientState(content: DayContent): RecipientState {
    if (content.markUnread) return RecipientState.Error
    return when (val result = content.surprise) {
        is SurpriseResult.Ready -> when {
            result.surprise.isFilled -> RecipientState.Ready(result.surprise)
            else -> content.mark?.let { RecipientState.Locked(it) } ?: RecipientState.Waiting
        }
        SurpriseResult.Locked, SurpriseResult.Empty -> RecipientState.Locked(content.mark)
    }
}

/** The recipient's state while its day's [read] waits, failed, or holds content. */
private fun recipientStateOf(read: DayReadState<DayContent>): RecipientState = when (read) {
    DayReadState.Waiting -> RecipientState.Loading
    DayReadState.Failed -> RecipientState.Error
    is DayReadState.Ready -> recipientState(read.value)
}

/**
 * What the recipient sees in a day: the surprise, once the server lets it be
 * read, from the day's shared read ([DayReadCache]: started at the cell's
 * touch-down, or handed over by the waiting sheet). Opening a filled surprise
 * writes the "seen" mark; the day's conversation shows at once, and only a
 * message waits for the mark ([SeenGate]), which the rules need to take it.
 * [onType] hears, once the day is read, the opened surprise's type, or null
 * with none to show, for the day's header. With nothing to show, the day
 * reads as one centred state ([recipientStateBlock], F4), at least
 * [stateHeight] tall, with «Volver al calendario» calling [onBackToCalendar];
 * a day the server marked empty, or one the grid knows was left empty
 * ([leftEmpty]), keeps its sheet ([EmptyDay]). The read's wait is the
 * [contentSlot]'s ([DayContentSlot]): its skeleton, and its error row with
 * «Reintentar».
 */
@Composable
internal fun RecipientDay(
    calendarId: String,
    dayId: String,
    unlockAt: Instant,
    isSpecialDay: Boolean = false,
    contentSlot: DaySlot = DaySlot(),
    onBackToCalendar: (() -> Unit)? = null,
    stateHeight: Dp = 0.dp,
    leftEmpty: Boolean = false,
    onType: (SurpriseType?) -> Unit = {},
) {
    val key = DayReadKey(calendarId, dayId, isBuilder = false)
    val read = remember(key) { DayReadCache.reads.open(key) }
    val readState = read.state
    val state = recipientStateOf(readState)
    val seen = remember(key) { SeenGate { markSeen(calendarId, dayId) } }
    val ready = state is RecipientState.Ready
    LaunchedEffect(seen, ready) {
        if (!ready) return@LaunchedEffect
        try {
            seen.pass()
        } catch (e: FirebaseFirestoreException) {
            // A message tries the mark again before it goes.
            Log.w("RecipientDay", "Could not mark $dayId as seen", e)
        }
    }
    val phase = when (state) {
        RecipientState.Loading -> SlotPhase.WAITING
        // A failed read, or one missing the empty mark the day needs.
        RecipientState.Error -> SlotPhase.FAILED
        else -> SlotPhase.READY
    }
    val openedType = (state as? RecipientState.Ready)?.surprise?.type
    val currentOnType by rememberUpdatedState(onType)
    LaunchedEffect(phase == SlotPhase.READY, openedType) {
        if (phase == SlotPhase.READY) currentOnType(openedType)
    }

    DayContentSlot(
        phase = phase,
        slot = contentSlot,
        error = "No se pudo abrir la sorpresa. Inténtalo de nuevo.",
        onRetry = read::restart,
    ) {
        RecipientContent(calendarId, dayId, unlockAt, isSpecialDay, state, seen, onBackToCalendar, stateHeight, leftEmpty)
    }
}

/** A recipient's day with nothing to show, as one centred state (F4): its [kind], [message] and [action]. */
internal data class DayStateBlock(
    val kind: StateKind,
    val message: String,
    val action: StateAction = StateAction.BACK_TO_CALENDAR,
)

/**
 * The centred state a recipient's day shows (F4): locked before [unlockAt],
 * nothing there yet after it ([closedDayText]'s words), or the surprise still
 * being prepared, each with «Volver al calendario». None for a day the server
 * marked empty or one [leftEmpty] (their sheet stays, [recipientShowsEmptySheet]),
 * one with content, or a read under way.
 */
internal fun recipientStateBlock(state: RecipientState, unlockAt: Instant, now: Instant, leftEmpty: Boolean = false): DayStateBlock? = when (state) {
    is RecipientState.Locked -> if (recipientShowsEmptySheet(state, leftEmpty)) {
        null
    } else {
        DayStateBlock(
            kind = if (closedDayTile(unlockAt, now) == StateTile.LOCKED) StateKind.LOCKED else StateKind.EMPTY,
            message = closedDayText(unlockAt, now, isEmpty = false),
        )
    }
    RecipientState.Waiting -> DayStateBlock(StateKind.EMPTY, "Tu sorpresa aún se está preparando. Vuelve más tarde.")
    RecipientState.Loading, RecipientState.Error, is RecipientState.Ready -> null
}

/**
 * Whether the recipient's day draws its empty sheet ([EmptyDay]): one the
 * server marked empty, or one the grid knows was left empty ([leftEmpty]: it
 * opened before its calendar was made, so the midnight job never marks it)
 * where the read found nothing. A surprise the read found always shows.
 */
internal fun recipientShowsEmptySheet(state: RecipientState, leftEmpty: Boolean): Boolean =
    state is RecipientState.Locked && (state.mark != null || leftEmpty)

/** The recipient's day once read; while it waits or failed, the slot shows its skeleton or its error row. */
@Composable
private fun RecipientContent(
    calendarId: String,
    dayId: String,
    unlockAt: Instant,
    isSpecialDay: Boolean,
    state: RecipientState,
    seen: SeenGate,
    onBackToCalendar: (() -> Unit)?,
    stateHeight: Dp,
    leftEmpty: Boolean,
) {
    val now = Instant.now()
    val block = recipientStateBlock(state, unlockAt, now, leftEmpty)
    if (block != null) {
        StateBlock(
            kind = block.kind,
            message = block.message,
            action = block.action,
            onAction = onBackToCalendar,
            modifier = Modifier.heightIn(min = stateHeight),
        )
        return
    }
    when (val current = state) {
        RecipientState.Loading, RecipientState.Error, RecipientState.Waiting -> Unit
        is RecipientState.Locked -> if (recipientShowsEmptySheet(current, leftEmpty)) {
            EmptyDay(unlockAt, current.mark, closedDayText(unlockAt, now, isEmpty = true), room = stateHeight)
        }
        is RecipientState.Ready -> Column {
            SurpriseContent(
                current.surprise,
                canSave = true,
                showsType = false,
                dayNumber = dayId.toIntOrNull(),
                unlockAt = unlockAt,
                isSpecialDay = isSpecialDay,
            )
            // Neither the proof (storage.rules) nor reading the conversation needs the seen mark.
            if (current.surprise.type == SurpriseType.CHALLENGE) {
                Spacer(Modifier.height(26.dp))
                ProofUpload(calendarId, dayId, unlockAt, current.surprise.dueAt)
            }
            // Board Abrir-Mensaje: a dashed rule over the day's conversation.
            DashedRule(Modifier.padding(top = 26.dp, bottom = 18.dp))
            DayConversation(calendarId, dayId, unlockAt, isRecipient = true, beforeSend = seen::pass)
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

/** The small tile beside each of the day's state lines (board Abrir-Estados). */
internal enum class StateTile {
    /** A dashed outline: the type is drawn, but the surprise is not filled yet. */
    PREPARING,

    /** A blank sheet: the day is open, with nothing in it yet. */
    NOT_HERE_YET,

    /** The closed day's grey tile with its lock. */
    LOCKED,

    /** A sheet with «!»: the day could not be read. */
    FAILED,
}

/**
 * A closed day's tile, by the same clock rule as [closedDayText]'s words: the
 * lock before [unlockAt], a blank sheet from it on.
 */
internal fun closedDayTile(unlockAt: Instant, now: Instant): StateTile =
    if (unlockAt.isAfter(now)) StateTile.LOCKED else StateTile.NOT_HERE_YET

/** One state of the day (board Abrir-Estados): its [tile], its [text], and an [action] at the end. */
@Composable
internal fun StateLine(tile: StateTile, text: String, muted: Boolean = false, action: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        StateTileMark(tile)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) LocalPalette.current.muted else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

/** The 38 × 44 dp tile of a state line, hidden from TalkBack: the line's text says it all. */
@Composable
private fun StateTileMark(tile: StateTile) {
    val palette = LocalPalette.current
    val tones = palette.almanac
    val paper = tones.notebook
    val tileModifier = Modifier
        .size(38.dp, 44.dp)
        .clearAndSetSemantics {}
    fun Modifier.sheet(shape: Shape) = shadow(2.dp, shape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
        .background(paper, shape)
    when (tile) {
        StateTile.PREPARING -> Canvas(tileModifier) {
            val width = 1.5.dp.toPx()
            drawRect(paper.copy(alpha = 0.6f))
            drawRect(
                color = palette.muted.copy(alpha = 0.7f),
                topLeft = Offset(width / 2, width / 2),
                size = Size(size.width - width, size.height - width),
                style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
            )
        }
        StateTile.NOT_HERE_YET -> Box(tileModifier.sheet(RectangleShape))
        StateTile.LOCKED -> Box(contentAlignment = Alignment.Center, modifier = tileModifier.background(palette.locked)) {
            Icon(LockGlyph, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
        }
        StateTile.FAILED -> Box(contentAlignment = Alignment.Center, modifier = tileModifier.sheet(RectangleShape)) {
            // A fixed size: the tile does not grow with the font.
            val size = with(LocalDensity.current) { 22.dp.toSp() }
            Text(
                text = "!",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = size, lineHeight = size),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * The line under «Este día quedó vacío.» ([closedDayText]), from the server's
 * [mark] only: none before it (never «costó una X», never the grace line). A
 * grace month's day names the grace month, with no owner, for both (doc L49,
 * Q4; the user's words, S7). Any other day tells the recipient whose X it was
 * (board Abrir-Estados), and the builder that it was theirs, as the album does
 * (no board shows the builder's; the judge's Q1, doc L63).
 */
internal fun emptyDayNote(mark: EmptyMark?, isBuilder: Boolean): String? = when {
    mark == null -> null
    mark.grace -> "Era el mes de gracia: no costó X."
    isBuilder -> "Te costó una X."
    else -> "A tu pareja le costó una X."
}

/** Whether the empty day's sheet carries the pencil ✕ (board Abrir-Estados): only a day that cost an X (L9). */
internal fun emptySheetCrossed(mark: EmptyMark?): Boolean = mark != null && !mark.grace

/**
 * The date of a day from its [unlockAt], a local midnight: twelve hours later
 * is the same date in UTC for any zone within ±12 h, as in [monthEndOf].
 */
internal fun dayDateOf(unlockAt: Instant): LocalDate = unlockAt.plus(Duration.ofHours(12)).atZone(ZoneOffset.UTC).toLocalDate()

private val spanish = Locale.forLanguageTag("es")

/** The empty day's sheet: its month and its weekday in capitals («DICIEMBRE», «LUNES»). */
internal fun sheetCaps(date: LocalDate): Pair<String, String> =
    DateTimeFormatter.ofPattern("MMMM", spanish).format(date).uppercase(spanish) to
        DateTimeFormatter.ofPattern("EEEE", spanish).format(date).uppercase(spanish)

/** The empty day's top gap without a room to centre in, as it always had (the album's day). */
private val EmptyDayMinTop = 14.dp

/**
 * Where the empty day's group starts in its [room], in px (UX window 2, item
 * 9): centred between the header's rule, [ruleGap] above the room, and the
 * room's end at nav + 24; never above [minTop], so a group taller than its
 * room starts where it did before and the page scrolls.
 */
internal fun emptyDayTop(room: Int, ruleGap: Int, group: Int, minTop: Int): Int =
    max(minTop, (room + ruleGap - group) / 2 - ruleGap)

/**
 * The group placed in [room] ([emptyDayTop]): the room under the day's
 * header, less the content's gaps ([DayContentTop] above, 24 dp above the
 * navigation bar); none puts it [EmptyDayMinTop] under the top.
 */
private fun Modifier.centredUnderHeader(room: Dp): Modifier = layout { measurable, constraints ->
    val group = measurable.measure(constraints.copy(minHeight = 0))
    val roomPx = room.roundToPx()
    val ruleGap = if (roomPx > 0) DayContentTop.roundToPx() else 0
    val top = emptyDayTop(roomPx, ruleGap, group.height, EmptyDayMinTop.roundToPx())
    val height = max(roomPx, top + group.height).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(group.width, height) { group.place(0, top) }
}

/**
 * The day left empty (board Abrir-Estados): its torn-off sheet, crossed with
 * the pencil only once the server's [mark] says it cost an X, its [headline],
 * centred, and the line under it ([emptyDayNote]), for the recipient or the
 * builder ([isBuilder]; the judge's Q2, doc L63: the same look from both sides).
 * The day's page gives the [room] under its header: the group sits centred
 * between the header's rule and nav + 24, the same for both roles.
 */
@Composable
internal fun EmptyDay(unlockAt: Instant, mark: EmptyMark?, headline: String, isBuilder: Boolean = false, room: Dp = 0.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .centredUnderHeader(room),
    ) {
        EmptySheet(dayDateOf(unlockAt), crossed = emptySheetCrossed(mark))
        Text(
            text = headline,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 26.dp),
        )
        emptyDayNote(mark, isBuilder)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = LocalPalette.current.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** The sheet's torn top edge (board Abrir-Estados): x as a share of the width, y in dp. */
private val tornTop = listOf(
    0f to 7f, 0.05f to 1f, 0.10f to 6f, 0.15f to 0f, 0.21f to 6f, 0.27f to 1f, 0.33f to 7f, 0.39f to 0f, 0.45f to 6f,
    0.51f to 1f, 0.57f to 7f, 0.63f to 0f, 0.69f to 6f, 0.75f to 1f, 0.81f to 7f, 0.87f to 0f, 0.93f to 6f, 1f to 1f,
)

private val TornSheet: Shape = GenericShape { size, _ ->
    // GenericShape gives no density; the sheet is 204 dp wide, so its width does.
    val dp = size.width / 204f
    tornTop.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(0f, y * dp) else lineTo(x * size.width, y * dp) }
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

/**
 * The empty day's sheet, 204 × 226 dp and tilted 2°, hidden from TalkBack
 * (the headline says it): the month, the day's number faded, the weekday, and
 * the pencil ✕ across it when [crossed]. Fixed sizes, like the paper's.
 */
@Composable
private fun EmptySheet(date: LocalDate, crossed: Boolean) {
    val palette = LocalPalette.current
    val tones = palette.almanac
    val density = LocalDensity.current
    val (month, weekday) = sheetCaps(date)
    val capsSize = with(density) { 11.dp.toSp() }
    val numberSize = with(density) { 132.dp.toSp() }
    val caps = MaterialTheme.typography.labelSmall.copy(fontSize = capsSize, lineHeight = capsSize, letterSpacing = 2.4.sp)
    Box(
        modifier = Modifier
            .size(204.dp, 226.dp)
            .clearAndSetSemantics {}
            .graphicsLayer { rotationZ = -2f }
            .shadow(10.dp, TornSheet, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .background(tones.notebook, TornSheet),
    ) {
        Text(
            text = month,
            style = caps,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 26.dp),
        )
        // 42 dp down, so the number clears the weekday by about 9 dp (UX window 2, item 15: it was 2).
        Text(
            text = "${date.dayOfMonth}",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = numberSize, lineHeight = numberSize),
            color = palette.muted.copy(alpha = 0.45f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 42.dp),
        )
        Text(
            text = weekday,
            style = caps,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 22.dp),
        )
        if (crossed) {
            PencilMark(
                asset = PencilAsset.GRID_X,
                color = MaterialTheme.colorScheme.primary,
                alpha = 0.9f,
                // Over the number, 4 dp above its box, as before it rose.
                modifier = Modifier
                    .padding(start = 26.dp, end = 26.dp, top = 38.dp)
                    .fillMaxWidth()
                    .height(150.dp),
            )
        }
    }
}

/**
 * The type line at the top of a filled surprise, as the album shows it; none
 * without [showsType] (the full-screen day, whose header names the type).
 */
internal fun contentTypeLabel(type: SurpriseType?, showsType: Boolean): String? = type?.label?.takeIf { showsType }

/**
 * A filled surprise as it reads once opened: the recipient's view, and the
 * builder's after it was seen, laid out per type as on boards Abrir-Mensaje,
 * Abrir-Fotos, Abrir-Video, Abrir-Audio, Abrir-Reto, Abrir-Vale and
 * Armar-Visto. With [canSave] (the recipient), each photo and a video can be
 * saved to the phone's gallery. [showsType]: its own type line
 * ([contentTypeLabel]), which the album keeps and the day view leaves to its
 * header. Its text takes the colour it is given, so the album's dialog keeps
 * it muted.
 *
 * A voucher's ticket ([VoucherTicket]) reads for [isRecipient] (by default,
 * whoever [canSave]), carries the day's [dayNumber] on its stub, and tells
 * the recipient who redeems it while the day's month ([unlockAt]) allows. An
 * audio's cassette carries its ★ on an [isSpecialDay].
 */
@Composable
internal fun SurpriseContent(
    surprise: Surprise,
    canSave: Boolean = false,
    showsType: Boolean = true,
    isRecipient: Boolean = canSave,
    dayNumber: Int? = null,
    unlockAt: Instant? = null,
    isSpecialDay: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        contentTypeLabel(surprise.type, showsType)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (surprise.type) {
            SurpriseType.PHOTO -> PhotoContent(surprise, canSave)
            SurpriseType.VIDEO, SurpriseType.AUDIO -> MediaContent(surprise, canSave, isSpecialDay)
            SurpriseType.VOUCHER -> VoucherTicket(surprise, isRecipient, dayNumber, unlockAt)
            SurpriseType.CHALLENGE -> ChallengeCard(surprise)
            SurpriseType.MESSAGE, null -> MessageContent(surprise)
        }
    }
}

/** A message's body line (board Abrir-Mensaje): the body style's, which its skeleton's rule lines keep too. */
internal val MessageBodyLineHeight = AppType.body.lineHeight

/** A message (board Abrir-Mensaje): its title in the title style and its body in the body style (S6). */
@Composable
private fun MessageContent(surprise: Surprise) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (surprise.title.isNotBlank()) {
            Text(
                text = surprise.title,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        if (surprise.body.isNotBlank()) {
            Text(
                text = surprise.body,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** An audio's title goes on its cassette's label (board Abrir-Audio); a video's and a photo's stay in their words. */
internal fun playerTitle(type: SurpriseType?, title: String): String = if (type == SurpriseType.AUDIO) title else ""

/** The title line of a photo's, a video's or an audio's words: none for an audio, whose title is on the cassette, nor for a blank title. */
internal fun wordsTitle(type: SurpriseType?, title: String): String? = title.takeIf { it.isNotBlank() && type != SurpriseType.AUDIO }

/**
 * The words that come with a photo, a video or an audio (boards Abrir-Fotos,
 * Abrir-Video, Abrir-Audio): a title ([wordsTitle]) in bodyStrong, as a
 * heading inside the page above its words (UX), and the body in the body
 * style (S6).
 */
@Composable
private fun MediaWords(surprise: Surprise, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        wordsTitle(surprise.type, surprise.title)?.let { title ->
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        if (surprise.body.isNotBlank()) {
            Text(
                text = surprise.body,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/**
 * The photos (board Abrir-Fotos): the album, and under the photo on screen its
 * words beside «Guardar» ([canSave]).
 */
@Composable
private fun PhotoContent(surprise: Surprise, canSave: Boolean) {
    PhotoAlbum(surprise.photos, description = "Una foto de la sorpresa") { path ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MediaWords(surprise, Modifier.weight(1f))
            if (canSave) SaveToGalleryButton(path, photoContentType(path))
        }
    }
}

/**
 * A video or an audio (boards Abrir-Video, Abrir-Audio): the player (an
 * audio's title on its cassette, with the ★ on an [isSpecialDay]), its words
 * under it, and for a video the gallery button last ([canSave]).
 */
@Composable
private fun MediaContent(surprise: Surprise, canSave: Boolean, isSpecialDay: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        surprise.media?.let {
            RemoteMedia(
                it,
                description = "El archivo de la sorpresa",
                title = playerTitle(surprise.type, surprise.title),
                special = isSpecialDay,
            )
        }
        MediaWords(surprise)
        surprise.media?.let { media ->
            // "Descargarlas" (53) is about photos and videos, not audio.
            if (canSave && media.contentType.startsWith("video/")) SaveToGalleryButton(media.path, media.contentType)
        }
    }
}
