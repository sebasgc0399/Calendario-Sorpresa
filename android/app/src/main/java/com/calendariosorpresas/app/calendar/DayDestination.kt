package com.calendariosorpresas.app.calendar

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.DayReadKey
import com.calendariosorpresas.app.ui.almanac.ArrowBack
import com.calendariosorpresas.app.ui.almanac.DayFlightKey
import com.calendariosorpresas.app.ui.almanac.DayPath
import com.calendariosorpresas.app.ui.almanac.GestureBack
import com.calendariosorpresas.app.ui.almanac.GridOpen
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.OpenedDays
import com.calendariosorpresas.app.ui.almanac.SheetHandOff
import com.calendariosorpresas.app.ui.almanac.SpringMotion
import com.calendariosorpresas.app.ui.almanac.Timing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.scaledDelay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate

/*
 * The day as a destination inside the calendar's own window (abrir-dia; T5's
 * map, §1): the page (Main) or one day over it, full screen. Shared bounds do
 * not cross windows, so the day left its Dialog for this host: hand-built, as
 * the app has no navigation library, with one SharedTransitionLayout, a
 * SeekableTransitionState of the stage and, on its transition, two
 * AnimatedContents: the page's layer and, over it, the days' (so a day going
 * home can pass a touch on to the page). The open day's key (CalendarScreen's
 * openDayKey, saved across a configuration change) stays the source of truth:
 * the stage follows it.
 */

/** Where the calendar page is: the page itself, or one day over it. */
internal sealed interface DayStage {
    /** The page: the grid, its cards and its sheet. */
    data object Main : DayStage

    /** [key]'s day over the page, full screen, opened from [source]. */
    data class Day(val key: OpenDayKey, val source: DaySource) : DayStage
}

/** Where a day was opened from, which decides how it comes in. */
internal enum class DaySource {
    /** A tap on its cell in the grid (abrir-dia §1). */
    GRID,

    /** The waiting sheet's «Abrir la sorpresa» (sorpresa §2). */
    SHEET,

    /** Brought back by a configuration change or a recreated process: it snaps in, with no flight. */
    RESTORED,
}

/** The stage for the open day's [key] (null: none open), opened from [source]. */
internal fun dayStageFor(key: OpenDayKey?, source: DaySource): DayStage =
    key?.let { DayStage.Day(it, source) } ?: DayStage.Main

/** How the host gets to a stage. */
internal enum class DayMove {
    /** It is there already. */
    STAY,

    /** At once: with «Quitar animaciones», or a restored day. */
    SNAP,

    /** The transition plays: an open, a back, or a back that overtakes an open. */
    ANIMATE,
}

/**
 * How the host, at [current] and heading for [target], gets to [to]. With
 * «Quitar animaciones» ([animate] false) every move cuts (abrir-dia, "Quitar
 * animaciones"), and a restored day snaps in: a configuration change in the
 * middle of a transition never replays it.
 */
internal fun dayMove(current: DayStage, target: DayStage, to: DayStage, animate: Boolean): DayMove = when {
    current == to && target == to -> DayMove.STAY
    !animate || (to as? DayStage.Day)?.source == DaySource.RESTORED -> DayMove.SNAP
    else -> DayMove.ANIMATE
}

/**
 * Whether a day covers the page: from the open's first frame until the back
 * has landed. Meanwhile the pencil queue holds (x-lapiz §1, L28) and the
 * grid is hidden from TalkBack.
 */
internal fun dayCoversPage(current: DayStage, target: DayStage): Boolean =
    current is DayStage.Day || target is DayStage.Day

/** What tells two stages apart: the day's key, whatever it was opened from. */
internal fun stageKey(stage: DayStage): Any = (stage as? DayStage.Day)?.key ?: DayStage.Main

/**
 * Whether [stage]'s content takes touches while the host heads for [target]:
 * only the stage it is going to. The page that leaves under an opening day
 * takes no second tap, nor the day that leaves takes a second tap on its
 * arrow; the page coming back does, so a day can open again in the back's tail.
 */
internal fun takesTouches(stage: DayStage, target: DayStage): Boolean = stageKey(stage) == stageKey(target)

/** What a stage on screen does with a touch while the host heads for a stage ([stageTouch]). */
internal enum class StageTouch {
    /** It takes the touch: the stage the host goes to, as at rest. */
    TAKES,

    /**
     * It spends the touch before anything gets it: the page leaving under an
     * opening day (or the sheet's), or a day leaving under another one.
     */
    SWALLOWS,

    /**
     * A day going home on a back: its own controls never get the touch and
     * nothing spends it, so it goes on to the page under the day.
     */
    PASSES,
}

/**
 * What [stage]'s content does with a touch while the host heads for [target],
 * the stage asked for (the day's key: a back counts from the arrow's lift or
 * the swipe's commit, before the host itself has moved). Only the stage it goes
 * to takes touches ([takesTouches]), so the page and the day never take them
 * together. On a back the page takes them from the move's first frame, through
 * the day still receding over it, so a tap in the back's tail reaches the grid
 * (abrir-dia, "A tap on another day while the back lands", and the reopen in
 * the tail). Every stage that does not take touches is hidden from TalkBack.
 */
