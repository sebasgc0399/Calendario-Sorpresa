package com.calendariosorpresas.app.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.ArrowBack
import com.calendariosorpresas.app.ui.almanac.DayFlightKey
import com.calendariosorpresas.app.ui.almanac.DayPath
import com.calendariosorpresas.app.ui.almanac.GridOpen
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.OpenedDays
import com.calendariosorpresas.app.ui.almanac.SheetHandOff
import com.calendariosorpresas.app.ui.almanac.SpringMotion
import com.calendariosorpresas.app.ui.almanac.Timing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import java.time.LocalDate

/*
 * The day as a destination inside the calendar's own window (abrir-dia; T5's
 * map, §1): the page (Main) or one day over it, full screen. Shared bounds do
 * not cross windows, so the day left its Dialog for this host: hand-built, as
 * the app has no navigation library, with one SharedTransitionLayout, a
 * SeekableTransitionState of the stage and an AnimatedContent on its
 * transition. The open day's key (CalendarScreen's openDayKey, saved across a
 * configuration change) stays the source of truth: the stage follows it.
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

/** The transition the host moves: its states and its two ways of moving, as [SeekableTransitionState] has them. */
internal interface StageMover {
    val currentState: DayStage
    val targetState: DayStage

    suspend fun snapTo(stage: DayStage)

    suspend fun animateTo(stage: DayStage)
}

/**
 * Moves [mover] to [to] ([dayMove]) and, once it is there, tells [landed]
 * when [to] is a day (abrir-dia O6, the first open's `CONFIRM`). The host
 * runs it in an effect keyed on [to], so a newer target cancels a move still
 * running: a back during the open's flight, or a reopen during the back's
 * tail. An overtaken move never lands (the album's overtaken leave, L31).
 */
internal suspend fun driveStage(mover: StageMover, to: DayStage, animate: Boolean, landed: (DayStage.Day) -> Unit) {
    when (dayMove(mover.currentState, mover.targetState, to, animate)) {
        DayMove.STAY -> Unit
        DayMove.SNAP -> mover.snapTo(to)
        DayMove.ANIMATE -> mover.animateTo(to)
    }
    if (to is DayStage.Day) landed(to)
}

/** The host's transition, kept by the calendar page: it starts on the page; a restored day snaps in. */
@Stable
internal class DayHost : StageMover {
    val state = SeekableTransitionState<DayStage>(DayStage.Main)

    override val currentState: DayStage get() = state.currentState

    override val targetState: DayStage get() = state.targetState

    /** [dayCoversPage] for the transition as it is. */
    val coversPage: Boolean get() = dayCoversPage(state.currentState, state.targetState)

    override suspend fun snapTo(stage: DayStage) = state.snapTo(stage)

    override suspend fun animateTo(stage: DayStage) = state.animateTo(stage)
}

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
 * a rise of [riseDp] when not 0), the leaving stage's [exit] (a fade), and the
 * number's and glyph's [path]; null: a cut, or no flight.
 */
internal data class StageMotion(val enter: Timing?, val exit: Timing?, val riseDp: Float, val path: DayPath?)

/**
 * How the host moves to [to]. An open (abrir-dia §1): Main fades out in 90 ms
 * (O4) and the day rises 24 dp and fades in from R + 100 (O5) while the
 * number flies 400 ms on the arc (O3); the sheet's day takes the sheet's path
 * (sorpresa H4). The back, by the arrow or a 3-button or keyboard back
 * (abrir-dia §3), is a fade-through: the day fades out in 90 ms (A2), Main
 * fades in from 90 ms over 210 (A4), and the number goes home on the same arc
 * in 300 ms, decelerating (A3). The predictive back's seek is unit C2's.
 */
internal fun stageMotion(to: DayStage): StageMotion = when (to) {
    is DayStage.Day -> StageMotion(
        enter = GridOpen.dayEnter,
        exit = GridOpen.mainExit,
        riseDp = GridOpen.RISE_DP,
        path = if (to.source == DaySource.SHEET) DayPath.SHEET else DayPath.OPEN,
    )
    DayStage.Main -> StageMotion(enter = ArrowBack.mainEnter, exit = ArrowBack.dayExit, riseDp = 0f, path = DayPath.ARROW)
}

/**
 * Whether [day]'s landing gives `CONFIRM` (abrir-dia O6): only for «El que
 * abro», the first time [person] opens it ([OpenedDays.markOpened], written
 * here, at the landing). The builder's day keeps the roulette's haptics.
 */
internal fun landingConfirms(day: DayStage.Day, date: LocalDate, person: String, opened: OpenedDays): Boolean =
    !day.key.isBuilder && opened.markOpened(person, day.key.calendarId, date)

