package com.calendariosorpresas.app.notifications

import android.graphics.BlurMaskFilter
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.LoadedCalendar
import com.calendariosorpresas.app.calendar.cellPressEnd
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.fetchSurprise
import com.calendariosorpresas.app.surprises.glyph
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.Haptics
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilPen
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.rememberPencilPaths
import com.calendariosorpresas.app.ui.almanac.scaledDelay
import com.calendariosorpresas.app.ui.almanac.tornTop
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

private const val TAG = "WaitingSurprise"

/** The newest days checked for a waiting surprise, to bound the reads when the app opens. */
private const val DAYS_TO_CHECK = 7

/** A day that opened with a filled surprise the recipient has not seen yet. */
data class WaitingSurprise(val day: CalendarDay, val surprise: Surprise)

/**
 * The ids of the days of [calendarId] with a "seen" mark (`opens/{dayId}`).
 * Both members may read them.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun loadSeenDayIds(calendarId: String): Set<String> =
    FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId).collection("opens")
        .get()
        .await()
        .documents
        .map { it.id }
        .toSet()

/**
 * The [days] that may hold a surprise waiting at [now]: opened, and not left
 * empty. A day left empty (before the calendar existed, or judged empty by the
 * server) never holds one, and the rules refuse the recipient's read of a
 * surprise that does not exist, so it is not read at all.
 */
internal fun waitingCandidates(days: List<CalendarDay>, now: Instant): List<CalendarDay> =
    days.filter { !it.leftEmpty && !it.unlockAt.isAfter(now) }

/**
 * The newest day of the recipient's [opening] calendar that has opened by
 * [now], holds a filled surprise and has no seen mark; null when there is none.
 *
 * Surprises are read only for days whose `unlockAt` has passed, and the rules
 * check it again with the server clock: a day still locked there, or without a
 * surprise, reads as [SurpriseResult.Locked] and is skipped. "Filled" is front
 * B's [Surprise.isFilled], the same test that lets its dialog mark a day seen.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails.
 */
suspend fun findWaitingSurprise(opening: LoadedCalendar, now: Instant): WaitingSurprise? {
    val calendarId = opening.calendar.id
    val opened = waitingCandidates(opening.days, now)
    if (opened.isEmpty()) return null
    val seen = loadSeenDayIds(calendarId)
    opened.filter { it.id !in seen }
        .sortedByDescending { it.unlockAt }
        .take(DAYS_TO_CHECK)
        .forEach { day ->
            val result = fetchSurprise(calendarId, day.id)
            if (result is SurpriseResult.Ready && result.surprise.isFilled) return WaitingSurprise(day, result.surprise)
        }
    return null
}

/**
 * The second notice of requirement 7, for the recipient's calendar: the
 * surprise found waiting and whether the person put it away. Dismissed, it
 * comes back the next time the app opens while the day is still unseen. The
 * calendar page keeps it and shows its sheet ([WaitingSurpriseSheet]) in its
 * own window, while [waitingSheetDue].
 */
@Stable
class WaitingSurpriseState internal constructor(foundState: State<WaitingSurprise?>, dismissedState: MutableState<Boolean>) {
    /** The newest surprise found waiting ([findWaitingSurprise]); null until found, or when there is none. */
    val found: WaitingSurprise? by foundState

    /** Put away («Más tarde», the scrim, back, a drag) or opened: kept per calendar until the next app start. */
    var dismissed: Boolean by dismissedState
}