internal fun stageTouch(stage: DayStage, target: DayStage): StageTouch = when {
    takesTouches(stage, target) -> StageTouch.TAKES
    target == DayStage.Main -> StageTouch.PASSES
    else -> StageTouch.SWALLOWS
}

/**
 * Whether the days' layer lets each touch on to the page's layer under it,
 * while the host heads for [target]: on a back, where any day still on screen
 * [StageTouch.PASSES] it. Heading for a day, that layer keeps every touch, so
 * the page under it gets none.
 */
internal fun daysPassTouches(target: DayStage): Boolean = target == DayStage.Main

/** The transition the host moves: its states and its two ways of moving, as [SeekableTransitionState] has them. */
internal interface StageMover {
    val currentState: DayStage
    val targetState: DayStage

    suspend fun snapTo(stage: DayStage)

    suspend fun animateTo(stage: DayStage)
}

/**
 * Moves [mover] to [to] ([dayMove]) and, once it is there, tells [landed]
 * when [to] is a day (abrir-dia O6; with its content in, W6's `CONFIRM`). The host
 * runs it in an effect keyed on [to], so a newer target cancels a move still
 * running: a back during the open's flight, or a reopen during the back's
 * tail. An overtaken move never lands (the album's overtaken leave, L31).
 * The sheet's hand-off lands at its flight's 0.1 % point, R + 462 (sorpresa
 * H6), while its content still rises; every other move, once it has run.
 */
internal suspend fun driveStage(mover: StageMover, to: DayStage, animate: Boolean, landed: (DayStage.Day) -> Unit) {
    val move = dayMove(mover.currentState, mover.targetState, to, animate)
    if (move == DayMove.ANIMATE && to is DayStage.Day && handsOff(to)) {
        coroutineScope {
            launch {
                scaledDelay(SheetHandOff.LANDED_MS)
                landed(to)
            }
            mover.animateTo(to)
        }
        return
    }
    when (move) {
        DayMove.STAY -> Unit
        DayMove.SNAP -> mover.snapTo(to)
        DayMove.ANIMATE -> mover.animateTo(to)
    }
    if (to is DayStage.Day) landed(to)
}

/**
 * A [StageMover] the back gesture also seeks (abrir-dia B0): the finger sets
 * its [fraction] toward a stage, as [SeekableTransitionState.seekTo] does.
 */
internal interface StageSeeker : StageMover {
    /** How far the transition has gone from [currentState] to [targetState]. */
    val fraction: Float

    /**
     * The day a back gesture is taking home: set at the gesture's first edge
     * progress, kept through the commit's move until the page lands, cleared
     * once a cancel has brought the day back to rest; null for the arrow's back.
     */
    var gestureDay: OpenDayKey?

    suspend fun seekTo(fraction: Float, stage: DayStage)
}

/** The host's transition, kept by the calendar page: it starts on the page; a restored day snaps in. */
@Stable
internal class DayHost : StageSeeker {
    val state = SeekableTransitionState<DayStage>(DayStage.Main)

    override val currentState: DayStage get() = state.currentState

    override val targetState: DayStage get() = state.targetState

    override val fraction: Float get() = state.fraction

    override var gestureDay: OpenDayKey? by mutableStateOf(null)

    /** Whether the back under way is the gesture's ([gestureDay]): it picks the gesture's transform and arc. */
    val gesture: Boolean get() = gestureDay != null

    /** [dayCoversPage] for the transition as it is. */
    val coversPage: Boolean get() = dayCoversPage(state.currentState, state.targetState)

    override suspend fun snapTo(stage: DayStage) = state.snapTo(stage)

    override suspend fun animateTo(stage: DayStage) = state.animateTo(stage)

    override suspend fun seekTo(fraction: Float, stage: DayStage) = state.seekTo(fraction, stage)

    /** A cancelled gesture's way back to the day ([comeBack]), while it runs. */
    private var returning: Job? = null

    /** Brings [day] back from [from] in [scope] ([comeBack]); it stops at the next back or a newer target. */
    fun returnToDay(scope: CoroutineScope, day: DayStage.Day, from: Float, landed: (DayStage.Day) -> Unit) {
        stopReturning()
        returning = scope.launch { comeBack(this@DayHost, day, from, landed) }
    }

    /** Stops a cancelled gesture's way back: a new back or a newer target takes the transition over. */
    fun stopReturning() {
        returning?.cancel()
        returning = null
    }
}

/**
 * Whether a back's [event] comes from a finger swiping in from a screen edge:
 * a long press on the 3-button back (`EDGE_NONE`, Android 16) does not, so
 * it keeps the arrow's path (abrir-dia §3), as the album's month does.
 */
internal fun followsFinger(event: BackEventCompat): Boolean = event.swipeEdge != BackEventCompat.EDGE_NONE