/**
 * The flights of one stage's content: [flies] puts a shared-bounds key on a
 * number or a glyph (abrir-dia O3 and "A seen day"), flown on the arc of the
 * path the host takes ([stageMotion]); with «Quitar animaciones» nothing
 * flies. On the page, [cell] gives the keys only to the cell of [cellDay]
 * ([cellFlightDay]).
 */
@Stable
internal class DayFlights(
    private val shared: SharedTransitionScope,
    private val visibility: AnimatedVisibilityScope,
    private val bounds: BoundsTransform,
    private val enabled: Boolean,
    val cellDay: OpenDayKey?,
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
}

/** The page's saved state while a day covers it, under this key. */
private const val MAIN_PAGE = "main"

/**
 * The calendar page ([main]) and, over it, the open day ([day]), in one
 * window, each given its [DayFlights]. [host] goes to [to]; [onLanded] runs
 * once it settles on a day, and [onBack] when the system back closes it (as
 * the day's arrow does). The page is disposed while a day covers it: its
 * saveable state is kept, and its scroll state is the caller's.
 *
 * Rule for [main]: a write the page awaits (a save whose failure the page
 * says, or takes back) must live above this host, its state and the scope it
 * runs in both: a scope remembered on the page is cancelled once a day lands,
 * and the write's answer with it. CalendarScreen holds them for «Ya me pagó»
 * and the builder's colors.
 *
 * [sheet]: the waiting sheet's slot over the page (unit D1 brings it into
 * this window), in the same shared-transition scope; while it is up with
 * [sheetDay], that day's cell holds no keys.
 */
@Composable
internal fun DayDestination(
    host: DayHost,
    to: DayStage,
    onLanded: (DayStage.Day) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sheetDay: OpenDayKey? = null,
    sheet: @Composable SharedTransitionScope.() -> Unit = {},
    main: @Composable (DayFlights) -> Unit,
    day: @Composable (DayStage.Day, DayFlights) -> Unit,
) {
    val animate = animatorsEnabled()
    val landed by rememberUpdatedState(onLanded)
    LaunchedEffect(host, to) { driveStage(host, to, animate) { landed(it) } }
    // The day's own back, composed before its content: anything the day composes later gets the back first.
    BackHandler(enabled = to is DayStage.Day, onBack = onBack)
    val transition = rememberTransition(host.state, label = "day")
    val saved = rememberSaveableStateHolder()
    val density = LocalDensity.current
    // Chosen once, as the move's target is set: the number's and the glyph's arc on the host's path.
    val bounds = remember(host) {
        BoundsTransform { initial, target -> (stageMotion(host.targetState).path ?: DayPath.OPEN).numberFlight.spec(initial, target) }
    }
    val cellDay = cellFlightDay(target = to, current = dayOnScreen(host.currentState, host.targetState), sheetDay = sheetDay)
    SharedTransitionLayout(modifier) {
        transition.AnimatedContent(
            transitionSpec = { stageTransform(targetState, animate, density) },
            contentKey = ::stageKey,
        ) { stage ->
            val shared = this@SharedTransitionLayout
            val flights = remember(this, cellDay, animate) { DayFlights(shared, this, bounds, animate, cellDay) }
            Box(
                Modifier
                    .fillMaxSize()
                    .leaving(!takesTouches(stage, to)),
            ) {
                when (stage) {
                    DayStage.Main -> saved.SaveableStateProvider(MAIN_PAGE) { main(flights) }
                    is DayStage.Day -> day(stage, flights)
                }
            }
        }
        sheet()
    }
}

/** [stageMotion] as the AnimatedContent's transform: the day always over the page; cuts with «Quitar animaciones». */
private fun stageTransform(to: DayStage, animate: Boolean, density: Density): ContentTransform {
    val motion = stageMotion(to).takeIf { animate }
    val rise = with(density) { (motion?.riseDp ?: 0f).dp.roundToPx() }
    val enter = motion?.enter?.let { timing ->
        val fade = fadeIn(timing.tween())
        if (rise == 0) fade else fade + slideInVertically(timing.tween()) { rise }
    } ?: EnterTransition.None
    val exit = motion?.exit?.let { fadeOut(it.tween()) } ?: ExitTransition.None
    return ContentTransform(enter, exit, if (to is DayStage.Main) -1f else 1f, null)
}

/** A stage on its way out: hidden from TalkBack, and every touch on it is spent before it reaches anything. */
private fun Modifier.leaving(leaving: Boolean): Modifier = if (!leaving) {
    this
} else {
    clearAndSetSemantics {}
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
}