/** The search for a surprise waiting on the recipient's [opening] calendar (null: none shown). */
@Composable
fun rememberWaitingSurprise(opening: LoadedCalendar?): WaitingSurpriseState {
    val calendarId = opening?.calendar?.id
    val found = remember(calendarId) { mutableStateOf<WaitingSurprise?>(null) }
    val dismissed = rememberSaveable(calendarId) { mutableStateOf(false) }

    // Each reload of the calendar screen builds a new LoadedCalendar, so its
    // identity restarts the search, even when the days are equal (the builder
    // may have filled a day, or a mark may have been written, since). It may end
    // after the daily ritual: the sheet waits for both ([waitingSheetDue]).
    LaunchedEffect(calendarId, opening?.let(::LoadIdentity)) {
        if (opening == null || dismissed.value) return@LaunchedEffect
        found.value = try {
            findWaitingSurprise(opening, Instant.now())
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Could not look for a waiting surprise", e)
            null
        }
    }
    return remember(found, dismissed) { WaitingSurpriseState(found, dismissed) }
}

/** An effect key equal only for the same [LoadedCalendar] instance, never for an equal copy. */
private class LoadIdentity(private val loaded: LoadedCalendar) {
    override fun equals(other: Any?): Boolean = other is LoadIdentity && other.loaded === loaded

    override fun hashCode(): Int = System.identityHashCode(loaded)
}

/**
 * The surprise whose sheet is up: the one [found], not [dismissed], once the
 * daily ritual has [ritualEnded] (decision 1, variant A), while no day
 * [dayCovers] the page (the sheet draws over the page's window, a day included)
 * and while its day is not among the [openedDayIds] the page has read (null:
 * not read yet). A search that went out before a grid open can end after the
 * back; the back reads the opened days again, so the day just read raises no sheet.
 */
internal fun waitingSheetDue(
    found: WaitingSurprise?,
    dismissed: Boolean,
    ritualEnded: Boolean,
    dayCovers: Boolean,
    openedDayIds: Set<String>?,
): WaitingSurprise? =
    found?.takeIf { !dismissed && ritualEnded && !dayCovers && it.day.id !in openedDayIds.orEmpty() }

/** The sheet's motion (sorpresa SPEC §1 and "Dismissing", the celebration's D1-D3): Material 3's own springs and thresholds. */
private object SheetMotion {
    /** A drag past it closes the sheet on release (dp). */
    const val THRESHOLD_DP = 56f

    /** A fling faster than this (dp/s) goes its own way, wherever the sheet is. */
    const val FLING_DP = 125f

    /** The scrim's ink at rest. */
    const val SCRIM_ALPHA = 0.52f

    /** A spring of the sheet's place settles within this share of its travel, about 0.3 dp. */
    private const val SETTLED = 0.0005f

    /** E1, M3's show spec. */
    val show: AnimationSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 700f, visibilityThreshold = SETTLED)

    /** X2, M3's hide spec. */
    val hide: AnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 3800f, visibilityThreshold = SETTLED)

    /** D3, M3's drag-settle spec, from the finger's speed. */
    val settle: AnimationSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 700f, visibilityThreshold = SETTLED)

    /** The scrim's, both ways. */
    val scrim: AnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 1600f)
}

/**
 * Whether a drag let go [offsetDp] below the sheet's rest at [velocityDpPerS]
 * (down positive) closes it (D3): a fling faster than 125 dp/s goes its own
 * way; slower, past 56 dp it closes.
 */
internal fun dragCloses(offsetDp: Float, velocityDpPerS: Float): Boolean = when {
    velocityDpPerS > SheetMotion.FLING_DP -> true
    velocityDpPerS < -SheetMotion.FLING_DP -> false
    else -> offsetDp > SheetMotion.THRESHOLD_DP
}

/** Which way a drag crossed the 56 dp threshold (D2). */
internal enum class SheetCrossing {
    /** Past it: a release now closes the sheet. */
    DOWN,

    /** Back above it. */
    UP,
}

/** The threshold a drag from [fromDp] to [toDp] below the sheet's rest crossed, if any. */
internal fun sheetCrossing(fromDp: Float, toDp: Float): SheetCrossing? {
    val wasPast = fromDp > SheetMotion.THRESHOLD_DP
    val isPast = toDp > SheetMotion.THRESHOLD_DP
    return when {
        !wasPast && isPast -> SheetCrossing.DOWN
        wasPast && !isPast -> SheetCrossing.UP
        else -> null
    }
}