/**
 * One back while [day] is open (abrir-dia §2 and §3). Each progress of an
 * edge swipe marks the back as the gesture's ([StageSeeker.gestureDay]) and
 * seeks [seeker] toward the page to the event's progress, the finger being
 * the curve (B0); a 3-button or keyboard back brings no progress, an
 * `EDGE_NONE` long press none that counts. At the lift the system commits
 * ([progress] completes): [onCommit] closes the day once, and the host's own
 * move to the page continues the gesture linearly (B5); or it cancels
 * ([progress] is cancelled): the day is never closed, and [onCancel] brings it
 * back from the fraction the finger left (B5x) in a scope that outlives this
 * one. A back that starts during a cancel's way back finds the day partway
 * home ([partwayHome]): it stays the gesture's day, and a cancel brings it
 * back even with no edge progress of its own. With «Quitar animaciones»
 * ([follow] false) nothing seeks: the day stays still under the finger, the
 * commit cuts and a cancel moves nothing. Once [stillOpen] is false another
 * back has closed the day: nothing more here.
 */
internal suspend fun followBack(
    seeker: StageSeeker,
    day: DayStage.Day,
    progress: Flow<BackEventCompat>,
    follow: Boolean,
    stillOpen: () -> Boolean,
    onCommit: () -> Unit,
    onCancel: (from: Float) -> Unit,
) {
    if (!partwayHome(seeker)) seeker.gestureDay = null
    try {
        progress.collect { event ->
            if (!follow || !followsFinger(event) || !stillOpen()) return@collect
            seeker.gestureDay = day.key
            seeker.seekTo(event.progress.coerceIn(0f, 1f), DayStage.Main)
        }
    } catch (cancelled: CancellationException) {
        // Partway home, by this back's finger or by a way back it stopped: never leave the day half-receded.
        if (partwayHome(seeker) && stillOpen()) onCancel(seeker.fraction)
        throw cancelled
    }
    if (stillOpen()) onCommit()
}

/**
 * Whether a back left the day partway home: [seeker] stands between the day
 * and the page, heading for the page. An open in flight heads for the day
 * instead, and a day at rest stands on it: neither has anything to bring back.
 */
internal fun partwayHome(seeker: StageMover): Boolean =
    seeker.currentState is DayStage.Day && seeker.targetState == DayStage.Main

/**
 * A cancelled gesture's way back to [day] (abrir-dia B5x, as navigation-
 * compose does it): the fraction from [from] to 0 on [GestureBack.cancel]
 * (FastOutSlowIn in `from × 750` ms), seeking as it goes, so the number climbs
 * its arc on the landing's own spec and the day grows back over the page; then
 * the day at rest, where it lands ([driveStage]) as any day at rest does: a
 * first open interrupted by the gesture gets its `CONFIRM` here, a reopen
 * none.
 */
internal suspend fun comeBack(seeker: StageSeeker, day: DayStage.Day, from: Float, landed: (DayStage.Day) -> Unit) {
    coroutineScope {
        // Each frame's seek takes the transition over from the one before it.
        animate(from, 0f, animationSpec = GestureBack.cancel(from)) { fraction, _ ->
            launch { seeker.seekTo(fraction, DayStage.Main) }
        }
    }
    seeker.snapTo(day)
    seeker.gestureDay = null
    driveStage(seeker, day, animate = true, landed)
}

/**
 * The stage the page heads for, for its cells' flight keys ([cellFlightDay]):
 * the page while a back gesture takes [to]'s day home ([gestureDay]), though
 * the day stays open until the lift, so its cell holds the keys from the
 * drag's first frame wherever the day was opened from; else [to].
 */
internal fun backHeading(to: DayStage, gestureDay: OpenDayKey?): DayStage =
    if (to is DayStage.Day && to.key == gestureDay) DayStage.Main else to

/** What a tap on a day of the grid does. */
internal enum class DayTap {
    /** The day opens, at the lift inside (abrir-dia O2). */
    OPENS,

    /** Not open yet: the notice says when it opens. */
    LOCKED,

    /** The debt keeps it closed («No puede armar ni abrir, hasta pagar»): the notice says why. */
    BLOCKED,
}

/** What a tap on a day does: a [locked] day says when it opens, then one the debt keeps closed ([blockedByDebt]) says why. */
internal fun dayTap(locked: Boolean, blockedByDebt: Boolean): DayTap = when {
    locked -> DayTap.LOCKED
    blockedByDebt -> DayTap.BLOCKED
    else -> DayTap.OPENS
}

/** When a tap on a day that opens opens it (abrir-dia, "A tap on another day while the back lands"). */
internal enum class CellTap {
    /** At its lift inside (abrir-dia O2). */
    OPEN_NOW,

    /** From its cell, once the back has landed and the page is at rest. */
    AFTER_LANDING,
}

/**
 * When a tap on [tapped]'s cell opens it, the host at [current] heading for
 * [target]. The grid takes taps only while the page is the stage the host
 * goes to ([takesTouches]), so a page not at rest is a back landing: the day
 * going home ([dayOnScreen]), A, reopens at once (the reopen in the back's
 * tail), and another day, B, waits for the landing, so A's number is never
 * taken away mid-air (B2, "The landing"). With «Quitar animaciones» a back
 * cuts, so the page is at rest by the next tap.
 */
