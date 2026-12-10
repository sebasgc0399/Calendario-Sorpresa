package com.calendariosorpresas.app.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled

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

/** The page's saved state while a day covers it, under this key. */
private const val MAIN_PAGE = "main"

/**
 * The calendar page ([main]) and, over it, the open day ([day]), in one
 * window. [host] goes to [to]; [onLanded] runs once it settles on a day, and
 * [onBack] when the system back closes it (as the day's arrow does). The page
 * is disposed while a day covers it: its saveable state is kept, and its
 * scroll state is the caller's.
 */
@Composable
internal fun DayDestination(
    host: DayHost,
    to: DayStage,
    onLanded: (DayStage.Day) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    main: @Composable () -> Unit,
    day: @Composable (DayStage.Day) -> Unit,
) {
    val animate = animatorsEnabled()
    val landed by rememberUpdatedState(onLanded)
    LaunchedEffect(host, to) { driveStage(host, to, animate) { landed(it) } }
    // The day's own back, composed before its content: anything the day composes later gets the back first.
    BackHandler(enabled = to is DayStage.Day, onBack = onBack)
    val transition = rememberTransition(host.state, label = "day")
    val saved = rememberSaveableStateHolder()
    SharedTransitionLayout(modifier) {
        transition.AnimatedContent(
            transitionSpec = {
                // The day over the page, both ways.
                ContentTransform(EnterTransition.None, ExitTransition.None, if (targetState is DayStage.Main) -1f else 1f, null)
            },
            contentKey = ::stageKey,
        ) { stage ->
            Box(
                Modifier
                    .fillMaxSize()
                    .leaving(!takesTouches(stage, to)),
            ) {
                when (stage) {
                    DayStage.Main -> saved.SaveableStateProvider(MAIN_PAGE) { main() }
                    is DayStage.Day -> day(stage)
                }
            }
        }
    }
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