/** What a back does to the sheet. */
internal enum class SheetBack {
    /** Before it rises (E0), or once handed off to its day: the back is not the sheet's. */
    PASS,

    /** Risen: it sends the sheet away, as «Más tarde» does. */
    LEAVE,

    /** Leaving: the sheet keeps the back and does nothing, so it never reaches the activity. */
    HOLD,
}

/**
 * What a back does to a sheet that has [risen], or is [leaving], or was
 * [handedOff] to its day by «Abrir la sorpresa»: then the day covers it (H3),
 * and the back is the day's.
 */
internal fun sheetBack(risen: Boolean, leaving: Boolean, handedOff: Boolean): SheetBack = when {
    handedOff -> SheetBack.PASS
    leaving -> SheetBack.HOLD
    risen -> SheetBack.LEAVE
    else -> SheetBack.PASS
}

private val spanish = Locale.forLanguageTag("es")

private val weekdayFormat = DateTimeFormatter.ofPattern("EEEE", spanish)

/** The pad's weekday, in capitals: «MIÉRCOLES». */
internal fun padWeekday(date: LocalDate): String = weekdayFormat.format(date).uppercase(spanish)

/** What the sheet says under its title. */
internal fun waitingSentence(dayNumber: Int, calendarTitle: String): String =
    "El día $dayNumber de «${calendarTitle.ifBlank { "tu calendario" }}» ya se abrió y te está esperando."

/**
 * The scrim at rest, at the board's 52 %: the palette's [ink] on a light
 * palette, black on a dark one, whose near-white ink would lighten the page
 * (the app's rule, as the account's scrim keeps it).
 */
internal fun sheetScrim(isDark: Boolean, ink: Color): Color =
    (if (isDark) Color.Black else ink).copy(alpha = SheetMotion.SCRIM_ALPHA)

/** The sheet's title, also its pane's name for TalkBack. */
private const val SHEET_TITLE = "¡Tienes una sorpresa!"

/** The board's sheet, its padding included. */
private val SheetHeight = 520.dp

/** The torn edge over the sheet. */
private val TornDepth = 10.dp

/** The page left above the sheet at most, its torn edge and a scrim to tap. */
private val TopRoom = TornDepth + 48.dp

/**
 * The sheet's place and its scrim, moved by time, by a drag (through its
 * content's scroll) and by its buttons.
 */
@Stable
private class SheetMover(private val scope: CoroutineScope, private val haptics: Haptics) {
    /** 0 at rest, 1 all the way below the page, its torn edge too. */
    val place = Animatable(1f).apply { updateBounds(lowerBound = 0f) }

    /** The scrim's share of its ink. */
    val scrim = Animatable(0f)

    /** The pad's fold `f` (E2): 0 flat, 1 the board's rest picture, up to 1.068 as the spring overshoots. */
    val fold = Animatable(0f)

    /** The special day's circle drawn so far (E3), 0 to 1 of its length. */
    val circle = Animatable(0f)

    /** Whether the circle closed with its `CONFIRM`: once. */
    private var closed = false

    /** Whether «Abrir la sorpresa» handed the sheet to its day ([handOff]): it stays as it is, under the day. */
    var handedOff by mutableStateOf(false)
        private set

    /** Whether it started to rise: until then (E0) the page alone takes touches. */
    var risen by mutableStateOf(false)
        private set

    /** Whether it is on its way down: nothing moves it after. */
    var leaving by mutableStateOf(false)
        private set

    /** Its travel in px, its torn edge included, and the px in a dp; set from layout. */
    var travel = 0f
    var pxPerDp = 1f

    /** The place a drag holds, from its first move to its release. */
    private var dragged: Float? = null