internal fun cellTap(current: DayStage, target: DayStage, tapped: OpenDayKey): CellTap = when {
    current == DayStage.Main && target == DayStage.Main -> CellTap.OPEN_NOW
    (dayOnScreen(current, target) as? DayStage.Day)?.key == tapped -> CellTap.OPEN_NOW
    else -> CellTap.AFTER_LANDING
}

/** The [queued] day's open, once the back has landed: the host at rest on the page; null until then. */
internal fun releasedOpen(queued: OpenDayKey?, current: DayStage, target: DayStage): OpenDayKey? =
    queued?.takeIf { current == DayStage.Main && target == DayStage.Main }

/**
 * The one day tapped during a back that opens once it lands ([cellTap]): the
 * latest tap replaces it, a tap that opens at once clears it, and so does
 * [clear] (a back, a cancelled tap, a locked or blocked day). The calendar
 * page keeps one per shown role and calendar, so changing either drops it.
 */
@Stable
internal class QueuedOpen {
    /** The day waiting for the landing, if any. */
    var day: OpenDayKey? by mutableStateOf(null)
        private set

    /** A tap on [tapped]'s cell that opens: the day to open now, or null when it waits for the landing. */
    fun tap(current: DayStage, target: DayStage, tapped: OpenDayKey): OpenDayKey? {
        val opensNow = cellTap(current, target, tapped) == CellTap.OPEN_NOW
        day = if (opensNow) null else tapped
        return tapped.takeIf { opensNow }
    }

    /** The waiting day, taken out to open now that the back has landed ([releasedOpen]); null while it has not. */
    fun release(current: DayStage, target: DayStage): OpenDayKey? = releasedOpen(day, current, target)?.also { day = null }

    fun clear() {
        day = null
    }
}

/** Where a cell's content goes on a press: to [scale], on the [press]'s tween or the [settle]'s spring. */
internal data class PressStep(val scale: Float, val press: Timing? = null, val settle: SpringMotion? = null) {
    /** The spec that takes the content there. */
    fun spec(): FiniteAnimationSpec<Float> = press?.tween() ?: settle?.spring() ?: snap()
}

/**
 * The cell's content (number and pencil circle) on each [interaction] of its
 * press (abrir-dia O1, O1c, O2): down to 0.95 from the touch-down, held while
 * the finger stays; back on the lift's spring or the cancel's.
 */
internal fun cellPress(interaction: Interaction): PressStep? = when (interaction) {
    is PressInteraction.Press -> PressStep(GridOpen.PRESS_SCALE, press = GridOpen.press)
    is PressInteraction.Release -> PressStep(1f, settle = GridOpen.pressRelease)
    is PressInteraction.Cancel -> PressStep(1f, settle = GridOpen.pressCancel)
    else -> null
}

/**
 * How a cell's [press], read from the touch-down, ends: a release when the
 * finger [lifted] inside the cell (a tap), else a cancel (the page scrolled,
 * the finger left the cell, or the gesture was taken away).
 */
internal fun cellPressEnd(press: PressInteraction.Press, lifted: Boolean): PressInteraction =
    if (lifted) PressInteraction.Release(press) else PressInteraction.Cancel(press)

/**
 * The haptic of each [interaction] of a cell's press (abrir-dia, "Haptics"):
 * `VIRTUAL_KEY` on the touch-down and `VIRTUAL_KEY_RELEASE` at the lift
 * inside, for a cell that [opens]; a cancelled tap gives none.
 */
internal fun cellPressHaptic(interaction: Interaction, opens: Boolean): Haptic? = when {
    !opens -> null
    interaction is PressInteraction.Press -> Haptic.PRESS
    interaction is PressInteraction.Release -> Haptic.RELEASE
    else -> null
}

/**
 * Whether a cell's [interaction] starts its day's read (abrir-dia W0, U1.2):
 * the touch-down on a cell that [opens], not the lift. A cancelled tap leaves
 * the read running, for the next open; a locked day, or one the debt keeps
 * closed, reads nothing, as the rules would refuse it.
 */
internal fun cellPressReads(interaction: Interaction, opens: Boolean): Boolean = opens && interaction is PressInteraction.Press

/** The day's shared read ([DayReadKey]) for the open day's ids and role. */
internal fun OpenDayKey.readKey(): DayReadKey = DayReadKey(calendarId, dayId, isBuilder)

/**
 * The day whose cell holds its flight keys ([DayFlightKey]) while the host
 * heads for [target] from [current] ([dayOnScreen]): the day opening from the
 * grid, or the day going home on a back, wherever it was opened from. One
 * element holds a key at a time, so a day opened from the sheet, or restored,
 * gives its cell none on the way in, nor does the day of the sheet that is up
 * ([sheetDay]), whose pad holds them (sorpresa SPEC.md:179-182).
 */
internal fun cellFlightDay(target: DayStage, current: DayStage, sheetDay: OpenDayKey? = null): OpenDayKey? {
    val flying = when (target) {
        is DayStage.Day -> target.key.takeIf { target.source == DaySource.GRID }
        DayStage.Main -> (current as? DayStage.Day)?.key
    }
    return flying?.takeIf { it != sheetDay }
}