    /**
     * The [entry], in one coroutine timed from its start (sorpresa §1): E0,
     * then E1, the scrim and the sheet each on its own, so a drag that takes
     * the sheet leaves the scrim rising; then, from 833 ms, E2's peel and, on a
     * special day, E3's circle. The sheet counts as seen ([onSeen]) at the
     * peel's start on a normal day and at the circle's close on a special one;
     * one put away before that moment plays in full next time. At rest
     * ([AvisoEntry.AT_REST]) the corner and the circle are there from the start.
     */
    suspend fun rise(entry: AvisoEntry, onSeen: () -> Unit) {
        if (entry == AvisoEntry.AT_REST) {
            fold.snapTo(1f)
            circle.snapTo(1f)
        }
        scaledDelay(AvisoEntryTimes.RISE_WAIT_MS)
        risen = true
        coroutineScope {
            launch { scrim.animateTo(1f, SheetMotion.scrim) }
            launch { place.animateTo(0f, SheetMotion.show) }
            if (entry == AvisoEntry.AT_REST) return@coroutineScope
            scaledDelay(AvisoEntryTimes.PEEL_WAIT_MS)
            if (leaving || handedOff) return@coroutineScope
            if (entry == AvisoEntry.PEEL) onSeen()
            launch { fold.animateTo(1f, AvisoEntryTimes.peel.spring()) }
            if (entry == AvisoEntry.PEEL_AND_CIRCLE) {
                launch {
                    circle.animateTo(1f, AvisoEntryTimes.circle.tween()) { close(entry, onSeen) }
                    // At scale 0 the draw may end before any frame reads it.
                    close(entry, onSeen)
                }
            }
        }
    }

    /** E3's close: the special day's `CONFIRM`, once, and the sheet seen ([circleConfirms]). */
    private fun close(entry: AvisoEntry, onSeen: () -> Unit) {
        if (closed || !circleConfirms(entry, circle.value, tapped = handedOff, leaving = leaving)) return
        closed = true
        onSeen()
        haptics.perform(Haptic.CONFIRM)
    }

    /**
     * «Abrir la sorpresa» (H2's commit), once, unless the sheet is already
     * leaving: the sheet does not travel, the day covers it. During the entry
     * the finger is never blocked: the corner and the circle snap to their
     * rest, with no circle haptic (the touch has its own), and the sheet
     * counts as seen ([onSeen]). True when it hands off now.
     */
    fun handOff(onSeen: () -> Unit): Boolean {
        if (handedOff || leaving) return false
        handedOff = true
        dragged = null
        scope.launch {
            fold.snapTo(1f)
            circle.snapTo(1f)
        }
        onSeen()
        return true
    }

    /** Down and away (X2, or D3 from a drag's [velocity] in travels a second), then [then] runs, even if the sheet leaves the page meanwhile. */
    fun leave(spec: AnimationSpec<Float> = SheetMotion.hide, velocity: Float = 0f, then: () -> Unit) {
        if (leaving || handedOff) return
        leaving = true
        dragged = null
        scope.launch {
            try {
                coroutineScope {
                    launch { scrim.animateTo(0f, SheetMotion.scrim) }
                    place.animateTo(1f, spec, velocity)
                }
            } finally {
                then()
            }
        }
    }

    /** Moves the sheet [dy] px with the finger (down positive), never above its rest (D1); returns what it took. */
    fun drag(dy: Float): Float {
        if (dy == 0f || !risen || leaving || handedOff || travel <= 0f) return 0f
        val from = (dragged ?: place.value) * travel
        val to = (from + dy).coerceAtLeast(0f)
        val now = to / travel
        dragged = now
        // In order, before a release's settle: each move lands where the finger was.
        scope.launch { place.snapTo(now) }
        sheetCrossing(from / pxPerDp, to / pxPerDp)?.let { crossing ->
            // D2: the scrim answers the threshold, with its haptic.
            haptics.perform(if (crossing == SheetCrossing.DOWN) Haptic.THRESHOLD_ON else Haptic.THRESHOLD_OFF)
            scope.launch { scrim.animateTo(if (crossing == SheetCrossing.DOWN) 0f else 1f, SheetMotion.scrim) }
        }
        return to - from
    }

    /** Whether a drag holds the sheet below its rest. */
    val pulled: Boolean get() = (dragged ?: 0f) > 0f

    /** A drag let go at [velocity] px/s (down positive): it closes, then [onClosed] runs, or it settles back (D3). */
    fun release(velocity: Float, onClosed: () -> Unit) {
        val at = dragged ?: place.value
        dragged = null
        if (!risen || leaving || handedOff || travel <= 0f) return
        val perTravel = velocity / travel
        if (dragCloses(at * travel / pxPerDp, velocity / pxPerDp)) {
            leave(SheetMotion.settle, perTravel, onClosed)
        } else {
            scope.launch {
                launch { scrim.animateTo(1f, SheetMotion.scrim) }
                place.animateTo(0f, SheetMotion.settle, perTravel)
            }
        }
    }
}

/**
 * The drag on the sheet, through its content's scroll (as Material 3's sheet
 * does): what the content does not take moves the sheet, and a sheet pulled
 * down comes back up before the content scrolls.
 */
private class SheetDrag(private val mover: SheetMover, private val onClosed: () -> Unit) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.y < 0f && mover.pulled) Offset(0f, mover.drag(available.y)) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput) Offset(0f, mover.drag(available.y)) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!mover.pulled) return Velocity.Zero
        mover.release(available.y, onClosed)
        return available
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // A fling down that the content, at its top, leaves: the sheet takes it.
        if (available.y <= 0f) return Velocity.Zero
        mover.release(available.y, onClosed)
        return available
    }
}

/**
 * «¡Tienes una sorpresa!» over the calendar page, in the page's own window
 * (board Abrir-Aviso, sorpresa SPEC), for [waiting] on [calendarTitle]: the
 * scrim, the torn sheet with the day's pad at rest, «Abrir la sorpresa» and
 * «Más tarde». Compose it while it is due ([waitingSheetDue]): the page shows
 * alone for 350 ms, then the sheet rises. «Más tarde», a tap on the scrim,
 * back, or a drag down send it away, then [onLater] runs. «Abrir la sorpresa»
 * presses to 0.96 from the touch-down and, at a lift inside, hands the sheet
 * off: [onOpen] opens the day (it writes no seen mark), which covers the sheet
 * where it stands while the pad's number and glyph ([numberModifier],
 * [glyphModifier]: the caller's shared bounds) fly into the day's header
 * (sorpresa §2); the caller keeps the sheet composed until the day covers it.
 * The page under it holds its pencil marks and hides from TalkBack (the
 * caller's). A [special] day's number is in the accent. It is option (b) of
 * the partner's question 42: it announces the surprise and opens it on request.
 *
 * Its entry (sorpresa §1, §3), chosen once: the first sheet of the day peels
 * the pad's corner, and on a [special] day draws the pencil circle with its
 * `CONFIRM`; once the device has it as seen that day ([avisoSeen]) it rises
 * at rest. [onAvisoSeen] writes that device flag at the peel's start, or the
 * circle's close.
 */