/**
 * The day on screen while the host is at [current] heading for [target]: the
 * one it is on or leaving, else the one it is opening, so a back that
 * overtakes the open in flight still sends the number home.
 */
internal fun dayOnScreen(current: DayStage, target: DayStage): DayStage = if (current is DayStage.Day) current else target

/**
 * The numbers of a move to a stage: the arriving stage's [enter] (a fade, and
 * a rise of [riseDp] when not 0), the leaving stage's [exit] (a fade) and, on
 * a back gesture, its [recede] to [recedeScale], and the number's and glyph's
 * [path]; null: a cut, no recession, or no flight. A move that [holdsPage]
 * keeps the leaving page as it is, under the arriving day, until the move ends.
 */
internal data class StageMotion(
    val enter: Timing?,
    val exit: Timing?,
    val riseDp: Float,
    val path: DayPath?,
    val recede: Timing? = null,
    val recedeScale: Float = 1f,
    val holdsPage: Boolean = false,
)

/** Whether [stage] is the day the waiting sheet hands off to (sorpresa §2): its content rises after the cover (H5). */
internal fun handsOff(stage: DayStage): Boolean = stage is DayStage.Day && stage.source == DaySource.SHEET

/**
 * When [stage]'s parts that do not fly come in on their own (sorpresa H5): on
 * the sheet's day, the top bar, the header's caps line, type label and ★ tag,
 * and the content all fade in and rise 24 dp from R + 200 to R + 500, once the
 * cover is opaque; the number and the glyph fly on H4 instead. Null on every
 * other stage, whose parts come in with the day itself (abrir-dia O5).
 */
internal fun dayEntrance(stage: DayStage): Timing? = SheetHandOff.content.takeIf { handsOff(stage) }

/**
 * Whether the waiting sheet stays drawn on the page, under the day that
 * covers it (sorpresa H3), while the host goes to [to]: only on the way to
 * the sheet's day. A back gesture taking that day home ([gestureDay]), or any
 * back, brings the page back without it.
 */
internal fun sheetHandingOff(to: DayStage, gestureDay: OpenDayKey?): Boolean = handsOff(backHeading(to, gestureDay))

/**
 * How the host moves to [to]. An open (abrir-dia §1): Main fades out in 90 ms
 * (O4) and the day rises 24 dp and fades in from R + 100 (O5) while the
 * number flies 400 ms on the arc (O3). The sheet's day (sorpresa §2) covers
 * Main, its scrim and the sheet in 200 ms on ACC, which stay as they are
 * until the move ends (H3), while the number and the glyph fly on the
 * sheet's spring (H4). The back, by the arrow or a 3-button or keyboard back
 * (abrir-dia §3), is a fade-through: the day fades out in 90 ms (A2), Main
 * fades in from 90 ms over 210 (A4), and the number goes home on the same arc
 * in 300 ms, decelerating (A3). The back [gesture] (§2), seeked by the finger:
 * Main is behind from the first frame, still (B4), the day recedes to 0.7 on
 * STD over 750 ms (B1) and fades from τ 450 in 90 (B3), and the number goes
 * home on the landing's arc (B2).
 */
internal fun stageMotion(to: DayStage, gesture: Boolean = false): StageMotion = when (to) {
    is DayStage.Day -> if (handsOff(to)) {
        StageMotion(enter = SheetHandOff.cover, exit = null, riseDp = 0f, path = DayPath.SHEET, holdsPage = true)
    } else {
        StageMotion(enter = GridOpen.dayEnter, exit = GridOpen.mainExit, riseDp = GridOpen.RISE_DP, path = DayPath.OPEN)
    }
    DayStage.Main -> if (gesture) {
        StageMotion(
            enter = null,
            exit = GestureBack.dayExit,
            riseDp = 0f,
            path = DayPath.GESTURE,
            recede = GestureBack.recede,
            recedeScale = GestureBack.DAY_SCALE,
        )
    } else {
        StageMotion(enter = ArrowBack.mainEnter, exit = ArrowBack.dayExit, riseDp = 0f, path = DayPath.ARROW)
    }
}

/**
 * Whether [day]'s content in gives `CONFIRM` (abrir-dia W6: landed, and its
 * content fully in): only for «El que abro», the first time [person] opens it
 * ([OpenedDays.markOpened], written here, then). The builder's day keeps the
 * roulette's haptics.
 */
internal fun landingConfirms(day: DayStage.Day, date: LocalDate, person: String, opened: OpenedDays): Boolean =
    !day.key.isBuilder && opened.markOpened(person, day.key.calendarId, date)

/**
 * The first open's cues at [day]'s content in (U4.4 event 3): [confirm], the
 * `CONFIRM` haptic, then [reveal], the reveal note, together and once, on the
 * open that [landingConfirms]. A later open and the builder's day are silent.
 */