@Composable
fun WaitingSurpriseSheet(
    waiting: WaitingSurprise,
    calendarTitle: String,
    special: Boolean,
    avisoSeen: Boolean,
    onAvisoSeen: () -> Unit,
    onLater: () -> Unit,
    onOpen: (CalendarDay) -> Unit,
    modifier: Modifier = Modifier,
    numberModifier: Modifier = Modifier,
    glyphModifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val later by rememberUpdatedState(onLater)
    val seen by rememberUpdatedState(onAvisoSeen)
    val mover = remember(scope, haptics) { SheetMover(scope, haptics) }
    val drag = remember(mover) { SheetDrag(mover) { later() } }
    val edge = with(density) { TornDepth.toPx() }
    // Chosen once at the entry (§3): a flag written meanwhile does not turn this sheet's peel off.
    val entry = remember { avisoEntry(special, avisoSeen) }
    SideEffect { mover.pxPerDp = density.density }
    LaunchedEffect(mover) { mover.rise(entry) { seen() } }
    // While it leaves, the sheet keeps the back: a quick second back stays in the app. Handed
    // off, the back is the day's (its gesture included).
    BackHandler(enabled = sheetBack(mover.risen, mover.leaving, mover.handedOff) != SheetBack.PASS) {
        if (sheetBack(mover.risen, mover.leaving, mover.handedOff) == SheetBack.LEAVE) mover.leave(then = later)
    }
    // «Abrir la sorpresa»'s press, read from the touch-down as a cell's (H1, H2): its scale and haptics.
    val press = remember { MutableInteractionSource() }
    val pressScale = remember { Animatable(1f) }
    LaunchedEffect(press) {
        press.interactions.collect { interaction ->
            sheetPressHaptic(interaction)?.let(haptics::perform)
            sheetPress(interaction)?.let { step -> launch { pressScale.animateTo(step.scale, step.spec()) } }
        }
    }

    val colors = MaterialTheme.colorScheme
    val scrim = sheetScrim(LocalPalette.current.isDark, colors.onBackground)
    val statusBar = WindowInsets.statusBars.getTop(density).toFloat()
    Box(modifier.fillMaxSize()) {
        // The scrim: ink over the page, and over the status bar the page's window leaves to its frame.
        Box(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .then(
                    if (mover.risen) Modifier.pointerInput(mover) { detectTapGestures { mover.leave(then = later) } } else Modifier,
                )
                .drawBehind {
                    drawRect(
                        color = scrim,
                        topLeft = Offset(0f, -statusBar),
                        size = Size(size.width, size.height + statusBar),
                        // The color holds the 52 %; the drawing's alpha multiplies it.
                        alpha = mover.scrim.value,
                    )
                },
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(top = TopRoom)
                .fillMaxWidth()
                .onSizeChanged { mover.travel = it.height + edge }
                .graphicsLayer { translationY = mover.place.value * (size.height + edge) }
                .tornTop(colors.background, TornDepth)
                .background(colors.background)
                .semantics { paneTitle = SHEET_TITLE }
                .nestedScroll(drag)
                // At a large font the sheet grows up to the page, then scrolls.
                .verticalScroll(rememberScrollState())
                .heightIn(min = SheetHeight)
                // The app's side margin, and its actions' 24 dp over the bottom (UX F7); the
                // window's frame already keeps the page above the navigation bar.
                .padding(start = Spacing.Side, top = 30.dp, end = Spacing.Side, bottom = Spacing.ActionBlockBottom),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(36.dp, 4.dp)
                        .background(LocalPalette.current.muted.copy(alpha = 0.4f), RoundedCornerShape(2.dp)),
                )
                WaitingPad(
                    day = waiting.day,
                    type = waiting.surprise.type,
                    special = special,
                    fold = { mover.fold.value },
                    circle = { mover.circle.value },
                    modifier = Modifier.padding(top = 28.dp),
                    numberModifier = numberModifier,
                    glyphModifier = glyphModifier,
                )
                Text(
                    text = SHEET_TITLE,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 30.dp)
                        .semantics { heading() },
                )
                Text(
                    text = waitingSentence(waiting.day.number, calendarTitle),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = Spacing.TitleToText)
                        .widthIn(max = 320.dp),
                )
            }
            // The set's Primary over a Secondary, 12 dp apart (UX F2, S2).
            ButtonStack(modifier = Modifier.padding(top = Spacing.TextToControl)) {
                PrimaryButton(
                    text = "Abrir la sorpresa",
                    // H2's commit, at a lift inside (or TalkBack's and a keyboard's click): the day opens
                    // straight from the sheet, which stays where it is.
                    onClick = { if (mover.handOff { seen() }) onOpen(waiting.day) },
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = pressScale.value
                            scaleY = pressScale.value
                        }
                        // Seen before the sheet's scroll and the click (the Initial pass): pressed from the
                        // touch-down, released at a lift inside, cancelled once the finger leaves or the sheet
                        // scrolls. A down a parent already took presses nothing.
                        .pointerInput(press) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
                                val pressing = PressInteraction.Press(down.position)
                                press.tryEmit(pressing)
                                var lifted = false
                                try {
                                    lifted = waitForUpOrCancellation(PointerEventPass.Initial) != null
                                } finally {
                                    press.tryEmit(cellPressEnd(pressing, lifted))
                                }
                            }
                        },
                )
                SecondaryButton(text = "Más tarde", onClick = { mover.leave(then = later) })
            }
        }
    }
}

/** A closed polygon through [points]. */
private fun polygon(points: List<Offset>) = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

/** A pre-blurred texture and where its top-left corner sits. */
private class BakedShadow(val image: ImageBitmap, val topLeft: Offset)

/**
 * The flap's shadow (sorpresa, "Flap shadow"), the [flap] triangle filled in
 * [color] and blurred [blur] px once into a bitmap: `Modifier.blur` does
 * nothing below API 31 (minSdk is 26), and a bitmap's software canvas blurs
 * with a mask filter on every API.
 */
private fun bakeFlapShadow(flap: List<Offset>, color: Color, blur: Float): BakedShadow {
    val margin = ceil(blur * 3f)
    val left = flap.minOf { it.x } - margin
    val top = flap.minOf { it.y } - margin
    val width = ceil(flap.maxOf { it.x } + margin - left).toInt().coerceAtLeast(1)
    val height = ceil(flap.maxOf { it.y } + margin - top).toInt().coerceAtLeast(1)
    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    val path = android.graphics.Path().apply {
        flap.forEachIndexed { i, p -> if (i == 0) moveTo(p.x - left, p.y - top) else lineTo(p.x - left, p.y - top) }
        close()
    }
    android.graphics.Canvas(bitmap).drawPath(path, paint)
    return BakedShadow(bitmap.asImageBitmap(), Offset(left, top))
}

/** The pad's top sheet and its number, kept from layout so the special day's circle finds the number in draw. */
private class PadPlaces {
    var sheet: LayoutCoordinates? = null
    var number: LayoutCoordinates? = null

    /** The number's box in the top sheet, once both are placed. */
    fun numberBox(): Rect? {
        val sheet = sheet?.takeIf { it.isAttached } ?: return null
        val number = number?.takeIf { it.isAttached } ?: return null
        return sheet.localBoundingBoxOf(number, clipBounds = false)
    }
}

/**
 * The day's pad, as board Abrir-Aviso draws it (148 dp wide): the binding
 * strip with its two rings; the red sheet beneath with the [type]'s glyph; the
 * top sheet with the weekday in capitals and the 72 dp number, its corner
 * folded to [fold] (E2, [peel]) over the glyph, the flap's shadow under it;
 * on a [special] day the pencil circle round the number, drawn to [circle]
 * (E3). The number and the glyph take [numberModifier] and [glyphModifier]
 * (the hand-off's flight, H4); the circle stays on the pad. Drawing only,
 * hidden from TalkBack: the sentence says the day. Its words keep their size
 * at any font scale, as the pad does.
 */