internal fun cueFirstOpen(
    day: DayStage.Day,
    date: LocalDate,
    person: String,
    opened: OpenedDays,
    confirm: () -> Unit,
    reveal: () -> Unit,
) {
    if (!landingConfirms(day, date, person, opened)) return
    confirm()
    reveal()
}

/**
 * The flights of one stage's content: [flies] puts a shared-bounds key on a
 * number or a glyph (abrir-dia O3 and "A seen day"), flown on the arc of the
 * path the host takes ([stageMotion]); with «Quitar animaciones» nothing
 * flies. On the page, [cell] gives the keys only to the cell of [cellDay]
 * ([cellFlightDay]), and [pad] to the waiting sheet's pad. On the day the
 * sheet [handsOff] to, [rises] brings each part that does not fly in on the
 * stage's [entrance] ([dayEntrance]), after the cover.
 */
@Stable
internal class DayFlights(
    private val shared: SharedTransitionScope,
    private val visibility: AnimatedVisibilityScope,
    private val bounds: BoundsTransform,
    private val enabled: Boolean,
    val cellDay: OpenDayKey?,
    private val entrance: Timing? = null,
) {
    /**
     * [key]'s shared bounds, its content scaled to them. One glyph shows on the
     * way: the arriving one at once, the leaving one gone at once; when it
     * [fades] (an outlined grid number into the header's solid ink, judge Q1),
     * the two cross-fade on the sheet's tint instead.
     */
    @Composable
    fun flies(key: DayFlightKey, fades: Boolean = false): Modifier {
        if (!enabled) return Modifier
        val fade: FiniteAnimationSpec<Float> = if (fades) SheetHandOff.tint.tween() else snap()
        return with(shared) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = visibility,
                enter = fadeIn(fade),
                exit = fadeOut(fade),
                boundsTransform = bounds,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
            )
        }
    }

    /** [flies] for the grid's cell of [day], while it holds the keys ([cellDay]); nothing otherwise. */
    @Composable
    fun cell(day: OpenDayKey, key: DayFlightKey, fades: Boolean = false): Modifier =
        if (day == cellDay) flies(key, fades) else Modifier

    /**
     * The waiting sheet's pad number or glyph, [key]'s source in the hand-off
     * (sorpresa H4): it flies on the sheet's spring above the header's, which
     * stands from the start, and fades out over it on the tint's 250 ms, so a
     * special day's number turns accent → primary and the glyph paper → primary.
     */
    @Composable
    fun pad(key: DayFlightKey): Modifier {
        if (!enabled) return Modifier
        return with(shared) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = visibility,
                enter = fadeIn(snap()),
                exit = fadeOut(SheetHandOff.tint.tween()),
                boundsTransform = bounds,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
                zIndexInOverlay = 1f,
            )
        }
    }

    /**
     * One part of the day the sheet hands off to that does not fly (sorpresa
     * H5): the top bar, the header or the content. It fades in and rises 24 dp
     * once the cover is opaque, R + 200 to R + 500, on STD; nothing on any
     * other open. Call it once per part: each needs its own modifier. A flying
     * number or glyph inside the part is drawn above the day while it flies,
     * so the part's fade and rise leave it alone.
     */
    @Composable
    fun rises(): Modifier {
        val timing = entrance?.takeIf { enabled } ?: return Modifier
        val rise = with(LocalDensity.current) { SheetHandOff.RISE_DP.dp.roundToPx() }
        return with(visibility) {
            Modifier.animateEnterExit(
                enter = fadeIn(timing.tween()) + slideInVertically(timing.tween()) { rise },
                exit = ExitTransition.None,
            )
        }
    }
}

/** The page's saved state while a day covers it, under this key. */
private const val MAIN_PAGE = "main"

/**
 * The calendar page ([main]) and, over it, the open day ([day]), in one
 * window, each given its [DayFlights]. [host] goes to [to]; [onLanded] runs
 * once it settles on a day, and [onBack] when the system back closes it (as
 * the day's arrow does): a back gesture first seeks the day toward the page
 * under the finger and calls [onBack] only at its commit ([followBack]); a
 * cancelled one never calls it. The page is disposed while a day covers it:
 * its saveable state is kept, and its scroll state is the caller's.
 *
 * Rule for [main]: a write the page awaits (a save whose failure the page
 * says, or takes back) must live above this host, its state and the scope it
 * runs in both: a scope remembered on the page is cancelled once a day lands,
 * and the write's answer with it. CalendarScreen holds them for «Ya me pagó»
 * and the builder's colors.
 *
 * [sheet]: the waiting sheet's slot over the page, part of the page's stage
 * (given the page's [DayFlights], for its pad's flight), so the day the sheet
 * opens covers it (sorpresa H3); while it is up with [sheetDay], that day's
 * cell holds no keys. Its `handingOff` is true while the host goes to the
 * sheet's day ([sheetHandingOff]): the slot keeps the sheet drawn as it is
 * until the page is gone.
 */
@Composable
internal fun DayDestination(
    host: DayHost,
    to: DayStage,
    onLanded: (DayStage.Day) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sheetDay: OpenDayKey? = null,
    sheet: @Composable (flights: DayFlights, handingOff: Boolean) -> Unit = { _, _ -> },
    main: @Composable (DayFlights) -> Unit,
    day: @Composable (DayStage.Day, DayFlights) -> Unit,
) {
    val animate = animatorsEnabled()
    val landed by rememberUpdatedState(onLanded)
    val close by rememberUpdatedState(onBack)
    val openDay by rememberUpdatedState(to as? DayStage.Day)
    val follow by rememberUpdatedState(animate)
    val scope = rememberCoroutineScope()
    LaunchedEffect(host, to) {
        // A newer target ends a cancelled gesture's way back; a day opening (a reopen in the back's tail) ends the gesture.
        host.stopReturning()
        if (to is DayStage.Day) host.gestureDay = null
        driveStage(host, to, animate) { landed(it) }
        // The page has landed: the gesture's back is over.
        if (to == DayStage.Main) host.gestureDay = null
    }
    // The day's own back, composed before its content: anything the day composes later gets the back first.
    // An edge swipe seeks the day toward the page (abrir-dia §2); a back with no edge progress closes as the arrow (§3).
    PredictiveBackHandler(enabled = to is DayStage.Day) { progress ->
        host.stopReturning()
        val back = openDay
        if (back == null) {
            progress.collect {}
            return@PredictiveBackHandler
        }
        followBack(
            seeker = host,
            day = back,
            progress = progress,
            follow = follow,
            stillOpen = { openDay?.key == back.key },
            onCommit = { close() },
            onCancel = { from -> host.returnToDay(scope, back, from) { landed(it) } },
        )
    }
    val transition = rememberTransition(host.state, label = "day")
    val saved = rememberSaveableStateHolder()
    val density = LocalDensity.current
    // Chosen once, as the move's target is set: the number's and the glyph's arc on the host's path.
    val bounds = remember(host) {
        BoundsTransform { initial, target ->
            (stageMotion(host.targetState, host.gesture).path ?: DayPath.OPEN).numberFlight.spec(initial, target)
        }
    }
    val cellDay = cellFlightDay(
        target = backHeading(to, host.gestureDay),
        current = dayOnScreen(host.currentState, host.targetState),
        sheetDay = sheetDay,
    )
    val handingOff = sheetHandingOff(to, host.gestureDay)
    val transform: AnimatedContentTransitionScope<DayStage>.() -> ContentTransform = {
        stageTransform(targetState, host.gesture, animate, density)
    }
    SharedTransitionLayout(modifier) {
        val shared = this
        // Two layers on the one transition, each stage in its own, the days' over the page's, as
        // one AnimatedContent drew them. A day going home must let a touch on to the page under it
        // ([daysPassTouches]), and only a layout's siblings can share one: AnimatedContent's own
        // stage layouts take no modifier, so each kind of stage gets a layer whose root does.
        Box {
            transition.AnimatedContent(Modifier.fillMaxSize(), transform, contentKey = ::stageKey) { stage ->
                if (stage == DayStage.Main) {
                    val flights = stageFlights(shared, bounds, animate, cellDay, stage)
                    Box(Modifier.fillMaxSize().stageTouches(stageTouch(stage, to))) {
                        saved.SaveableStateProvider(MAIN_PAGE) { main(flights) }
                        // Over the page and under the day that covers it (H3).
                        sheet(flights, handingOff)
                    }
                }
            }
            transition.AnimatedContent(
                Modifier.fillMaxSize().then(if (daysPassTouches(to)) Modifier.sharesTouches() else Modifier),
                transform,
                contentKey = ::stageKey,
            ) { stage ->
                if (stage is DayStage.Day) {
                    val flights = stageFlights(shared, bounds, animate, cellDay, stage)
                    val touch = stageTouch(stage, to)
                    Box(Modifier.fillMaxSize().stageTouches(touch)) {
                        Receding(recedes = animate && host.gesture) { day(stage, flights) }
                        if (touch == StageTouch.PASSES) TouchShield()
                    }
                }
            }
        }
    }
}

/** [stage]'s [DayFlights] in this stage's scope, flown on [bounds], its cell's keys on [cellDay]'s. */
@Composable
private fun AnimatedContentScope.stageFlights(
    shared: SharedTransitionScope,
    bounds: BoundsTransform,
    animate: Boolean,
    cellDay: OpenDayKey?,
    stage: DayStage,
): DayFlights {
    val entrance = dayEntrance(stage)
    return remember(this, cellDay, animate, entrance) { DayFlights(shared, this, bounds, animate, cellDay, entrance) }
}

/**
 * [stageMotion] as the AnimatedContent's transform: the day always over the
 * page; on a back [gesture] the day also shrinks, pivot at its centre (B1);
 * the sheet's hand-off keeps the page, its sheet and its scrim as they are
 * under the day until the move ends (H3); cuts with «Quitar animaciones».
 */