@Composable
private fun WaitingPad(
    day: CalendarDay,
    type: SurpriseType?,
    special: Boolean,
    fold: () -> Float,
    circle: () -> Float,
    modifier: Modifier = Modifier,
    numberModifier: Modifier = Modifier,
    glyphModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val tones = palette.almanac
    val density = LocalDensity.current
    val places = remember { PadPlaces() }
    val pen = remember { PencilPen() }
    val circlePaths = if (special) rememberPencilPaths(PencilAsset.SPECIAL_CIRCLE) else null
    val shadow = flapShadow(palette.isDark, colors.onBackground)
    Column(modifier.width(148.dp).clearAndSetSemantics {}) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(tones.band, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .drawBehind {
                    val ring = Size(16.dp.toPx(), 4.dp.toPx())
                    val inset = 24.dp.toPx()
                    listOf(inset, size.width - inset - ring.width).forEach { left ->
                        drawRoundRect(tones.rings, Offset(left, 6.dp.toPx()), ring, CornerRadius(1.dp.toPx()))
                    }
                },
        )
        Box(Modifier.fillMaxWidth().height(132.dp)) {
            Box(Modifier.matchParentSize().background(colors.primary))
            type?.let {
                Icon(
                    painter = painterResource(it.glyph),
                    contentDescription = null,
                    tint = colors.background,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 10.dp)
                        .then(glyphModifier)
                        .size(26.dp),
                )
            }
            Column(
                Modifier
                    .matchParentSize()
                    // E2: the top sheet without its corner, folded to f.
                    .drawWithContent {
                        clipPath(polygon(peel(fold(), size.width, size.height).sheet)) { this@drawWithContent.drawContent() }
                    }
                    .onPlaced { places.sheet = it }
                    .drawWithContent {
                        drawContent()
                        val paths = circlePaths ?: return@drawWithContent
                        val drawn = circle()
                        val box = places.numberBox()
                        if (drawn <= 0f || box == null) return@drawWithContent
                        // E3: the circle's box is the number's, grown by 17 dp aside, 10 above and 6 below.
                        inset(
                            left = box.left - 17.dp.toPx(),
                            top = box.top - 10.dp.toPx(),
                            right = size.width - box.right - 17.dp.toPx(),
                            bottom = size.height - box.bottom - 6.dp.toPx(),
                        ) {
                            pen.draw(this, paths, colors.tertiary, alpha = 0.92f) { drawn }
                        }
                    }
                    .background(tones.sheet)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                with(density) {
                    Text(
                        text = padWeekday(day.date),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.dp.toSp(),
                            lineHeight = 14.3.dp.toSp(),
                            letterSpacing = 1.2.dp.toSp(),
                        ),
                        color = palette.muted,
                        maxLines = 1,
                    )
                    Text(
                        text = day.number.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.dp.toSp(), lineHeight = 72.dp.toSp()),
                        color = if (special) colors.tertiary else colors.primary,
                        maxLines = 1,
                        modifier = Modifier
                            .onPlaced { places.number = it }
                            .then(numberModifier),
                    )
                }
            }
            // The folded corner's back, from its crease (dark) to its tip (light), in the palette's paper tones.
            val crease = tones.pageNear
            val middle = tones.sheetEdge
            val tip = lerp(colors.background, tones.sheet, 0.3f)
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        // Baked once at f = 1; the fold's transform scales it about the crease's corner.
                        val baked = bakeFlapShadow(peel(1f, w, h).flap, shadow, blur = 2.dp.toPx())
                        val offset = Offset(-1.dp.toPx(), 2.dp.toPx())
                        onDrawBehind {
                            val f = fold()
                            if (f <= 0f) return@onDrawBehind
                            val folded = peel(f, w, h)
                            withTransform({
                                translate(offset.x, offset.y)
                                scale(f, f, pivot = folded.creaseEnd)
                            }) { drawImage(baked.image, baked.topLeft) }
                            val brush = Brush.linearGradient(
                                0f to crease,
                                0.45f to middle,
                                1f to tip,
                                start = folded.creaseEnd,
                                end = folded.tipEnd,
                            )
                            drawPath(polygon(folded.flap), brush)
                        }
                    },
            )
        }
    }
}