private fun AnimatedContentTransitionScope<DayStage>.stageTransform(
    to: DayStage,
    gesture: Boolean,
    animate: Boolean,
    density: Density,
): ContentTransform {
    val motion = stageMotion(to, gesture).takeIf { animate }
    val rise = with(density) { (motion?.riseDp ?: 0f).dp.roundToPx() }
    val enter = motion?.enter?.let { timing ->
        val fade = fadeIn(timing.tween())
        if (rise == 0) fade else fade + slideInVertically(timing.tween()) { rise }
    } ?: EnterTransition.None
    val fade = motion?.exit?.let { fadeOut(it.tween()) } ?: ExitTransition.None
    val exit = when {
        motion?.holdsPage == true -> ExitTransition.KeepUntilTransitionsFinished
        else -> motion?.let { m -> m.recede?.let { fade + scaleOut(it.tween(), targetScale = m.recedeScale) } } ?: fade
    }
    return ContentTransform(enter, exit, if (to is DayStage.Main) -1f else 1f, null)
}

/**
 * The open day while a back gesture takes it home ([recedes]; abrir-dia B1,
 * the neutral stand-in for the platform's back preview): its corners round to
 * 28 dp on the recession's curve and a grey edge and a soft shadow come in
 * over the first 5 %, all seeked with the rest; its scale and fade are the
 * exit's. Otherwise the same box with nothing on it. Off the gesture each
 * animation snaps, so the open's 400 ms and the arrow's 300 ms keep their
 * length: a 750 ms tween standing still would still stretch the transition.
 */
@Composable
private fun AnimatedVisibilityScope.Receding(recedes: Boolean, content: @Composable () -> Unit) {
    val corner by transition.animateFloat(
        transitionSpec = { recessionSpec(recedes && targetState == EnterExitState.PostExit, GestureBack.recede) },
        label = "corner",
    ) { if (recedes && it == EnterExitState.PostExit) GestureBack.CORNER_DP else 0f }
    val edge by transition.animateFloat(
        transitionSpec = { recessionSpec(recedes && targetState == EnterExitState.PostExit, GestureBack.edgeIn) },
        label = "edge",
    ) { if (recedes && it == EnterExitState.PostExit) 1f else 0f }
    val shape = RoundedCornerShape(corner.dp)
    Box(
        Modifier
            .fillMaxSize()
            .then(if (edge > 0f) Modifier.recedingEdge(shape) { edge } else Modifier)
            .then(if (corner > 0f) Modifier.clip(shape) else Modifier),
    ) {
        content()
    }
}

/** [timing] while the day recedes under a gesture ([receding]), else a snap that adds no length to the move. */
private fun recessionSpec(receding: Boolean, timing: Timing): FiniteAnimationSpec<Float> =
    if (receding) timing.tween() else snap()

/** B1's soft shadow and grey edge around [shape], at [edge] of their strength (the preview's, anim.js:403). */
private fun Modifier.recedingEdge(shape: Shape, edge: () -> Float): Modifier =
    dropShadow(shape) {
        radius = GestureBack.SHADOW_BLUR_DP.dp.toPx()
        offset = Offset(0f, GestureBack.SHADOW_OFFSET_DP.dp.toPx())
        color = GestureBack.SHADOW_COLOR
        alpha = GestureBack.SHADOW_ALPHA * edge()
    }.dropShadow(shape) {
        spread = GestureBack.EDGE_DP.dp.toPx()
        color = GestureBack.EDGE_GREY
        alpha = GestureBack.EDGE_ALPHA * edge()
    }

/**
 * A stage's [touch] rule ([stageTouch]) on its box. One that does not take
 * touches is hidden from TalkBack. One that [StageTouch.SWALLOWS] them spends
 * every touch on it before it reaches anything. One that [StageTouch.PASSES]
 * them spends none: its [TouchShield] keeps them from its controls, and its
 * layer's [sharesTouches] sends them on to the page.
 */
private fun Modifier.stageTouches(touch: StageTouch): Modifier = when (touch) {
    StageTouch.TAKES -> this
    StageTouch.PASSES -> clearAndSetSemantics {}
    StageTouch.SWALLOWS -> clearAndSetSemantics {}
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
}

/**
 * A touch target that does nothing with a touch and never consumes one, so
 * anything else the touch reaches sees it as it came. Hit, it keeps the
 * layouts under it from the touch, unless it [shares] it with them.
 * `sharePointerInputWithSiblings` acts at the level of the layout it is on:
 * that layout's own siblings, never a parent's.
 */
internal class TouchThrough(var shares: Boolean) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings(): Boolean = shares
}

private data class TouchThroughElement(val shares: Boolean) : ModifierNodeElement<TouchThrough>() {
    override fun create() = TouchThrough(shares)

    override fun update(node: TouchThrough) {
        node.shares = shares
    }
}

/** On the days' layer while it [daysPassTouches]: each touch on it also reaches the page's layer under it. */
private fun Modifier.sharesTouches(): Modifier = this then TouchThroughElement(shares = true)

/**
 * Over a day that [StageTouch.PASSES] touches, above its content: the touch
 * hits this and none of the day's controls under it, and nothing consumes it,
 * so the page under the day's layer gets it as it came ([sharesTouches]).
 */
@Composable
private fun BoxScope.TouchShield() {
    Box(Modifier.matchParentSize().then(TouchThroughElement(shares = false)))
}
