package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.calendariosorpresas.app.account.AccountAction
import com.calendariosorpresas.app.account.BuiltCalendar
import com.calendariosorpresas.app.couple.CoupleSetup
import com.calendariosorpresas.app.couple.CreditCard
import com.calendariosorpresas.app.couple.DebtCard
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.LedgerPanel
import com.calendariosorpresas.app.couple.PaidFlow
import com.calendariosorpresas.app.couple.PairedMoments
import com.calendariosorpresas.app.couple.buildBlockedNotice
import com.calendariosorpresas.app.couple.debtCardMarks
import com.calendariosorpresas.app.couple.debtXDates
import com.calendariosorpresas.app.couple.holdsPairingScreen
import com.calendariosorpresas.app.couple.rememberLedgerWatch
import com.calendariosorpresas.app.notifications.WaitingSurprise
import com.calendariosorpresas.app.notifications.WaitingSurpriseSheet
import com.calendariosorpresas.app.notifications.rememberWaitingSurprise
import com.calendariosorpresas.app.notifications.waitingSheetDue
import com.calendariosorpresas.app.sound.AppSound
import com.calendariosorpresas.app.sound.AppSounds
import com.calendariosorpresas.app.surprises.DayArrival
import com.calendariosorpresas.app.surprises.DayOpening
import com.calendariosorpresas.app.surprises.DayReadCache
import com.calendariosorpresas.app.surprises.DayScreen
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.sheetContent
import com.calendariosorpresas.app.surprises.glyph
import com.calendariosorpresas.app.surprises.hasPassed
import com.calendariosorpresas.app.surprises.isClosedForFilling
import com.calendariosorpresas.app.ui.RETRY_TEXT
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.StateBlock
import com.calendariosorpresas.app.ui.StateKind
import com.calendariosorpresas.app.ui.almanac.AlmanacSheet
import com.calendariosorpresas.app.ui.almanac.DailyRitual
import com.calendariosorpresas.app.ui.almanac.DayFlightKey
import com.calendariosorpresas.app.ui.almanac.DebtCardKeeper
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.LockGlyph
import com.calendariosorpresas.app.ui.almanac.MarkIds
import com.calendariosorpresas.app.ui.almanac.MarkInk
import com.calendariosorpresas.app.ui.almanac.MarkQueue
import com.calendariosorpresas.app.ui.almanac.MarkSurface
import com.calendariosorpresas.app.ui.almanac.MotionClock
import com.calendariosorpresas.app.ui.almanac.OpenedDays
import com.calendariosorpresas.app.ui.almanac.PENCIL_READ_MS
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PencilEasing
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.almanac.PencilSeen
import com.calendariosorpresas.app.ui.almanac.PendingMark
import com.calendariosorpresas.app.ui.almanac.PressVeilMotion
import com.calendariosorpresas.app.ui.almanac.RitualSeen
import com.calendariosorpresas.app.ui.almanac.RitualTiming
import com.calendariosorpresas.app.ui.almanac.SheetCard
import com.calendariosorpresas.app.ui.almanac.TornSheet
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.markInView
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import com.calendariosorpresas.app.ui.almanac.ritualPlan
import com.calendariosorpresas.app.ui.almanac.ritualRuns
import com.calendariosorpresas.app.ui.almanac.tearFor
import com.calendariosorpresas.app.ui.almanac.tearsAtCut
import com.calendariosorpresas.app.ui.almanac.TodayCircle
import com.calendariosorpresas.app.ui.almanac.TodayOval
import com.calendariosorpresas.app.ui.almanac.rememberPencilPaths
import com.calendariosorpresas.app.ui.almanac.todayOval
import com.calendariosorpresas.app.ui.almanac.tornCount
import com.calendariosorpresas.app.ui.almanac.xWaiting
import com.calendariosorpresas.app.ui.rememberPaletteChoice
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.CalendarioTheme
import com.calendariosorpresas.app.ui.theme.DisplayTitle
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.lineInEm
import com.calendariosorpresas.app.ui.theme.paletteById
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.semantics.Role as SemanticsRole

private const val DEFAULT_TITLE = "Calendario de Sorpresas"

private val spanish = Locale.forLanguageTag("es")
private val dayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", spanish)
private val monthNameFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

/** The tabs, in the boards' order (Main, Cal-Armo): opening first; only the roles the user has show up. */
internal val roleLabels = listOf(Role.RECIPIENT to "El que abro", Role.BUILDER to "El que armo")

/** The builder's line on the countdown's sheet (board Cal-Armo; its phrases are answer 65's). */
private const val BUILDER_HINT = "Tú lo armas: ves todos los días"

/** Monday-first weekday header: initial and full name for screen readers. */
private val weekdays = listOf(
    "L" to "lunes",
    "M" to "martes",
    "X" to "miércoles",
    "J" to "jueves",
    "V" to "viernes",
    "S" to "sábado",
    "D" to "domingo",
)

internal sealed interface ScreenState {
    data object Loading : ScreenState

    /**
     * The calendars could not load; [before]: what was shown until then, which
     * stays on the page and which an open day keeps showing.
     */
    data class Error(val before: Ready?) : ScreenState

    /**
     * At most one calendar per role: the one [currentAt] picks. [all]: every
     * calendar of the user, for the album. [provisional]: from the phone's
     * cache, not yet confirmed by the server, so a calendar may still be
     * missing (see [loadVerdict]).
     */
    data class Ready(
        val shown: Map<Role, LoadedCalendar>,
        val all: UserCalendars,
        val provisional: Boolean,
    ) : ScreenState
}

/** The calendars' failure, as the page has always said it. */
internal const val CALENDAR_LOAD_FAILED = "No se pudo cargar el calendario."

/** What the calendar page shows for its [ScreenState] (UX batch S4, K10). */
internal enum class CalendarPage {
    /** The countdown's sheet and the grid as a skeleton, while the calendars load. */
    SKELETON,

    /** The failure in a StateBlock with «Reintentar»: no calendar was on the page before it. */
    FAILED,

    /** The calendars, or the pairing screens when there is none. */
    CALENDARS,

    /** The calendars shown before a failure, with the failure as a status line. */
    CALENDARS_FAILED,
}

/**
 * The calendars on the page: the loaded ones, or, while a failure passes, the
 * ones shown before it, when there were any; null while loading.
 */
internal fun calendarsOnScreen(state: ScreenState): ScreenState.Ready? = when (state) {
    ScreenState.Loading -> null
    is ScreenState.Error -> state.before?.takeIf { it.shown.isNotEmpty() }
    is ScreenState.Ready -> state
}

internal fun calendarPage(state: ScreenState): CalendarPage = when (state) {
    ScreenState.Loading -> CalendarPage.SKELETON
    is ScreenState.Error -> if (calendarsOnScreen(state) != null) CalendarPage.CALENDARS_FAILED else CalendarPage.FAILED
    is ScreenState.Ready -> CalendarPage.CALENDARS
}

/** A failure from [state]: it keeps what showed before it, after a failed «Reintentar» too. */
internal fun failedFrom(state: ScreenState): ScreenState.Error = when (state) {
    is ScreenState.Error -> state
    is ScreenState.Ready -> ScreenState.Error(before = state)
    ScreenState.Loading -> ScreenState.Error(before = null)
}

/**
 * The page as «Reintentar» leaves it, while the calendars load again: the
 * skeleton, unless calendars stay on the page meanwhile (with their failure
 * line until the new answer replaces them).
 */
internal fun retriedState(state: ScreenState): ScreenState =
    if (calendarsOnScreen(state) != null) state else ScreenState.Loading

/** The day whose surprise is open, with what the surprise dialog may need. */
private data class OpenDay(val calendarId: String, val day: CalendarDay, val isBuilder: Boolean)

/**
 * What of the open day survives a configuration change (font size, dark mode,
 * locale): its ids. The day itself is found again among the loaded days.
 */
internal data class OpenDayKey(val calendarId: String, val dayId: String, val isBuilder: Boolean)

/** The saved form: Firestore ids hold no "/", so it separates the parts. */
internal fun encodeOpenDay(key: OpenDayKey): String =
    listOf(key.calendarId, key.dayId, if (key.isBuilder) "B" else "R").joinToString("/")

/** The key back from its saved form; anything else reads as no open day. */
internal fun decodeOpenDay(saved: String): OpenDayKey? {
    val parts = saved.split("/")
    if (parts.size != 3 || parts[0].isEmpty() || parts[1].isEmpty()) return null
    val isBuilder = when (parts[2]) {
        "B" -> true
        "R" -> false
        else -> return null
    }
    return OpenDayKey(parts[0], parts[1], isBuilder)
}

/** The open day among the shown calendars' days ([daysByCalendar], by calendar id), or null when gone. */
internal fun findOpenDay(key: OpenDayKey, daysByCalendar: Map<String, List<CalendarDay>>): CalendarDay? =
    daysByCalendar[key.calendarId]?.firstOrNull { it.id == key.dayId }

/**
 * Where the open day is looked for ([findOpenDay]), by calendar id: the calendars [ready] shows;
 * while an error passes, those shown before it ([beforeError]), so the dialog keeps the day it
 * showed, with its draft; null while loading.
 */
internal fun openDayCalendars(
    ready: Collection<LoadedCalendar>?,
    beforeError: Collection<LoadedCalendar>?,
): Map<String, List<CalendarDay>>? = (ready ?: beforeError)?.associate { it.calendar.id to it.days }

/** Home for a signed-in user: the month grid of the calendar they build or open. */
@Composable
fun CalendarScreen(user: FirebaseUser, modifier: Modifier = Modifier) {
    var state by remember(user.uid) { mutableStateOf<ScreenState>(ScreenState.Loading) }
    var chosenRole by rememberSaveable(user.uid) { mutableStateOf<Role?>(null) }
    // The open day survives a configuration change as its ids (an editor's draft with it).
    var openDayKey by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    // Where the open day came from; a day brought back by a configuration change snaps in.
    var openSource by remember(user.uid) { mutableStateOf(if (openDayKey != null) DaySource.RESTORED else DaySource.GRID) }
    // The sheet's open switches to «El que abro» once the day covers the page, not under the sheet.
    var roleAfterCover by rememberSaveable(user.uid) { mutableStateOf<Role?>(null) }
    // The page and the open day over it, in this one window (DayDestination).
    val dayHost = remember(user.uid) { DayHost() }
    // One read per day, shared by the cell's touch-down, the waiting sheet and the day (U1).
    val dayReads = remember(user.uid) { DayReadCache.signedIn(user.uid) }
    // The open day's landing and its content in, the later of which confirms (abrir-dia W6).
    val dayArrival = remember(user.uid) { DayArrival<OpenDayKey>() }
    var notice by remember { mutableStateOf<String?>(null) }
    // The builder's palette choices by calendar id, shown before any reload.
    var chosenPalettes by remember(user.uid) { mutableStateOf(emptyMap<String, String>()) }
    val now by rememberMinuteClock()
    var reloads by remember { mutableIntStateOf(0) }
    var albumOpen by rememberSaveable(user.uid) { mutableStateOf(false) }

    // The cache shows at once, marked as provisional; the server's answer
    // replaces it. Creating the missing calendars waits for the server's
    // complete list and runs beside the screen: the listener shows each new one.
    LaunchedEffect(user.uid, reloads) {
        val effect = this
        var creationStarted = false
        try {
            userCalendarUpdates(user.uid).collectLatest { update ->
                val now = Instant.now()
                val found = Role.entries.any { update.calendars.of(it).isNotEmpty() }
                val verdict = loadVerdict(calendarsFound = found, fromCache = update.fromCache)
                if (verdict.mayWrite && !creationStarted) {
                    creationStarted = true
                    effect.launch { createOwnCalendars(user.uid, update.calendars.building, now) }
                }
                if (verdict == LoadVerdict.KEEP_LOADING) return@collectLatest
                state = ScreenState.Ready(
                    shown = loadShownCalendars(update.calendars, now, verdict, update.unconfirmed),
                    all = update.calendars,
                    provisional = verdict == LoadVerdict.PROVISIONAL,
                )
            }
        } catch (e: FirebaseFirestoreException) {
            Log.w("CalendarScreen", "Could not load the calendars", e)
            state = failedFrom(state)
        }
    }

    // The calendars on the page: while a failure passes, the ones shown before it stay (UX S4).
    val onScreen = calendarsOnScreen(state)
    val shown = onScreen?.shown.orEmpty()
    val openKey = openDayKey?.let(::decodeOpenDay)
    // Where a day is looked for: the shown calendars, or those shown before a passing error.
    val dayCalendars = (state as? ScreenState.Ready)?.shown?.values ?: (state as? ScreenState.Error)?.before?.shown?.values
    val daysByCalendar = openDayCalendars(
        ready = (state as? ScreenState.Ready)?.shown?.values,
        beforeError = (state as? ScreenState.Error)?.before?.shown?.values,
    )
    val openDay = openKey?.let { key ->
        daysByCalendar
            ?.let { findOpenDay(key, it) }
            ?.let { OpenDay(key.calendarId, it, key.isBuilder) }
    }
    // The open day's calendar, from where the day itself was found.
    val openCalendar = openDay?.let { open -> dayCalendars?.firstOrNull { it.calendar.id == open.calendarId }?.calendar }
    // Once the calendars are in, a saved day that is gone closes quietly; never while
    // loading, nor while an error passes (the day shown before it stays, with its draft).
    val openDayGone = openDayKey != null && openDay == null && state is ScreenState.Ready
    LaunchedEffect(openDayGone) {
        if (openDayGone) {
            dayArrival.left()
            openDayKey = null
        }
    }
    // Opening is the daily ritual, so it comes first when the user has both.
    val role = chosenRole?.takeIf { it in shown } ?: listOf(Role.RECIPIENT, Role.BUILDER).firstOrNull { it in shown }
    val current = role?.let { shown[it] }
    // A calendar's colors, by its id, as its builder chose them (shown before any reload). The
    // page keeps the shown tab's and a day has its own (stagePalette): the sheet's day may be
    // the other role's.
    fun paletteOf(calendarId: String?): String? =
        dayCalendars?.firstOrNull { it.calendar.id == calendarId }?.calendar?.let { chosenPalettes[it.id] ?: it.palette }

    // The third X (answers 27-28 and 45): a member who owes cannot open a day
    // they have not seen yet, nor build. firestore.rules enforce it; this only
    // explains a tap. The days already seen still open (debtBlocksDay), so the
    // seen marks are read for either role, again each minute while owing: the
    // partner may open a day meanwhile. The recipient's grid shows a surprise's
    // type only on the days they opened (board Main), so for them the seen
    // marks are read always, and again when the surprise dialog closes
    // ([fillReads]): they may have just opened one.
    val ledgerWatch = rememberLedgerWatch(user.uid, reloads)
    val ledger = ledgerWatch.ledger
    // The couple's birthdays and anniversaries mark the special days (U2.2), from the ledger's listener.
    val coupleDates = ledger?.dates ?: CoupleDates.NONE
    val owesDebt = ledger?.owes(user.uid) == true
    // No countdown while either member owes, so no sheet tears while it is hidden.
    val countdownHidden = coupleOwes(ledger, user.uid)
    val owingCalendarId = current?.calendar?.id?.takeIf { owesDebt }
    val openingCalendarId = current?.calendar?.id?.takeIf { role == Role.RECIPIENT }
    var fillReads by remember { mutableIntStateOf(0) }
    val seenCalendarId = owingCalendarId ?: openingCalendarId
    val loadedSeenDays by produceState<SeenDays?>(null, seenCalendarId, now.takeIf { owesDebt }, fillReads) {
        value = seenCalendarId?.let { id ->
            val ids = try {
                loadSeenDayIds(id)
            } catch (e: FirebaseFirestoreException) {
                Log.w("CalendarScreen", "Could not load the seen days", e)
                emptySet()
            }
            SeenDays(id, ids)
        }
    }
    val seenDayIds = seenDaysFor(loadedSeenDays, owingCalendarId)
    // The days the recipient opened, the only ones whose type their grid reads and shows.
    val openedDayIds = seenDaysFor(loadedSeenDays, openingCalendarId)

    // The calendars whose month has ended (requirement 11), from both sides.
    val album = onScreen?.all?.let { albumEntries(it, now) }.orEmpty()
    val albumShown = albumOpen && album.isNotEmpty()

    // The page's motion, on this device and per person: today's ritual at the
    // day's first open (ritual SPEC), and the pencil marks not seen drawn yet
    // (x-lapiz). With "Quitar animaciones" there is no ritual and every mark is
    // whole. It waits while the album covers the page.
    val context = LocalContext.current
    val pencilSeen = remember { PencilSeen.of(context) }
    val ritualSeen = remember { RitualSeen.of(context) }
    // Each day's first open, which lands with CONFIRM (abrir-dia O6).
    val openedDays = remember { OpenedDays.of(context) }
    // P5 keeps the pairing screen up over the couple's calendars until it has played (P5-A2):
    // due on a start after the partner joined while this phone waited, or held from its t0.
    val pairedMoments = remember { PairedMoments.of(context) }
    var momentHeld by remember(user.uid) { mutableStateOf(false) }
    var momentReleased by remember(user.uid) { mutableStateOf(false) }
    val momentDue = ledger?.coupleId?.let(pairedMoments::playsOnStart) == true
    val holdsPairing = holdsPairingScreen(due = momentDue, held = momentHeld, released = momentReleased)
    val haptics = rememberHaptics()
    val calendarId = current?.calendar?.id
    val today = current?.calendar?.let { now.atZone(it.timeZone).toLocalDate() }
    // Not under P5: the page's ritual waits for the calendar it plays on.
    val ritual = remember(user.uid, today, holdsPairing) {
        DailyRitual(
            runs = today != null && !holdsPairing && animatorsEnabled() && ritualRuns(ritualSeen.lastRitual(user.uid), today),
            tear = today?.let(::tearFor),
        )
    }
    val marks = remember(user.uid, calendarId, today) { MarkQueue(user.uid, pencilSeen, animatorsEnabled()) }
    val lastCount = remember(user.uid, calendarId, today) { calendarId?.let { ritualSeen.lastCount(user.uid, it) } }

    // The debt card's X by the days they were earned: the debtor's days that
    // cost an X up to the debt's opening, which the third X opened; a grace
    // month's empty days cost none ([xDays]).
    val building = onScreen?.all?.building.orEmpty()
    // A calendar for one of the couple's own dates follows its rename until its month
    // ends (answer 108): the builder rewrites the titles of their own, decided again on
    // each load and each change of the names ([calendarRetitles]), only once neither the
    // calendars nor the names come from the cache, so a stale cache never writes an old
    // name. Each title goes out once while the page lives ([unsentRetitles]). The
    // partner's app catches up on its next load.
    val namesConfirmed = (state as? ScreenState.Ready)?.provisional == false && ledger?.fromCache == false
    val retitles = if (namesConfirmed) calendarRetitles(user.uid, building, coupleDates, now) else emptyList()
    val lastSentTitles = remember(user.uid) { mutableMapOf<String, String>() }
    LaunchedEffect(retitles) { retitleCalendars(unsentRetitles(retitles, lastSentTitles)) }
    val debtKey = ledger?.takeIf { owesDebt }?.let {
        DebtKey(it.debts[user.uid]?.since, debtCardMarks(it.xCount(user.uid)), building.map(Calendar::id))
    }
    val loadedDebtDates by produceState<DebtDates?>(null, debtKey) {
        value = debtKey?.let { loadDebtDates(it, building) }
    }
    val debtDates = loadedDebtDates?.takeIf { it.key == debtKey }
    // The page waits this long for its data, the server's word on a debt included,
    // each time it is composed: after a configuration change too, so its motion's
    // t = 0 never comes before the ledger, the seen days and the debt's dates
    // (P2-B1). The wait's end is also saved as this process's token
    // ([savedInThisProcess]), for the debt alone ([debtWaited], L70, Q1): after a
    // configuration change, which re-attaches the ledger's listener, an offline
    // debtor's cached debt is trusted at once (no «Tú» 3 → 0 → 3); after a
    // process death it waits again.
    var waitedBy by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    val waited by produceState(false, current != null) {
        if (current != null) {
            delay(MOTION_WAIT_MS)
            value = true
            waitedBy = ThisProcess.token
        }
    }
    // The ledger answers from the phone's cache first, which may still hold a debt
    // paid since: until the server confirms one ledger on this screen, or the wait
    // ends (offline, the cache is trusted), the debt is provisional
    // ([debtProvisional]). Once confirmed it stays so, even if the phone goes
    // offline and the cache answers again, and across a configuration change,
    // which re-attaches the listener so the cache answers first again (L60, N1);
    // not after a process death, when the cache may be stale again: the saved
    // confirmation is this process's token ([savedInThisProcess]).
    var ledgerConfirmedBy by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    val ledgerConfirmed = savedInThisProcess(ledgerConfirmedBy)
    val serverLedger = ledger?.fromCache == false
    LaunchedEffect(serverLedger) { if (serverLedger) ledgerConfirmedBy = ThisProcess.token }
    val provisionalDebt = debtProvisional(owesDebt, ledger?.fromCache == true, ledgerConfirmed, debtWaited(waited, waitedBy))
    // The card's X ([debtCardView]): each place's mark once its dates are in; while
    // they load, the X seen of this very debt whole, the oldest first (A3); while
    // the debt is provisional, none whole nor drawn. «Las X» waits for the rest.
    val debtView = debtCardView(
        marks,
        debtKey?.since,
        debtKey?.marks ?: 0,
        debtDates?.dates,
        user.uid,
        provisionalDebt,
        xCount = ledger?.xCount(user.uid) ?: 0,
    )
    val debtSlots = debtView.slots
    val waitingInk = remember(marks) { MarkInk(PencilDraw.X, drawn = !marks.animate) }
    val seenInk = remember(marks) { MarkInk(PencilDraw.X, drawn = true) }
    val debtInk: (Int) -> MarkInk? = { place ->
        when {
            debtSlots != null -> debtSlots.getOrNull(place)?.let(marks::ink)
            debtPlaceSeen(place, debtView.seen) -> seenInk
            else -> waitingInk
        }
    }
    val unplacedDebtX = debtView.unplaced

    val isBuilderShown = role == Role.BUILDER

    // The shown calendar's day fills (L23): each day's surprise type, for its
    // glyph on the days the recipient opened (board Main), and on the builder's
    // grid whether it is filled (board Cal-Armo). Read beside the page, which never
    // waits for them, and apart from its motion. Kept per calendar and role
    // ([ShownFills], F1): null until that source's first reading is in, so
    // another's never stands in; after a switch back, its last reading shows at
    // once. Read again, the last reading still shown, on a switch, when the
    // surprise dialog closes (the builder may have just filled a day), when a day
    // opens, is left empty or, for the recipient, is opened, and for the
    // recipient when the debt changes. The complete readings are also kept for
    // the process ([FillCache], L69): a page composed again after a
    // configuration change starts from them, so its first switch shows them at
    // once too; signing out clears them.
    val fillSource = current?.let { FillSource(it.calendar.id, isBuilderShown) }
    val fillDays = current?.let { fillDayIds(it, isBuilderShown, now, openedDayIds) }.orEmpty()
    val keptFills = remember(user.uid) { FillCache.process.screen(user.uid) }
    val loadedFills by produceState(keptFills.first, fillSource, fillDays, owesDebt && !isBuilderShown, fillReads) {
        fillSource?.let { source ->
            val reading = loadDayFillReading(source.calendarId, fillDays)
            keptFills.keep(source, reading)
            value = value.with(source, reading)
        }
    }
    val fills = loadedFills.of(fillSource)

    val unlocking = current?.let { shownCalendar ->
        unlockingToday(shownCalendar, isBuilderShown, now) { gridBlocked(owesDebt, seenDayIds, it) }
    }
    val circleMark = unlocking?.let { PendingMark("ritual/${it.date}", it.date, draw = PencilDraw.CIRCLE, stored = false) }
    val tears = current != null && calendarInfo(countdownSheet(current.calendar, now, coupleDates), isBuilderShown, countdownHidden).sheet != null
    val planned = buildList {
        current?.let { shownCalendar -> gridXMarks(shownCalendar).forEach { add(it to marks.ink(it)) } }
        debtSlots?.filterNotNull()?.forEach { add(it to marks.ink(it)) }
        circleMark?.let { add(it to ritual.circle) }
    }
    val currentRitual by rememberUpdatedState(ritual)
    val motion = rememberUpdatedState(
        MotionInputs(
            ready = motionReady(
                hasCalendar = current != null && !albumShown,
                pairingHeld = holdsPairing,
                // A provisional debt is not an answer yet: the page waits for the server's.
                ledgerAnswered = ledgerWatch.answered && !provisionalDebt,
                owesDebt = owesDebt,
                seenKnown = seenDayIds != null,
                debtDatesKnown = debtDates != null,
                waited = waited,
            ),
            marks = planned,
            tear = tears,
            todayRow = current?.let { shownCalendar -> today?.let { todayRow(shownCalendar.calendar.month(), it) } },
            circleId = circleMark?.id,
            sheetCount = current?.takeIf { tears }?.let { daysLeft(it.calendar, now) },
            debtCard = debtCardKnown(ledgerWatch.answered, owesDebt, debtView, complete = debtDates?.complete == true),
            debtSince = debtDates?.key?.since,
        ),
    )
    // t = 0 is the first frame with the page's data. The day is marked as the
    // ritual's at once, so leaving mid-ritual never plays it again; marks that
    // come later (a debt's dates) queue after the read delay.
    LaunchedEffect(marks) {
        val effect = this
        snapshotFlow { motion.value.ready }.first { it }
        val clock = MotionClock.start()
        val start = motion.value
        val day = today ?: return@LaunchedEffect
        // Without animations there is no ritual, yet its tear sounds at the cut to the new number (U4.6).
        if (tearsAtCut(animatorsEnabled(), ritualSeen.lastRitual(user.uid), day, start.tear)) AppSounds.play(AppSound.TEAR)
        ritualSeen.markRitual(user.uid, day)
        val shownId = calendarId ?: return@LaunchedEffect
        start.sheetCount?.let { ritualSeen.saveCount(user.uid, shownId, it) }
        // The seen debt X are kept to the card shown, and marked as its debt's:
        // from t = 0, and as the card becomes known later ([DebtCardKeeper]).
        val keeper = DebtCardKeeper(pencilSeen, user.uid)
        keeper.keep(start.debtCard, start.debtSince)
        launch {
            snapshotFlow { motion.value.debtCard to motion.value.debtSince }.collect { (card, since) -> keeper.keep(card, since) }
        }
        // The ritual as of t = 0: P5's hold rebuilds it once the calendar shows.
        val dayRitual = currentRitual
        val playsRitual = dayRitual.runs && !dayRitual.started
        val plan = ritualPlan(playsRitual, start.tear, start.todayRow, todayUnlocks = start.circleId != null)
        val slots = marks.play(effect, clock, start.marks, plan.queueStart)
        if (playsRitual) launch { dayRitual.play(clock, plan, start.circleId?.let(slots::get)) }
        snapshotFlow { motion.value.marks }.collect { later ->
            marks.play(effect, clock, later, clock.now() + PENCIL_READ_MS)
        }
    }
    // The surprise waiting for the recipient (front C, requirement 7), searched again on each
    // reload. As before, the album takes the page and the search with it: back from the
    // album, it searches again, and a sheet put away comes back.
    val opening = shown[Role.RECIPIENT]
    val waiting = if (albumShown || holdsPairing) null else rememberWaitingSurprise(opening)
    // The found day open, from wherever (the grid, the sheet, a restore), is done with its
    // sheet, as «Más tarde» leaves it: the day reopened from the grid shows no sheet (sorpresa
    // SPEC). The open day's key decides; no seen mark is written here.
    if (waiting != null && opensFoundDay(openKey, opening?.calendar?.id, waiting.found)) {
        SideEffect { waiting.dismissed = true }
    }
    // The day tapped while another one goes home, which opens once the back lands (abrir-dia,
    // "A tap on another day while the back lands"). A role or calendar change drops it, and so
    // does the album, which takes the page.
    val queue = remember(user.uid, role, calendarId, albumShown) { QueuedOpen() }
    // Its sheet, in this window: once the ritual is over (decision 1, variant A; `ended` is
    // true from the first frame when the ritual does not play) and while no day covers the page,
    // nor waits to, from the back's landing until the queued day opens.
    val dayCovers = openDay != null || dayHost.coversPage || queue.day != null
    val sheetShows = waiting?.let { waitingSheetDue(it.found, it.dismissed, ritual.ended, dayCovers, openedDayIds) }
    // The sheet «Abrir la sorpresa» handed to its day: drawn on under the day until the page is gone.
    var handedOff by remember(user.uid) { mutableStateOf<WaitingSurprise?>(null) }
    // While the album, the open day (from its open's first frame until the back has landed:
    // DayDestination), the waiting sheet (from the moment it is due until it has gone) or
    // another window over the page covers it, the new pencil marks hold and stay new
    // (x-lapiz §1, L28). The queue runs on under the album, whose early return leaves the
    // effect above in place.
    val covered = pageCovered(
        album = albumShown,
        day = dayCovers,
        sheet = sheetShows != null,
        windowFocused = LocalWindowInfo.current.isWindowFocused,
    )
    SideEffect { marks.covered = covered }
    val touch = rememberCoroutineScope()
    // The page's writes that wait on the server live here, above the album and the day's
    // host, with the scope they run in: an open day or the album removes the page and
    // cancels every scope remembered on it, and a write's answer (a failure to say, a
    // palette to take back) must still arrive (DayDestination's page slot).
    val writes = rememberCoroutineScope()
    val paid = remember(user.uid) { PaidFlow() }
    val built = shown[Role.BUILDER]?.calendar?.let {
        BuiltCalendar(it.id, it.title, chosenPalettes[it.id] ?: it.palette)
    }
    val colorChoice = built?.let { calendar ->
        rememberPaletteChoice(calendar.id, calendar.paletteId) { palette ->
            chosenPalettes = chosenPalettes + (calendar.id to palette)
        }
    }

    if (albumShown) {
        AlbumScreen(entries = album, now = now, owesDebt = owesDebt, dates = coupleDates, onClose = { albumOpen = false }, modifier = modifier)
        return
    }

    // The calendar is one page that scrolls, as on the boards, so a small phone
    // reaches the whole grid; pairing scrolls on its own, so that page does not.
    val showsCalendar = onScreen != null && current != null && !holdsPairing
    val page = rememberScrollState()
    // The queued day opens once the back has landed.
    val released = releasedOpen(queue.day, dayHost.currentState, dayHost.targetState)
    LaunchedEffect(released) {
        // From its cell, with O3-O6 counted from here.
        queue.release(dayHost.currentState, dayHost.targetState)?.let {
            openSource = DaySource.GRID
            openDayKey = encodeOpenDay(it)
        }
    }
    // A back while it waits drops it, and leaves the page as it is.
    BackHandler(enabled = queue.day != null) { queue.clear() }

    // The page, under the day's host (DayDestination) below; its grid's cells fly with [flights].
    val mainPage: @Composable (DayFlights) -> Unit = { flights ->
        Surface(
            // Under the waiting sheet the page is hidden from TalkBack (sorpresa SPEC, Compose mapping).
            modifier = Modifier
                .fillMaxSize()
                .then(if (sheetShows != null) Modifier.clearAndSetSemantics {} else Modifier),
            color = MaterialTheme.colorScheme.background,
        ) {
          Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // A touch ends the ritual at once (ritual SPEC): the finger is never held up.
                    .pointerInput(ritual) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (!ritual.ended) touch.launch { ritual.finish() }
                        }
                    }
                    .then(if (showsCalendar) Modifier.verticalScroll(page) else Modifier)
                    .padding(horizontal = 20.dp),
            ) {
                // Under P5's hold the header is pairing's, as with no calendar: no title, no album.
                val headerCalendar = current?.calendar?.takeUnless { holdsPairing }
                Header(title = headerCalendar?.title ?: DEFAULT_TITLE) {
                    AccountAction(
                        user = user,
                        ledger = ledger,
                        built = built,
                        colorChoice = colorChoice,
                        // The album's entry names the shown month while it runs; once kept, it opens.
                        albumMonth = headerCalendar?.takeUnless { it.isMonthOver(now) }?.month(),
                        onAlbum = if (album.isNotEmpty() && !holdsPairing) ({ albumOpen = true }) else null,
                    )
                }
                // «Reintentar» listens again (UX S4): the skeleton comes back, unless calendars stay meanwhile.
                val retry: () -> Unit = {
                    state = retriedState(state)
                    reloads++
                }
                when (val shows = calendarPage(state)) {
                    CalendarPage.SKELETON -> StateBlock(
                        kind = StateKind.LOADING,
                        message = LOADING_TEXT,
                        skeleton = { CalendarSkeleton(spoken = LOADING_TEXT) },
                    )
                    CalendarPage.FAILED -> StateBlock(
                        kind = StateKind.ERROR,
                        message = CALENDAR_LOAD_FAILED,
                        onAction = retry,
                        modifier = Modifier.weight(1f),
                    )
                    CalendarPage.CALENDARS, CalendarPage.CALENDARS_FAILED -> if (role == null || current == null || holdsPairing) {
                        // The only call site of pairing: once paired, reload to create and show the calendars.
                        CoupleSetup(
                            user = user,
                            onPaired = {
                                momentReleased = true
                                state = ScreenState.Loading
                                reloads++
                            },
                            onMoment = { momentHeld = true },
                            // Held over calendars that already show: a pairing screen that can't load lets them show.
                            onUnavailable = if (current != null) ({ momentReleased = true }) else null,
                        )
                    } else {
                        val isBuilder = role == Role.BUILDER
                        // The calendars shown before a failure stay; the failure is a status line under the header.
                        if (shows == CalendarPage.CALENDARS_FAILED) LoadFailedLine(onRetry = retry)
                        if (shown.size > 1) {
                            RoleTabs(
                                roles = roleLabels.filter { (option, _) -> option in shown },
                                selected = role,
                                onSelect = {
                                    chosenRole = it
                                    notice = null
                                },
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        ledger?.let {
                            DebtCard(uid = user.uid, ledger = it, modifier = Modifier.padding(top = 22.dp), markInk = debtInk)
                            // The creditor's card sits where the debtor's does (boards Cuenta-Cobro and
                            // Cuenta-YaPago), mounted while the ledger is, so a failed «Ya me pagó» stays said;
                            // its flow and write are the screen's ([paid], [writes]), so an open day keeps them.
                            CreditCard(
                                uid = user.uid,
                                ledger = it,
                                modifier = Modifier.padding(top = 22.dp),
                                paid = paid,
                                scope = writes,
                            )
                        }
                        CalendarInfo(current.calendar, coupleDates, isBuilder, countdownHidden, now, ritual, lastCount)
                        MonthLine(calendar = current.calendar)
                        val seen = seenDayIds
                        val blockedByDebt: (CalendarDay) -> Boolean = { day ->
                            debtBlocksDay(
                                owesDebt,
                                seenDayIds?.contains(day.id) == true,
                                day.leftEmpty,
                                pastForBuilder = isBuilder && hasPassed(day.unlockAt, now),
                            )
                        }
                        CalendarGrid(
                            loaded = current,
                            isBuilder = isBuilder,
                            now = now,
                            dates = coupleDates,
                            blocked = { day -> gridBlocked(owesDebt, seen, day) },
                            inkFor = { day, overlay ->
                                when (overlay) {
                                    DayOverlay.X -> marks.ink(gridXMark(current.calendar, day))
                                    DayOverlay.TODAY_CIRCLE -> ritual.circle
                                }
                            },
                            ritual = ritual,
                            unlockingDay = unlocking?.date?.takeIf { !ritual.unlocked },
                            fills = fillsShown(fills?.fills, isBuilder, openedDayIds),
                            fillsComplete = fills?.complete != false,
                            opens = { day, locked -> dayTap(locked, blockedByDebt(day)) == DayTap.OPENS },
                            flights = flights,
                            onDayClick = { day, locked ->
                                val tap = dayTap(locked, blockedByDebt(day))
                                // A locked or blocked day drops the day waiting for the back's landing.
                                if (tap != DayTap.OPENS) queue.clear()
                                when (tap) {
                                    DayTap.LOCKED -> {
                                        val opens = dayFormat.format(day.unlockAt.atZone(current.calendar.timeZone))
                                        notice = "El día ${day.number} se abre el $opens."
                                    }
                                    // "No puede armar ni abrir, hasta pagar": the why, instead of the editor,
                                    // the roulette or a surprise never opened.
                                    DayTap.BLOCKED -> notice = if (isBuilder) {
                                        // owesDebt comes from the ledger, so it is there.
                                        ledger?.let { buildBlockedNotice(it, user.uid) }
                                    } else {
                                        "El día ${day.number} está bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó»."
                                    }
                                    DayTap.OPENS -> {
                                        notice = null
                                        // While a day goes home, another one waits for the landing (abrir-dia,
                                        // "A tap on another day while the back lands"); the same one reopens now.
                                        val tapped = OpenDayKey(current.calendar.id, day.id, isBuilder)
                                        queue.tap(dayHost.currentState, dayHost.targetState, tapped)?.let {
                                            openSource = DaySource.GRID
                                            openDayKey = encodeOpenDay(it)
                                        }
                                    }
                                }
                            },
                            // A cancelled tap (O1c) drops it too.
                            onDayPressCancel = { queue.clear() },
                            // The day's read starts at the touch-down (W0), a queued day's too.
                            onDayPress = { day -> dayReads.prefetch(OpenDayKey(current.calendar.id, day.id, isBuilder).readKey()) },
                            modifier = Modifier.padding(top = if (isBuilder) 6.dp else 14.dp),
                        )
                        if (isBuilder) FillLegend(Modifier.padding(top = 12.dp))
                        notice?.let { Notice(it) }
                        // The count is a total, so it waits for a complete reading (L26).
                        val toFillCard = fills?.takeIf { isBuilder && it.complete }?.let { toFill(current.days, it.fills, now) }
                        // Alone and whole wide when there is no «Las X» to sit beside.
                        if (ledger?.partnerOf(user.uid) == null && toFillCard != null) {
                            ToFillCard(toFillCard, Modifier.padding(top = 18.dp))
                        }
                        ledger?.let {
                            LedgerPanel(
                                uid = user.uid,
                                ledger = it,
                                modifier = Modifier.padding(top = if (isBuilder) 18.dp else 22.dp),
                                // From the first frame, each count waits for its owner's
                                // X not seen yet, placed or still loading (x-lapiz §3 C1).
                                landing = { owner -> xWaiting(planned, owner, if (owner == user.uid) unplacedDebtX else 0) },
                                // Board Cal-Armo: «Por llenar» to the left of «Las X» (L45).
                                beside = if (isBuilder) { half -> ToFillCard(toFillCard, half) } else null,
                                // The creditor's card is above the countdown, under the debtor's.
                                credit = false,
                            )
                        }
                        // The page runs under the navigation bar: its content ends 24 above it (item 12).
                        Spacer(Modifier.height(Spacing.ActionBlockBottom))
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
            // Over the page, never in its flow: the grid stays put when the server's answer comes.
            // Pairing shows in place of the calendars, with its own action block in this slot.
            val pairingShows = calendarPage(state).let { it == CalendarPage.CALENDARS || it == CalendarPage.CALENDARS_FAILED } &&
                (role == null || current == null || holdsPairing)
            UpdatingPatch(
                provisional = (state as? ScreenState.Ready)?.provisional == true,
                noticeShows = notice != null,
                pairingShows = pairingShows,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(bottom = Spacing.ActionBlockBottom),
            )
          }
        }
    }

    // The sheet's role switch, once the day covers the page (or as it closes, if it never landed).
    val switchRoleAfterCover: () -> Unit = {
        roleAfterCover?.let { chosenRole = it }
        roleAfterCover = null
    }
    // The day's back arrow and the system back: the page comes back at once (openDayKey's change).
    val closeDay: () -> Unit = {
        switchRoleAfterCover()
        // A back before the content is in writes nothing, so the next open confirms.
        dayArrival.left()
        openDayKey = null
        // The builder may have just drawn or filled the day.
        fillReads++
    }
    // Content in (abrir-dia W6): the open day has landed and its content is fully in, at
    // max(R + 400, t_ready + 200), or max(R + 462, t_ready + 200) from the sheet. The first
    // open's CONFIRM, its opened flag and the reveal note (U4.4 event 3).
    val dayContentIn: (DayStage.Day) -> Unit = { stage ->
        daysByCalendar?.let { findOpenDay(stage.key, it) }?.let { day ->
            cueFirstOpen(
                stage,
                day.date,
                user.uid,
                openedDays,
                confirm = { haptics.perform(Haptic.CONFIRM) },
                reveal = { AppSounds.play(AppSound.REVEAL) },
            )
        }
    }
    // The only call site of the full-screen day (T5's header, L54), the open one or one still
    // leaving, each found by its own key. A day that is gone shows nothing as it leaves.
    // Its number and type glyph fly from and to the grid's cell ([flights]).
    val dayPage: @Composable (DayStage.Day, DayFlights) -> Unit = { stage, flights ->
        val key = stage.key
        daysByCalendar?.let { findOpenDay(key, it) }?.let { day ->
            val calendar = dayCalendars?.firstOrNull { it.calendar.id == key.calendarId }?.calendar
            val dayToday = calendar?.let { now.atZone(it.timeZone).toLocalDate() }
            val special = specialDayOn(day.date, coupleDates) != null
            // The type the grid already read for this day and role, so the header shows it
            // before the day's own read. The recipient's reading holds only opened days.
            val reading = loadedFills.of(FillSource(key.calendarId, key.isBuilder))
            val knownType = reading?.fills?.get(day.id)?.type ?: sheetDayType(key, openSource, opening?.calendar?.id, waiting?.found)
            // As the grid draws it: an outlined number («Por llenar», «Sorteado») fades into the
            // header's solid ink (judge Q1); the recipient opens no outlined day.
            val outlined = key.isBuilder && dayToday != null &&
                dayLook(day, isBuilder = true, now, dayToday, special, fills = reading?.fills, fillsComplete = reading?.complete != false).outlined
            DayScreen(
                calendarId = key.calendarId,
                dayId = day.id,
                dayNumber = day.number,
                unlockAt = day.unlockAt,
                isBuilder = key.isBuilder,
                isSpecialDay = special,
                onBack = closeDay,
                calendarTitle = calendar?.title ?: DEFAULT_TITLE,
                date = day.date,
                isToday = day.date == dayToday,
                isEmptyDay = day.leftEmpty,
                knownType = knownType,
                numberModifier = flights.flies(DayFlightKey.number(key.calendarId, day.date), fades = outlined),
                glyphModifier = flights.flies(DayFlightKey.glyph(key.calendarId, day.date)),
                // From the sheet, every part that does not fly rises once the day covers it
                // (sorpresa H5): the top bar, the header's caps line, type label and ★ tag, the content.
                topBarModifier = flights.rises(),
                headerModifier = flights.rises(),
                contentModifier = flights.rises(),
                opening = if (handsOff(stage)) DayOpening.SHEET else DayOpening.GRID,
                // Held while a back gesture has the day under the finger: a cancel lands it again.
                onContentIn = { if (dayArrival.contentIn(key, held = dayHost.gesture)) dayContentIn(stage) },
                onContentOut = { dayArrival.contentOut(key) },
            )
        }
    }
    // The open day has landed (abrir-dia O6, sorpresa H6): the sheet's role switch, and content in
    // once the day's content is in too.
    val dayLanded: (DayStage.Day) -> Unit = { stage ->
        switchRoleAfterCover()
        if (dayArrival.landed(stage.key, held = dayHost.gesture)) dayContentIn(stage)
    }

    // «¡Tienes una sorpresa!» in this window, over the page (sheetShows). Handed off, it
    // stays as it is under the day that covers it until the page is gone (sorpresa H3).
    val waitingSheet: @Composable (DayFlights, Boolean) -> Unit = { flights, handingOff ->
        val shown = sheetShows ?: handedOff.takeIf { handingOff }
        if (opening != null && shown != null) {
            val calendarId = opening.calendar.id
            val date = shown.day.date
            WaitingSurpriseSheet(
                waiting = shown,
                calendarTitle = opening.calendar.title,
                special = specialDayOn(date, coupleDates) != null,
                // The short variant (sorpresa §3): this device has seen the sheet's entry that day.
                avisoSeen = openedDays.isAvisoSeen(user.uid, calendarId, date),
                onAvisoSeen = { openedDays.markAvisoSeen(user.uid, calendarId, date) },
                onLater = { waiting?.dismissed = true },
                onOpen = { day ->
                    handedOff = shown
                    // The day shows the surprise the sheet read, with no read of its own (U1.1).
                    dayReads.handOver(OpenDayKey(calendarId, day.id, isBuilder = false).readKey(), sheetContent(shown.surprise))
                    waiting?.dismissed = true
                    roleAfterCover = Role.RECIPIENT
                    openSource = DaySource.SHEET
                    openDayKey = encodeOpenDay(OpenDayKey(calendarId, day.id, isBuilder = false))
                },
                // H4: the pad's number and glyph fly into the day's header.
                numberModifier = flights.pad(DayFlightKey.number(calendarId, date)),
                glyphModifier = flights.pad(DayFlightKey.glyph(calendarId, date)),
            )
        }
    }

    // The shown calendar's colors, chosen by its builder, for both members
    // (requirement 8); each Surface paints its background and text color. The
    // page and its sheet keep them under any day, which has its own calendar's
    // (stagePalette), and the bars' strips follow the open day ([framePalette]).
    val dayTo = dayStageFor(openKey?.takeIf { openDay != null }, openSource)
    val pageColors = paletteOf(stagePalette(DayStage.Main, calendarId))
    CalendarioTheme(paletteId = paletteOf(framePalette(openCalendar?.id, calendarId, dayHost.currentState, dayTo))) {
        DayDestination(
            host = dayHost,
            to = dayTo,
            onLanded = dayLanded,
            onBack = closeDay,
            modifier = modifier.fillMaxSize(),
            // While the sheet is up, its day's cell holds no flight keys (sorpresa SPEC.md:179-182).
            sheetDay = opening?.let { o -> sheetShows?.let { OpenDayKey(o.calendar.id, it.day.id, isBuilder = false) } },
            sheet = { flights, handingOff -> StagePalette(pageColors) { waitingSheet(flights, handingOff) } },
            main = { flights -> StagePalette(pageColors) { mainPage(flights) } },
            day = { stage, flights -> StagePalette(paletteOf(stagePalette(stage, calendarId))) { dayPage(stage, flights) } },
        )
    }
}

/**
 * Whether the page is covered, so its new pencil marks hold (x-lapiz §1, L28):
 * by the [album], a [day] over it, the waiting [sheet] (in the page's own
 * window it takes no focus, so it counts itself), or another window
 * ([windowFocused] false: the notification shade, a dialog).
 */
internal fun pageCovered(album: Boolean, day: Boolean, sheet: Boolean, windowFocused: Boolean): Boolean =
    album || day || sheet || !windowFocused

/**
 * The calendar whose colors paint [stage] (requirement 8): the page and its
 * waiting sheet keep the [shown] tab's, whatever day is open over them; a day
 * has its own calendar's. So the sheet's day, which may be the other role's,
 * covers the page in its colors without recolouring the page, its scrim and
 * its sheet under it (sorpresa H3).
 */
internal fun stagePalette(stage: DayStage, shown: String?): String? = when (stage) {
    DayStage.Main -> shown
    is DayStage.Day -> stage.key.calendarId
}

/**
 * The calendar whose colors the strips behind the system bars take
 * (`AppFrameTheme`): the [open] day's, or the [shown] tab's with no day open.
 * While the host, [current]ly on the page, hands off to the sheet's day [to],
 * they stay with the page under the cover, and take the day's at the landing,
 * where the role switches (the shown tab becomes the day's), or once it is there.
 */
internal fun framePalette(open: String?, shown: String?, current: DayStage, to: DayStage): String? =
    if (current == DayStage.Main && handsOff(to)) shown else open ?: shown

/**
 * [paletteId]'s colors for one stage of the day's host, as `CalendarioTheme`
 * gives them, but leaving the strips behind the system bars to the theme
 * around the host ([framePalette]).
 */
@Composable
private fun StagePalette(paletteId: String?, content: @Composable () -> Unit) {
    val palette = paletteById(paletteId)
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = palette.colorScheme, typography = MaterialTheme.typography, content = content)
    }
}

/**
 * Whether the [open] day is the waiting sheet's [found] day, the recipient's
 * on its calendar ([sheetCalendarId]): open, it is done with the sheet.
 */
internal fun opensFoundDay(open: OpenDayKey?, sheetCalendarId: String?, found: WaitingSurprise?): Boolean =
    open != null && found != null && sheetCalendarId != null &&
        open == OpenDayKey(sheetCalendarId, found.day.id, isBuilder = false)

/**
 * The type the waiting sheet's pad showed for the day it opens, for that
 * day's header before its own read: only for the recipient's [key] of the
 * sheet's [found] day on its calendar ([sheetCalendarId]), opened from the
 * sheet ([source]); from the grid or a restore the pad was not its open.
 */
internal fun sheetDayType(key: OpenDayKey, source: DaySource, sheetCalendarId: String?, found: WaitingSurprise?): SurpriseType? =
    found?.takeIf { source == DaySource.SHEET && opensFoundDay(key, sheetCalendarId, it) }?.surprise?.type

/**
 * The current instant, refreshed at each minute boundary, so the countdown and
 * the cosmetic lock follow midnight while the screen stays open.
 */
@Composable
private fun rememberMinuteClock(): State<Instant> = produceState(Instant.now()) {
    while (true) {
        delay(60_000 - Instant.now().toEpochMilli() % 60_000)
        value = Instant.now()
    }
}

/**
 * Whether a tap on an unlocked day shows the debt notice instead of the day,
 * for a member who [owesDebt] (answers 26, 45 and 46): only where the builder's
 * editor or roulette, or a surprise the recipient never opened, would show. A
 * day already [seen] opens front B's day view with its conversation (and, for
 * the builder, a voucher's redemption); a day [leftEmpty] (by the midnight job,
 * or by opening before its calendar was made) opens to say so. A day whose
 * midnight has passed opens for its builder ([pastForBuilder]), read-only or
 * closed: no editor or roulette shows there, and builder tiles are never locked.
 */
internal fun debtBlocksDay(
    owesDebt: Boolean,
    seen: Boolean,
    leftEmpty: Boolean,
    pastForBuilder: Boolean = false,
): Boolean = owesDebt && !seen && !leftEmpty && !pastForBuilder

/** The seen days the screen loaded, with the calendar they belong to. */
internal data class SeenDays(val calendarId: String, val ids: Set<String>)

/** Whose day fills the page reads: a calendar's, as its builder or as its recipient. */
internal data class FillSource(val calendarId: String, val isBuilder: Boolean)

/**
 * The day fills the page read: the last reading of each source, for as long as the screen lives
 * (L55, F1). Switching calendars or roles shows the source's last reading at once while it is read
 * again; only before a source's first reading is there none ([of] is null), so the grid shows its
 * neutral look. Another source's reading never stands in. A page composed again starts from the
 * complete readings [FillCache] kept for the process.
 */
internal class ShownFills(private val bySource: Map<FillSource, DayFillReading> = emptyMap()) {
    /** The last reading of [source], or null before its first one. */
    fun of(source: FillSource?): DayFillReading? = source?.let(bySource::get)

    /** These readings, with [reading] as [source]'s last. */
    fun with(source: FillSource, reading: DayFillReading): ShownFills = ShownFills(bySource + (source to reading))
}

/**
 * The seen days of [calendarId] (the calendar of a member who owes; null when
 * nobody owes), or null while they load: after a role switch the other
 * calendar's days never stand in for them.
 */
internal fun seenDaysFor(loaded: SeenDays?, calendarId: String?): Set<String>? =
    loaded?.takeIf { calendarId != null && it.calendarId == calendarId }?.ids

/**
 * Whether the grid shows [day] as kept closed by the debt (Cal-Deuda's tint):
 * only once the [seen] days are in, so no day looks blocked while they load.
 */
internal fun gridBlocked(owesDebt: Boolean, seen: Set<String>?, day: CalendarDay): Boolean =
    seen != null && debtBlocksDay(owesDebt, day.id in seen, day.leftEmpty)

/** What the countdown's place shows: the [sheet], with the builder's [hint] on it or alone. */
internal data class InfoContent(val sheet: CountdownSheet?, val hint: String?)

/**
 * The countdown's place: the [sheet], except while a member of the couple owes ([coupleOwes]), and
 * for the builder their line (board Cal-Armo).
 */
internal fun calendarInfo(sheet: CountdownSheet?, isBuilder: Boolean, coupleOwes: Boolean): InfoContent =
    InfoContent(sheet = sheet.takeUnless { coupleOwes }, hint = BUILDER_HINT.takeIf { isBuilder })

/**
 * Whether a debt hides the countdown: [uid] owes on [ledger] (L21: board Cal-Deuda shows none), or
 * their partner does (L58, the judge's #3: boards Cuenta-Cobro and Cuenta-YaPago show none either).
 */
internal fun coupleOwes(ledger: Ledger?, uid: String): Boolean =
    ledger != null && (ledger.owes(uid) || ledger.partnerOf(uid)?.let(ledger::owes) == true)

/** Today's week in [month]'s grid, counted from 1 (weeks start on Monday); null in another month. */
internal fun todayRow(month: YearMonth, today: LocalDate): Int? =
    if (YearMonth.from(today) != month) null else (leadingBlanks(month) + today.dayOfMonth - 1) / 7 + 1

/**
 * The grid's X the pencil draws on (x-lapiz): each day that cost an X
 * ([CalendarDay.costAnX]), an X of the calendar's builder. A grace month's
 * empty day costs none, so it gets none (L9: «Sí, sin la ✕ en los dos»).
 */
internal fun gridXMarks(loaded: LoadedCalendar): List<PendingMark> =
    loaded.days.filter { it.costAnX }.map { gridXMark(loaded.calendar, it) }

private fun gridXMark(calendar: Calendar, day: CalendarDay) = PendingMark(
    id = MarkIds.grid(calendar.id, day.date),
    date = day.date,
    surface = MarkSurface.GRID,
    draw = PencilDraw.X,
    owner = calendar.builderUid,
)

/** The debt card's X found by the days they were earned, for [key]; [complete] once every month was read. */
private data class DebtDates(val key: DebtKey, val dates: List<LocalDate>, val complete: Boolean)

/** What the debt card's dates depend on: the debt's opening, its X and the debtor's calendars. */
private data class DebtKey(val since: Instant?, val marks: Int, val calendarIds: List<String>)

/**
 * The days of the debt card's X ([debtXDates]): the debtor's [building]
 * months, newest first, until enough are found. A month that fails to load
 * ends the search with what was found, not [DebtDates.complete].
 */
private suspend fun loadDebtDates(key: DebtKey, building: List<Calendar>): DebtDates {
    val found = mutableListOf<Pair<LocalDate, Instant>>()
    for (calendar in debtMonths(building, key.since)) {
        val days = try {
            loadMonth(calendar)
        } catch (e: FirebaseFirestoreException) {
            Log.w("CalendarScreen", "Could not load the days of the debt's X", e)
            return DebtDates(key, debtXDates(found, key.since, key.marks), complete = false)
        }
        found += xDays(days)
        if (debtXDates(found, key.since, key.marks).size >= key.marks) break
    }
    return DebtDates(key, debtXDates(found, key.since, key.marks), complete = true)
}

/**
 * The [days] that cost their builder an X ([CalendarDay.costAnX]), each with
 * when it was left empty: a grace month's empty days cost none, so they hold
 * none of the debt card's X.
 */
internal fun xDays(days: List<CalendarDay>): List<Pair<LocalDate, Instant>> =
    days.mapNotNull { day -> day.emptyAt?.takeIf { day.costAnX }?.let { day.date to it } }

/** What the page's motion reads when it starts and as marks come in. */
private class MotionInputs(
    val ready: Boolean,
    val marks: List<Pair<PendingMark, MarkInk>>,
    val tear: Boolean,
    val todayRow: Int?,
    val circleId: String?,
    val sheetCount: Long?,
    val debtCard: Set<String>?,
    /** The opening of the debt whose card [debtCard] holds; null when the person owes nothing. */
    val debtSince: Instant?,
)

/** How long the motion waits for the ledger and the debt's data before it starts without them. */
private const val MOTION_WAIT_MS = 1_500L

/**
 * The debt card's [marks] X by place, left to right, oldest to newest: the
 * [dates] found (oldest first) fill them from the right; a place without a
 * date is null, a mark drawn still.
 */
internal fun debtCardSlots(dates: List<LocalDate>, marks: Int, owner: String): List<PendingMark?> =
    List(marks) { place ->
        dates.getOrNull(place + dates.size - marks)?.let { date ->
            PendingMark(MarkIds.debt(date), date, MarkSurface.CARD, PencilDraw.X, owner)
        }
    }

/**
 * While the debt card's dates load, whether its [place] shows an X whole: the
 * [seen] debt X stored for the person fill the oldest places, left first (A3).
 */
internal fun debtPlaceSeen(place: Int, seen: Int): Boolean = place < seen

/** The debt card's [marks] X not seen yet while its dates load, which «Las X» waits for. */
internal fun debtXUnplaced(marks: Int, seen: Int): Int = (marks - seen).coerceAtLeast(0)

/**
 * Whether the person's debt is still the cache's guess (T4b2's recheck, blocker 2): they owe on a
 * ledger the phone's cache gave ([com.calendariosorpresas.app.couple.Ledger.fromCache]), the server has
 * not [confirmed] one on this screen yet, and the page has not [waited] for its data yet
 * ([debtWaited], [MOTION_WAIT_MS]). The cache may hold a debt paid since, whose X would show whole
 * and then give way to the new debt's (x-lapiz: "never drawn complete and then redrawn"). Offline,
 * once the wait ends, the cache is trusted.
 */
internal fun debtProvisional(owesDebt: Boolean, fromCache: Boolean, confirmed: Boolean, waited: Boolean): Boolean =
    owesDebt && fromCache && !confirmed && !waited

/**
 * Whether the page has waited for its data ([MOTION_WAIT_MS]) as far as a debt the phone's cache
 * gives is concerned ([debtProvisional]): this page's own wait has ended ([waited]), or a page of
 * this [process] ended its own before a configuration change ([waitedBy], the token its saved state
 * holds; L70, Q1). After a process death, when the cache may be stale, the debt waits again. The
 * page's motion waits for this page's own wait only, after every recreation (P2-B1).
 */
internal fun debtWaited(waited: Boolean, waitedBy: String?, process: String = ThisProcess.token): Boolean =
    waited || savedInThisProcess(waitedBy, process)

/**
 * The debt card's X as the page shows them now: once its dates are in, each place's mark ([slots],
 * [debtCardSlots]); before, the [seen] X of this very debt whole, the oldest first ([debtPlaceSeen], A3),
 * the others blank, and the X «Las X» waits for while they have no mark ([unplaced]).
 */
internal class DebtCardView(val slots: List<PendingMark?>?, val seen: Int, val unplaced: Int)

/**
 * [queue]'s debt card for the debt opened at [since], with [marks] places and its [dates] (null while
 * they load), for [owner], whose X count is [xCount]. While the debt is [provisional]
 * ([debtProvisional]) no X is whole nor drawn, whatever the dates: the card waits, as the page does,
 * and «Las X» waits for the larger of its X and [xCount] (L60, R2: the cache may count more X than
 * the server's answer), so «Tú» shows 0 and only goes up once the debt is settled.
 */
internal fun debtCardView(
    queue: MarkQueue,
    since: Instant?,
    marks: Int,
    dates: List<LocalDate>?,
    owner: String,
    provisional: Boolean,
    xCount: Long,
): DebtCardView {
    val slots = dates?.takeIf { !provisional }?.let { debtCardSlots(it, marks, owner) }
    val seen = if (provisional) 0 else queue.seenDebtX(since)
    val unplaced = when {
        slots != null || !queue.animate -> 0
        provisional -> maxOf(debtXUnplaced(marks, seen), xCount.toInt())
        else -> debtXUnplaced(marks, seen)
    }
    return DebtCardView(slots, seen, unplaced)
}

/**
 * The debt card the seen debt X are kept to ([DebtCardKeeper]): unknown (null) until the ledger has
 * [answered] and, while the person owes, until the card's [view] places its X from [complete] dates;
 * empty when they owe nothing.
 */
internal fun debtCardKnown(answered: Boolean, owesDebt: Boolean, view: DebtCardView, complete: Boolean): Set<String>? =
    when {
        !answered -> null
        !owesDebt -> emptySet()
        else -> view.slots?.takeIf { complete }?.mapNotNull { it?.id }?.toSet()
    }

/** The debtor's [building] calendars that may hold the debt's X: those whose month started by [since], newest first. */
internal fun debtMonths(building: List<Calendar>, since: Instant?): List<Calendar> =
    building
        .filter { since == null || !it.month().atDay(1).isAfter(since.atZone(it.timeZone).toLocalDate()) }
        .sortedByDescending { it.targetDate }

/**
 * Whether the page's motion may start (t = 0): with a calendar on screen, once
 * the ledger has answered and, while the person owes, their seen days and the
 * debt card's dates are in; or once the page has [waited] for them. Never
 * while P5 holds the pairing screen over the calendars ([pairingHeld]): the
 * page isn't seen, so today's ritual waits for it.
 */
internal fun motionReady(
    hasCalendar: Boolean,
    ledgerAnswered: Boolean,
    owesDebt: Boolean,
    seenKnown: Boolean,
    debtDatesKnown: Boolean,
    waited: Boolean,
    pairingHeld: Boolean = false,
): Boolean = hasCalendar && !pairingHeld && (waited || ledgerAnswered && (!owesDebt || seenKnown && debtDatesKnown))

/**
 * Today's day when the ritual unlocks it on [loaded]'s grid at [now]: it shows
 * today's circle, so it was not left empty nor is it kept by the debt ([blocked]).
 */
internal fun unlockingToday(
    loaded: LoadedCalendar,
    isBuilder: Boolean,
    now: Instant,
    blocked: (CalendarDay) -> Boolean,
): CalendarDay? {
    val today = now.atZone(loaded.calendar.timeZone).toLocalDate()
    return loaded.days.firstOrNull { it.date == today }?.takeIf { day ->
        dayLook(day, isBuilder, now, today, special = false, blocked = blocked(day)).overlay == DayOverlay.TODAY_CIRCLE
    }
}

/**
 * How [day] looked the moment before it opened: the ritual's before-state. On
 * the builder's grid, once the [fills] are in, that is its fill state.
 */
internal fun lookBeforeOpening(
    day: CalendarDay,
    isBuilder: Boolean,
    special: Boolean,
    fills: Map<String, DayFill>? = null,
): DayLook = dayLook(day, isBuilder, day.unlockAt.minusMillis(1), day.date.minusDays(1), special, fills = fills)

/** A day number's color in the grid; the [faint] ones at [FAINT_ALPHA]. */
internal enum class DayTone(val faint: Boolean = false) {
    /** An opened day. */
    INK,

    /** A special day's gold (the palette's `tertiary`). */
    ACCENT,

    /** Today, or a day the debt keeps closed. */
    PRIMARY,

    /** A day not open yet, or left empty. */
    MUTED,

    /**
     * A day of the builder's grid before its fill is read: it claims no state
     * («Lleno», «Sorteado» or «Por llenar») until it knows it (L41).
     */
    FAINT(faint = true),

    /** [FAINT] on a special day: its gold, as faint (L55). */
    FAINT_ACCENT(faint = true),
}

/**
 * The tone a builder's day waits in while its fill is not known: faint, in the
 * gold of a [special] day, which is the calendar's and not a fill state (L55),
 * so the fade into its state keeps its hue.
 */
internal fun faintTone(special: Boolean): DayTone = if (special) DayTone.FAINT_ACCENT else DayTone.FAINT

/** The hue [tone] is drawn in: a faint tone's whole one ([DayTone.faint] gives its strength). */
internal fun toneHue(tone: DayTone): DayTone = when (tone) {
    DayTone.FAINT -> DayTone.MUTED
    DayTone.FAINT_ACCENT -> DayTone.ACCENT
    else -> tone
}

/** The pencil mark drawn over a day. */
internal enum class DayOverlay { TODAY_CIRCLE, X }

/** A day's state on the builder's grid, by its surprise ([DayFill]; board Cal-Armo's legend). */
internal enum class FillState {
    /** «Por llenar»: no surprise yet, or its read failed (as [loadDayFills] documents). */
    TO_FILL,

    /** «Sorteado»: the roulette drew its type; the content is not stored yet. */
    DRAWN,

    /** «Lleno»: the surprise is complete ([DayFill.filled]). */
    FILLED,
}

/** The builder's state of a day whose [fill] was read: no entry is to fill, then drawn, then filled. */
internal fun fillState(fill: DayFill?): FillState = when {
    fill == null -> FillState.TO_FILL
    fill.filled -> FillState.FILLED
    else -> FillState.DRAWN
}

/**
 * How a day shows in the grid (boards Main, Cal-Armo and Cal-Deuda): its
 * number's [tone], [outlined] while not open yet, a [lock] under it, the
 * pencil [overlay], the debt's [tinted] cell, its surprise type's [glyph]
 * under the number, on the builder's grid its [fill] state, and whether the
 * day was left [empty]: by the midnight job, or on the builder's grid once its
 * midnight passed with no complete surprise.
 */
internal data class DayLook(
    val tone: DayTone,
    val outlined: Boolean = false,
    val lock: Boolean = false,
    val overlay: DayOverlay? = null,
    val tinted: Boolean = false,
    val glyph: SurpriseType? = null,
    val fill: FillState? = null,
    val empty: Boolean = false,
)

/**
 * The look of [day] on [today], at [now]. In order: a day left empty is a
 * muted number under the pencil X, except in a grace month ([CalendarDay.grace]),
 * whose empty days cost no X; the builder's grid follows [builderLook]; a
 * recipient's day not open yet is an outlined number with a lock, the same check
 * that makes a tap say it is closed; a day the debt keeps closed ([blocked]:
 * Cal-Deuda) is primary with a lock on a tint; today is primary in the pencil
 * circle; any other day is open, in ink. Today and the open days show their type
 * once [fills] holds it: for the recipient, [fills] holds only the days they
 * opened ([fillsShown]; board Main). A [special] day's outline or ink is gold.
 * [fills]: null while they load; [fillsComplete]: whether every read went
 * through ([DayFillReading.complete]).
 */
internal fun dayLook(
    day: CalendarDay,
    isBuilder: Boolean,
    now: Instant,
    today: LocalDate,
    special: Boolean,
    blocked: Boolean = false,
    fills: Map<String, DayFill>? = null,
    fillsComplete: Boolean = true,
): DayLook {
    val isToday = day.date == today
    val type = fills?.get(day.id)?.type
    return when {
        // Left empty by the midnight job, or by opening before its calendar was made: the X only for one it cost.
        day.leftEmpty -> DayLook(DayTone.MUTED, overlay = if (day.costAnX) DayOverlay.X else null, empty = true)
        isBuilder -> builderLook(
            fill = fills?.get(day.id),
            read = fills != null,
            complete = fillsComplete,
            special = special,
            isToday = isToday,
            closed = isClosedForFilling(day.unlockAt, now, isEmpty = false),
        )
        day.unlockAt.isAfter(now) -> DayLook(if (special) DayTone.ACCENT else DayTone.MUTED, outlined = true, lock = true)
        blocked -> DayLook(DayTone.PRIMARY, lock = true, tinted = true)
        isToday -> DayLook(DayTone.PRIMARY, overlay = DayOverlay.TODAY_CIRCLE, glyph = type)
        else -> DayLook(if (special) DayTone.ACCENT else DayTone.INK, glyph = type)
    }
}

/**
 * A day of the builder's grid not left empty by the midnight job (board
 * Cal-Armo; its days are never locked, and the debt's tint is the recipient's),
 * today in its pencil circle. Until the fills are [read] it waits faint
 * ([faintTone]), claiming no state (L41). Once its midnight has passed ([closed],
 * BuilderDay's isClosedForFilling) without a complete surprise, it can no longer
 * be filled: it is empty, muted, with no X until the midnight job's mark says it
 * cost one. A closed day with no fill in a reading that is not [complete] may
 * have been filled (its read may have failed), so it waits faint until a reading
 * has it (T4b2's recheck). Otherwise its [FillState]: «Lleno» in ink over its
 * type, «Sorteado» outlined in ink over its muted type, «Por llenar» outlined and
 * muted. Gold on a [special] day, waiting faint too (L55).
 */
private fun builderLook(
    fill: DayFill?,
    read: Boolean,
    complete: Boolean,
    special: Boolean,
    isToday: Boolean,
    closed: Boolean,
): DayLook {
    val circle = if (isToday) DayOverlay.TODAY_CIRCLE else null
    val ink = if (special) DayTone.ACCENT else DayTone.INK
    val state = fillState(fill)
    return when {
        !read -> DayLook(faintTone(special), overlay = circle)
        closed && fill == null && !complete -> DayLook(faintTone(special), overlay = circle)
        closed && state != FillState.FILLED -> DayLook(DayTone.MUTED, overlay = circle, empty = true)
        state == FillState.FILLED -> DayLook(ink, overlay = circle, glyph = fill?.type, fill = state)
        state == FillState.DRAWN -> DayLook(ink, outlined = true, overlay = circle, glyph = fill?.type, fill = state)
        else -> DayLook(if (special) DayTone.ACCENT else DayTone.MUTED, outlined = true, overlay = circle, fill = state)
    }
}

/** What sits under a day's number. */
internal enum class UnderNumber {
    NONE,

    /** A day not open yet, or kept closed by the debt. */
    LOCK,

    /** The surprise type's glyph. */
    GLYPH,

    /** An opened day whose type is loading or could not be read: the glyph's room, so the number does not move. */
    GLYPH_ROOM,

    /** «Por llenar»'s dashed line (board Cal-Armo). */
    DASH,
}

/** What [look] puts under its number ([UnderNumber]). */
internal fun underNumber(look: DayLook): UnderNumber = when {
    look.glyph != null -> UnderNumber.GLYPH
    look.fill == FillState.TO_FILL -> UnderNumber.DASH
    look.lock -> UnderNumber.LOCK
    look.overlay == null && !look.outlined && (look.tone == DayTone.INK || look.tone == DayTone.ACCENT) -> UnderNumber.GLYPH_ROOM
    else -> UnderNumber.NONE
}

/** A surprise type's glyph under a day's number, in dp (boards Main and Cal-Armo). */
private const val DAY_GLYPH_DP = 12f

/** The lock under a closed day's number, in dp. */
private const val DAY_LOCK_DP = 9f

/** «Por llenar»'s dashed line under the number: 2 dp of air over a 1.5 dp line. */
private const val DAY_DASH_DP = 3.5f

/**
 * The room under a day's number, in dp, for what [underNumber] puts there. On
 * the builder's grid it is always the glyph's, whatever the day's state, so no
 * number moves when the fills come in (T4b2's verifier, L41); the recipient's
 * grid keeps each its own.
 */
internal fun underNumberDp(look: DayLook, isBuilder: Boolean): Float =
    if (isBuilder) {
        DAY_GLYPH_DP
    } else {
        when (underNumber(look)) {
            UnderNumber.NONE -> 0f
            UnderNumber.LOCK -> DAY_LOCK_DP
            UnderNumber.GLYPH, UnderNumber.GLYPH_ROOM -> DAY_GLYPH_DP
            UnderNumber.DASH -> DAY_DASH_DP
        }
    }

/**
 * What a screen reader hears for a day of the grid: «Día 4», the name of the
 * [special] day it is (the couple's name for one of their own dates, answer
 * 102), «cerrado» while [locked], «quedó vacío» once left empty (a grace month's
 * day too, and on the builder's grid a day whose midnight passed with no
 * complete surprise), then what its [look] shows: on the builder's grid its fill
 * state in the legend's words (board Cal-Armo), and the type, as the album
 * speaks it.
 */
internal fun dayDescription(day: CalendarDay, special: SpecialDay?, locked: Boolean, look: DayLook): String =
    listOfNotNull(
        "Día ${day.number}",
        special?.name,
        if (locked) "cerrado" else null,
        if (day.leftEmpty || look.empty) "quedó vacío" else null,
        when (look.fill) {
            FillState.FILLED -> "lleno"
            FillState.DRAWN -> "sorteado"
            FillState.TO_FILL -> "por llenar"
            null -> null
        },
        look.glyph?.let(::spokenType),
    ).joinToString(", ")

/**
 * The days of [loaded] whose fills are read (see [loadDayFills]): never one
 * left empty, which holds none; for the builder every other day; for the
 * recipient only the days open at [now] that they [opened] (null while those
 * load), the only ones whose type their grid shows ([fillsShown]), so an
 * unopened day's type is not even read.
 */
internal fun fillDayIds(loaded: LoadedCalendar, isBuilder: Boolean, now: Instant, opened: Set<String>?): List<String> =
    loaded.days.filter { day ->
        !day.leftEmpty && (isBuilder || hasPassed(day.unlockAt, now) && opened?.contains(day.id) == true)
    }.map { it.id }

/**
 * The [fills] a grid shows: the builder's, every day's («Tú lo armas: ves todos
 * los días»); the recipient's, only the days they [opened] (null while those
 * load: none), so the type of a surprise not opened yet is never shown nor
 * spoken (board Main; the waiting sheet never names it either).
 */
internal fun fillsShown(fills: Map<String, DayFill>?, isBuilder: Boolean, opened: Set<String>?): Map<String, DayFill>? =
    if (isBuilder) fills else opened?.let { seen -> fills?.filterKeys { it in seen } }

/**
 * Board Cal-Armo's «Por llenar» card: the [count] of days the builder may
 * still fill and has not ([FillState.TO_FILL] or [FillState.DRAWN]), and the
 * [next] of them, with the type it drew ([nextType]) if any.
 */
internal data class ToFill(val count: Int, val next: CalendarDay?, val nextType: SurpriseType?)

/**
 * The «Por llenar» card from [days] and their [fills] at [now]: a day may still
 * be filled until it opens and never once left empty (BuilderDay's
 * isClosedForFilling, the rule its grid shows as empty).
 */
internal fun toFill(days: List<CalendarDay>, fills: Map<String, DayFill>, now: Instant): ToFill {
    val left = days
        .filter { !isClosedForFilling(it.unlockAt, now, isEmpty = it.emptyAt != null) && fillState(fills[it.id]) != FillState.FILLED }
        .sortedBy { it.date }
    val next = left.firstOrNull()
    return ToFill(count = left.size, next = next, nextType = next?.let { fills[it.id]?.type })
}

/** The «Por llenar» count's unit: «días», «día» for one. */
internal fun daysWord(count: Int): String = if (count == 1) "día" else "días"

private val weekdayAndNumber = DateTimeFormatter.ofPattern("EEEE d", spanish)

/** The «Por llenar» card's last line: «El próximo: viernes 11, un vale», without the type when none was drawn. */
internal fun nextToFillLine(day: CalendarDay, type: SurpriseType?): String =
    "El próximo: ${weekdayAndNumber.format(day.date)}" + type?.let { ", ${spokenType(it)}" }.orEmpty()

/** A day number's size on the boards. */
private const val DAY_NUMBER_SP = 25f

/** "20", the widest two digits in Alfa Slab One, in ems (0.649 + 0.732). */
private const val WIDEST_DAY_EM = 1.381f

/** The share of a cell's width a day number may take. */
private const val CELL_FILL = 0.92f

/**
 * A day number's size in sp: the boards' 25, shrunk only when the phone's
 * font size would make the widest two digits overflow a [cellWidthDp] cell.
 */
internal fun dayNumberSp(cellWidthDp: Float, fontScale: Float): Float =
    minOf(DAY_NUMBER_SP, cellWidthDp * CELL_FILL / WIDEST_DAY_EM / fontScale)

/**
 * The title, with the [account] button on its row at the right edge, top-aligned (T8, board
 * Cuenta-Hoja: the single entry for the album, the notices, the colors and signing out). The
 * title is S6's display: a long one shrinks to stay on one line, down to 24 sp, and only past that
 * wraps beside the button; it is never cut, so a long name keeps its year (UX 1.1.0, item b,
 * [DisplayTitle]). As board Cal-Armo spaces them under the status bar: the row 8 dp down
 * ([HEADER_TOP]), the title 6 more ([TITLE_TOP]), so the title and the button's 36 dp circle,
 * centered in its 48 dp, both start 14 dp below the bar (L69, FAIL 2).
 */
@Composable
private fun Header(title: String, account: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = HEADER_TOP),
    ) {
        DisplayTitle(
            text = title,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .padding(top = TITLE_TOP)
                .semantics { heading() },
        )
        account()
    }
}

/** Board Cal-Armo's header padding above the title's row. */
private val HEADER_TOP = 8.dp

/** Board Cal-Armo's title margin inside the header: (48 - 36) / 2, where the account circle starts. */
private val TITLE_TOP = 6.dp

/** What the calendar and the album say while they load: TalkBack hears it on their skeletons. */
internal const val LOADING_TEXT = "Cargando…"

/**
 * A failure that came after the calendars showed (UX S4): they stay, and this
 * status line under the header says it, with «Reintentar» under it.
 */
@Composable
private fun LoadFailedLine(onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EditorStatus(text = CALENDAR_LOAD_FAILED, failed = true, placement = StatusPlacement.UNDER_CONTROL)
        SecondaryButton(
            text = RETRY_TEXT,
            onClick = onRetry,
            compact = true,
            modifier = Modifier.padding(top = Spacing.TextToControl),
        )
    }
}

/** The skeletons' ink: the grid's rule (as the day's skeleton and Album-Mes draw it). */
@Composable
internal fun skeletonInk(): Color = LocalPalette.current.muted.copy(alpha = 0.28f)

/**
 * The page while its calendars load (UX S4): the countdown's sheet and the
 * month's ruled weeks, each day a block where its number goes, still and in
 * the grid's rule ink. TalkBack hears [spoken], as it heard the text before.
 */
@Composable
private fun CalendarSkeleton(spoken: String) {
    val ink = skeletonInk()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        // The sheet: its band, then its face with the number's place.
        Column(modifier = Modifier.padding(top = 22.dp).fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(ink, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
            )
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SkeletonSheetFace)
                    .border(1.dp, ink)
                    .padding(horizontal = 16.dp),
            ) {
                Box(Modifier.size(width = 64.dp, height = 72.dp).background(ink, MaterialTheme.shapes.small))
            }
        }
        // The month's line, then its weeks.
        Box(
            Modifier
                .padding(top = 26.dp)
                .size(width = 128.dp, height = 22.dp)
                .background(ink, MaterialTheme.shapes.small),
        )
        Column(modifier = Modifier.padding(top = 14.dp).fillMaxWidth()) {
            repeat(SKELETON_WEEKS) { SkeletonWeek(ink, height = 56.dp) }
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
        }
    }
}

/** One week of a skeleton's grid, the calendar's or the album's: a row [height] tall under its rule, a block in each day's place. */
@Composable
internal fun SkeletonWeek(ink: Color, height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                drawRect(ink, Offset.Zero, Size(size.width, 1.dp.toPx()))
                val cell = size.width / 7
                val block = Size(18.dp.toPx(), 14.dp.toPx())
                val corner = CornerRadius(2.dp.toPx())
                repeat(7) { day ->
                    val left = cell * day + (cell - block.width) / 2
                    drawRoundRect(ink, Offset(left, (size.height - block.height) / 2), block, corner)
                }
            },
    )
}

/** The skeleton sheet's face, under its band: about the countdown's. */
private val SkeletonSheetFace = 120.dp

/** A skeleton's weeks: a month's usual five. */
internal const val SKELETON_WEEKS = 5

/** A role tab's least height: the touch target's (UX S6, K7). */
internal val TabMinHeight = 48.dp

/** The leaving tab's underline fades on this curve (U1). */
private val UnderlineLeaveEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

/** A tab's pencil underline: how much of it is drawn, and how much it shows. */
private class TabInk(shown: Boolean) {
    val progress = Animatable(if (shown) 1f else 0f)
    val alpha = Animatable(if (shown) 1f else 0f)

    suspend fun snap(shown: Boolean) {
        val value = if (shown) 1f else 0f
        progress.snapTo(value)
        alpha.snapTo(value)
    }
}

/**
 * The board's two text tabs over a rule, with the pencil underline under the
 * active one (the motion index, "The tab underline"). On a tap the old
 * underline fades (U1) while the new one draws on (U2), and the content
 * switches at once (U3); on first show, at animator scale 0 and when the role
 * changes without a tap, the underline just sits under the active tab. No
 * haptics: switching is navigation, not news.
 */
@Composable
private fun RoleTabs(
    roles: List<Pair<Role, String>>,
    selected: Role,
    onSelect: (Role) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    // One per tab: a quick double switch cuts the leaving one short.
    val inks = remember { Role.entries.associateWith { TabInk(shown = it == selected) } }
    val underlined = remember { arrayOf(selected) }
    var tapped by remember { mutableStateOf<Role?>(null) }

    LaunchedEffect(selected) {
        val leaving = underlined[0]
        if (leaving == selected) return@LaunchedEffect
        underlined[0] = selected
        val byFinger = tapped == selected
        tapped = null
        val old = inks.getValue(leaving)
        val new = inks.getValue(selected)
        if (!byFinger || !animatorsEnabled()) {
            old.snap(shown = false)
            new.snap(shown = true)
            return@LaunchedEffect
        }
        new.alpha.snapTo(1f)
        new.progress.snapTo(0f)
        launch {
            if (old.progress.value < 1f) {
                // Still drawing on: it never finished, so it goes at once.
                old.snap(shown = false)
            } else {
                old.alpha.animateTo(0f, tween(durationMillis = 90, easing = UnderlineLeaveEasing))
                old.progress.snapTo(0f)
            }
        }
        new.progress.animateTo(1f, tween(durationMillis = 180, easing = PencilEasing))
    }

    val rule = palette.muted.copy(alpha = 0.3f)
    // At a large font size a label wraps and its tab grows; both stay on the rule.
    Row(
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val line = 1.dp.toPx()
                drawRect(rule, Offset(0f, size.height - line), Size(size.width, line))
            }
            .selectableGroup(),
    ) {
        roles.forEach { (role, label) ->
            val active = role == selected
            val ink = inks.getValue(role)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = TabMinHeight)
                    .selectable(
                        selected = active,
                        role = SemanticsRole.Tab,
                        onClick = {
                            if (!active) tapped = role
                            onSelect(role)
                        },
                    ),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (active) colors.onSurface else palette.muted,
                )
                PencilMark(
                    asset = PencilAsset.TAB_UNDERLINE,
                    color = colors.primary,
                    progress = { ink.progress.value },
                    modifier = Modifier
                        .matchParentSize()
                        .tabUnderline()
                        .graphicsLayer { alpha = ink.alpha.value },
                )
            }
        }
    }
}

/**
 * The underline's box on the board: 2 dp past each side of the tab, 8 dp high,
 * centered on the tab's lower edge, so the pencil crosses the rule.
 */
private fun Modifier.tabUnderline(): Modifier = layout { measurable, constraints ->
    val overhang = 2.dp.roundToPx()
    val height = 8.dp.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + 2 * overhang, height))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(-overhang, constraints.maxHeight - height / 2)
    }
}

/**
 * The countdown on its sheet, with the builder's line on it (board Cal-Armo);
 * no sheet while either member owes ([coupleOwes]). At today's [ritual] the sheet
 * with the [lastCount] the person saw lies on top and tears off (decision 2: one
 * sheet whatever the gap). A calendar for one of the couple's own dates counts
 * down to the name [dates] give it (answer 107).
 */
@Composable
private fun CalendarInfo(
    calendar: Calendar,
    dates: CoupleDates,
    isBuilder: Boolean,
    coupleOwes: Boolean,
    now: Instant,
    ritual: DailyRitual,
    lastCount: Long?,
) {
    val (sheet, hint) = calendarInfo(countdownSheet(calendar, now, dates), isBuilder, coupleOwes)
    if (sheet != null) {
        val old = if (ritual.sheetGone) null else countdownSheetAt(calendar, tornCount(lastCount, daysLeft(calendar, now)), dates)
        val tear = ritual.tear
        val torn = remember(ritual, old, hint) {
            if (old == null || tear == null) {
                null
            } else {
                TornSheet(
                    tear = tear,
                    lift = { ritual.lift.value },
                    fall = { ritual.fall.value },
                    alpha = { ritual.sheetAlpha.value },
                ) { SheetFace(old, hint) }
            }
        }
        CountdownOnSheet(sheet, hint, torn)
    } else if (hint != null) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 22.dp),
        )
    }
}

/**
 * The countdown on the almanac's sheet (board "Main"): "Faltan" over the big
 * number, "días para Navidad" beside it, and the date, or for the builder
 * their line ([hint], board Cal-Armo); on the day itself, only "¡Hoy es
 * Navidad!". A screen reader hears it as one sentence. The [torn] sheet, at
 * the ritual, falls across the page below, so the sheet sits above it.
 */
@Composable
private fun CountdownOnSheet(sheet: CountdownSheet, hint: String?, torn: TornSheet?) {
    AlmanacSheet(
        label = "ALMANAQUE ${sheet.year}",
        modifier = Modifier
            .zIndex(1f)
            .padding(top = 22.dp)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(sheet.spoken, hint).joinToString(". ")
            },
        torn = torn,
    ) {
        SheetFace(sheet, hint)
    }
}

/** The smallest the sheet's name block shrinks to, in sp (answer 107's UX spec). */
internal const val SHEET_NAME_MIN_SP = 18

/** The lines the sheet's name block shrinks to fit, «días para» included. */
internal const val SHEET_NAME_LINES = 4

/** How the sheet's name block lays out at one size: its [lines], and whether a word is split across two of them ([overflows]). */
internal data class SheetFit(val lines: Int, val overflows: Boolean)

/**
 * Whether a line of [text] ends inside a word: the line breaker splits a word
 * wider than the line between two of its letters, and only adds a line for it
 * (a soft-wrapped layout never reports a width overflow). [lineEnds] are the
 * offsets where each line but the last ends; a line that ends at a space, a
 * hyphen or a hard break splits nothing.
 */
internal fun breaksAWord(text: String, lineEnds: List<Int>): Boolean =
    lineEnds.any { end -> end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit() }

/**
 * The smallest the sheet's name block goes to keep a word whole, in sp: the
 * size every name could shrink to before names (a 3-digit count on a 360 dp
 * phone leaves «aniversario» less than its width at 18).
 */
internal const val SHEET_WORD_MIN_SP = 13

/**
 * The size of the sheet's name block in whole sp, from [maxSp] down to
 * [SHEET_NAME_MIN_SP], 1 sp a step ([fitAt] lays it out at a size), never
 * splitting a word: the largest that keeps it on its [unwrappedLines], the
 * name on its own line as before names (the day's sentence on one); when none
 * does, the largest that fits it in [SHEET_NAME_LINES] lines; when none does
 * either, [SHEET_NAME_MIN_SP] if it keeps every word whole there, where it
 * takes the lines it needs and the sheet grows. When even that splits a word,
 * the largest size below it, down to [SHEET_WORD_MIN_SP], that keeps them
 * whole; past that, [SHEET_NAME_MIN_SP]. It is never cut.
 */
internal fun sheetNameSizeSp(maxSp: Int, unwrappedLines: Int, fitAt: (Int) -> SheetFit): Int {
    var withinLines: Int? = null
    var wholeAtMin = false
    for (sp in maxSp downTo SHEET_NAME_MIN_SP) {
        val fit = fitAt(sp)
        if (fit.overflows) continue
        if (fit.lines <= unwrappedLines) return sp
        if (withinLines == null && fit.lines <= SHEET_NAME_LINES) withinLines = sp
        if (sp == SHEET_NAME_MIN_SP) wholeAtMin = true
    }
    if (withinLines != null) return withinLines
    if (wholeAtMin) return SHEET_NAME_MIN_SP
    return (SHEET_NAME_MIN_SP - 1 downTo SHEET_WORD_MIN_SP).firstOrNull { !fitAt(it).overflows } ?: SHEET_NAME_MIN_SP
}

/** [sheetNameSizeSp] as Compose's auto-size, laid out with no line limit. */
private data class SheetNameAutoSize(val maxSp: Int) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        sheetNameSizeSp(maxSp, unwrappedLines = text.count { it == '\n' } + 1) { sp ->
            val layout = performLayout(constraints, text, sp.sp)
            val lineEnds = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
            SheetFit(layout.lineCount, breaksAWord(text.text, lineEnds))
        }.sp
}

/** What a countdown sheet reads (see [CountdownOnSheet]). */
@Composable
private fun SheetFace(sheet: CountdownSheet, hint: String?) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    // The name block is never cut (answer 107): a name shrinks to stay on its own
    // line, as before names; a long one, the couple's own, to fit its lines
    // ([sheetNameSizeSp]), never splitting a word, and past that the sheet grows.
    // At a large font size it keeps its size and wraps, as before.
    val fits = LocalDensity.current.fontScale <= 1.15f
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (sheet.number != null) {
            Column {
                sheet.lead?.let { Text(text = it, style = typography.titleSmall, color = colors.onSurface) }
                Text(text = "${sheet.number}", style = typography.displayLarge, color = colors.primary)
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            BasicText(
                text = sheet.rest,
                // The line shrinks with the words, so a smaller size keeps its spacing.
                style = typography.headlineSmall.lineInEm().copy(color = colors.onSurface),
                autoSize = if (fits) SheetNameAutoSize(maxSp = typography.headlineSmall.fontSize.value.toInt()) else null,
            )
            Text(text = hint ?: sheet.date, style = typography.bodySmall, color = LocalPalette.current.muted)
        }
    }
}

/**
 * The month over the grid: «Diciembre» and «2026» (boards Main and Cal-Armo).
 * A screen reader hears it as a heading. The builder's colors are on the
 * account sheet (board Cuenta-Colores).
 */
@Composable
private fun MonthLine(calendar: Calendar) {
    val month = calendar.month()
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 26.dp)
            .clearAndSetSemantics {
                contentDescription = monthFormat.format(month).replaceFirstChar { it.titlecase(spanish) }
                heading()
            },
    ) {
        Text(
            text = monthNameFormat.format(month).replaceFirstChar { it.titlecase(spanish) },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = "${month.year}",
            style = MaterialTheme.typography.labelLarge,
            color = LocalPalette.current.muted,
            softWrap = false,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/**
 * Whether a notice saying [message] scrolls into view: once per notice, so not
 * when the page comes back to it from a day ([brought]: the message it last
 * brought into view, kept with the page's saveable state).
 */
internal fun noticeBringsIntoView(message: String, brought: String?): Boolean = message != brought

/**
 * What a notice [width] by [height] asks the page to show: itself and [below]
 * more under it, so it stops clear of the navigation bar (window 2, item 12).
 */
internal fun noticeViewRect(width: Float, height: Float, below: Float): Rect = Rect(0f, 0f, width, height + below)

/**
 * Why a tap did not open the day, under the grid with the board's lock (Cal-Deuda).
 * The page scrolls, so each new message is scrolled into view: the tapped day may
 * sit high on the page, with the notice below the fold. It stops at the navigation
 * bar plus 24, where the action blocks sit ([noticeViewRect]).
 */
@Composable
private fun Notice(message: String) {
    val inView = remember { BringIntoViewRequester() }
    var brought by rememberSaveable { mutableStateOf<String?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val below = WindowInsets.navigationBars.getBottom(density) + with(density) { Spacing.ActionBlockBottom.toPx() }
    LaunchedEffect(message) {
        if (noticeBringsIntoView(message, brought)) {
            brought = message
            val laid = snapshotFlow { size }.first { it.height > 0 }
            inView.bringIntoView(noticeViewRect(laid.width.toFloat(), laid.height.toFloat(), below))
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(inView)
            .onSizeChanged { size = it }
            .padding(top = 14.dp),
    ) {
        Icon(
            imageVector = LockGlyph,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * The calendar's month (the album draws its own, AlbumGrid): the weekdays and
 * the weeks, each a row of 56 dp under a rule (board Main), laid out whole:
 * the page around it scrolls. [blocked]: the days the debt keeps closed.
 * [inkFor]: how each pencil mark draws on; null draws it whole. [unlockingDay]:
 * today while the [ritual] unlocks it. [fills]: the days' surprises, null while
 * they load (see [dayLook]). [opens]: whether a tap opens the day (its press
 * gives haptics); [flights]: the day's flight keys for the cell that holds them.
 */
@Composable
private fun CalendarGrid(
    loaded: LoadedCalendar,
    isBuilder: Boolean,
    now: Instant,
    dates: CoupleDates,
    onDayClick: (day: CalendarDay, locked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    blocked: (CalendarDay) -> Boolean = { false },
    inkFor: (CalendarDay, DayOverlay) -> MarkInk? = { _, _ -> null },
    ritual: DailyRitual? = null,
    unlockingDay: LocalDate? = null,
    fills: Map<String, DayFill>? = null,
    fillsComplete: Boolean = true,
    opens: (day: CalendarDay, locked: Boolean) -> Boolean = { _, locked -> !locked },
    flights: DayFlights? = null,
    onDayPressCancel: () -> Unit = {},
    onDayPress: (CalendarDay) -> Unit = {},
) {
    val calendar = loaded.calendar
    val today = now.atZone(calendar.timeZone).toLocalDate()
    val rule = LocalPalette.current.muted.copy(alpha = 0.28f)
    val weeks = (List<CalendarDay?>(leadingBlanks(calendar.month())) { null } + loaded.days).chunked(7)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cellWidth = maxWidth.value / 7
        val numberSize = dayNumberSp(cellWidth, LocalDensity.current.fontScale)
        Column {
            WeekdayHeader()
            weeks.forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(DAY_ROW_DP.dp)
                        .drawBehind { drawRect(rule, Offset.Zero, Size(size.width, DAY_RULE_DP.dp.toPx())) },
                ) {
                    week.forEach { day ->
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (day != null) {
                                // This check only drives the UI; the real lock lives in firestore.rules.
                                val locked = !isBuilder && day.unlockAt.isAfter(now)
                                val special = specialDayOn(day.date, dates)
                                val look = dayLook(day, isBuilder, now, today, special != null, blocked(day), fills, fillsComplete)
                                val unlock = ritual?.takeIf { day.date == unlockingDay }
                                val cellDay = OpenDayKey(calendar.id, day.id, isBuilder)
                                DayCell(
                                    day = day,
                                    look = look,
                                    isBuilder = isBuilder,
                                    special = special,
                                    locked = locked,
                                    numberSize = numberSize,
                                    cellWidth = cellWidth,
                                    onClick = { onDayClick(day, locked) },
                                    onPressCancel = onDayPressCancel,
                                    onPress = { onDayPress(day) },
                                    ink = look.overlay?.let { inkFor(day, it) },
                                    unlock = unlock?.let { it to lookBeforeOpening(day, isBuilder, special != null, fills) },
                                    opens = opens(day, locked),
                                    // An outlined number fades into the header's solid ink (judge Q1).
                                    numberFlight = flights?.cell(cellDay, DayFlightKey.number(calendar.id, day.date), fades = look.outlined)
                                        ?: Modifier,
                                    glyphFlight = flights?.cell(cellDay, DayFlightKey.glyph(calendar.id, day.date)) ?: Modifier,
                                )
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(rule),
            )
        }
    }
}

/** L to D over the grid, Sunday in primary (board Main); each one's full name for a screen reader. */
@Composable
private fun WeekdayHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    ) {
        weekdays.forEachIndexed { index, (initial, name) ->
            Text(
                text = initial,
                textAlign = TextAlign.Center,
                style = AlmanacType.weekday,
                color = if (index == weekdays.lastIndex) MaterialTheme.colorScheme.primary else LocalPalette.current.muted,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = name },
            )
        }
    }
}

/**
 * A day of the grid in its [look], its pencil mark drawn on with [ink], and
 * under its number what [underNumber] puts there. While the ritual [unlock]s
 * it, it starts from its look before opening: the lock fades (U1) as the
 * number fills and drops into its place (U2).
 *
 * A press (abrir-dia O1-O2) shows the batch's veil and scales the content to
 * 0.95 from the touch-down, held while the finger stays, and cancelled once
 * the page scrolls; a day that [opens] gives `VIRTUAL_KEY` on the touch-down
 * and `VIRTUAL_KEY_RELEASE` at a tap's lift ([cellPressEnd]); a cancelled
 * press (O1c) calls [onPressCancel]. [numberFlight] and [glyphFlight] go on
 * its number and its type glyph, the open's shared elements.
 */
@Composable
private fun DayCell(
    day: CalendarDay,
    look: DayLook,
    isBuilder: Boolean,
    special: SpecialDay?,
    locked: Boolean,
    numberSize: Float,
    cellWidth: Float,
    onClick: () -> Unit,
    ink: MarkInk?,
    unlock: Pair<DailyRitual, DayLook>?,
    opens: Boolean = !locked,
    numberFlight: Modifier = Modifier,
    glyphFlight: Modifier = Modifier,
    onPressCancel: () -> Unit = {},
    onPress: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val description = dayDescription(day, special, locked, look)
    fun toneOf(tone: DayTone): Color {
        val hue = when (toneHue(tone)) {
            DayTone.INK -> colors.onSurface
            DayTone.ACCENT -> colors.tertiary
            DayTone.PRIMARY -> colors.primary
            else -> palette.muted
        }
        return if (tone.faint) hue.copy(alpha = FAINT_ALPHA) else hue
    }
    val tone = toneOf(look.tone)
    val outline = with(LocalDensity.current) { Stroke(width = DAY_OUTLINE_DP.dp.toPx()) }
    fun numberStyle(outlined: Boolean) = AlmanacType.dayNumber.copy(
        fontSize = numberSize.sp,
        lineHeight = 1.em,
        drawStyle = if (outlined) outline else null,
    )
    val progress: (Int) -> Float = ink?.let { { stroke -> it.progress(stroke) } } ?: { 1f }
    // The press is read from the touch-down, not from the click: inside the page's scroll a
    // click holds its press back for the tap timeout, and on a quick tap sends it with the lift.
    val press = remember { MutableInteractionSource() }
    val pressScale = remember { Animatable(1f) }
    val haptics = rememberHaptics()
    val opensNow by rememberUpdatedState(opens)
    val pressCancelled by rememberUpdatedState(onPressCancel)
    val pressed by rememberUpdatedState(onPress)
    LaunchedEffect(press) {
        press.interactions.collect { interaction ->
            cellPressHaptic(interaction, opensNow)?.let(haptics::perform)
            if (cellPressReads(interaction, opensNow)) pressed()
            cellPress(interaction)?.let { step -> launch { pressScale.animateTo(step.scale, step.spec()) } }
            // A cancelled tap (O1c): the page scrolled, or the finger left the cell.
            if (interaction is PressInteraction.Cancel) pressCancelled()
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            // The press is the batch's veil, a 48 dp ink disc behind the number (abrir-dia O1).
            .indication(press, rememberPressVeil(CircleShape, PressVeilMotion.DISC))
            // Seen before the scroll and the click (the Initial pass): pressed from the touch-down,
            // released at a lift inside, cancelled once the page scrolls or the finger leaves. A down
            // a parent already took (the touch that stops a fling, the leaving page's) presses nothing.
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
            }
            // As the baseline's tiles: no role, so a screen reader says the day without «botón»,
            // and a touch target at least 48 dp wide, past the 45.7 dp a 360 dp phone gives a cell.
            // The click opens and speaks; the press above draws and buzzes.
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .semantics { contentDescription = description }
            .minimumInteractiveComponentSize()
            .then(if (look.tinted) Modifier.background(colors.primary.copy(alpha = 0.07f)) else Modifier),
    ) {
        // The number and the pencil circle scale together, pivot at the cell's centre (both are centred in it).
        val pressed = Modifier.graphicsLayer {
            scaleX = pressScale.value
            scaleY = pressScale.value
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DAY_UNDER_GAP_DP.dp),
            modifier = pressed.clearAndSetSemantics {},
        ) {
            if (unlock == null && isBuilder) {
                // A day waits faint for its fill, a special day in its gold (L55), then
                // fades into its state (L41).
                val reveal = rememberFillReveal(waiting = look.tone.faint)
                Box(contentAlignment = Alignment.Center, modifier = numberFlight) {
                    Text(
                        text = "${day.number}",
                        style = numberStyle(outlined = false),
                        color = toneOf(faintTone(special != null)),
                        modifier = Modifier.graphicsLayer { alpha = 1f - reveal.value },
                    )
                    Text(
                        text = "${day.number}",
                        style = numberStyle(look.outlined),
                        color = tone,
                        modifier = Modifier.graphicsLayer { alpha = reveal.value },
                    )
                }
                UnderRoom(
                    look,
                    tone,
                    isBuilder = true,
                    modifier = Modifier.graphicsLayer { alpha = reveal.value },
                    glyphFlight = glyphFlight,
                )
            } else if (unlock == null) {
                Text(text = "${day.number}", style = numberStyle(look.outlined), color = tone, modifier = numberFlight)
                UnderRoom(look, tone, isBuilder = false, glyphFlight = glyphFlight)
            } else {
                // The look before opening, laid out with its lock: the number sits half the
                // lock's row higher, and drops into its place as it fills.
                val (ritual, before) = unlock
                val beforeTone = toneOf(before.tone)
                val rise = if (before.lock) RitualTiming.LOCKED_RISE_DP.dp else 0.dp
                Box(modifier = numberFlight.graphicsLayer { translationY = rise.toPx() * ritual.solid.value }) {
                    Text(
                        text = "${day.number}",
                        style = numberStyle(before.outlined),
                        color = beforeTone,
                        modifier = Modifier.graphicsLayer { alpha = 1f - ritual.solid.value },
                    )
                    Text(
                        text = "${day.number}",
                        style = numberStyle(look.outlined),
                        color = tone,
                        modifier = Modifier.graphicsLayer { alpha = ritual.solid.value },
                    )
                }
                if (before.lock) {
                    Icon(
                        imageVector = LockGlyph,
                        contentDescription = null,
                        tint = beforeTone,
                        modifier = Modifier
                            .size(9.dp)
                            .graphicsLayer { alpha = ritual.lock.value },
                    )
                } else {
                    // The builder's grid: a day keeps its fill state as it opens.
                    UnderRoom(look, tone, isBuilder, glyphFlight = glyphFlight)
                }
            }
        }
        when (look.overlay) {
            DayOverlay.TODAY_CIRCLE -> {
                // The pencil circles the date number, centred on its ink, and leaves what's under it
                // outside (UX 1.1.0, item g, answer A): around the whole day it cut through «10» and «28».
                val style = numberStyle(outlined = false)
                val numeral = rememberNumeralInk("${day.number}", style)
                val widest = rememberNumeralInk(WIDEST_DAY, style)
                val circle = rememberTodayCircle()
                val under = underNumberDp(look, isBuilder)
                val outlined = look.outlined
                val oval = remember(numeral, widest, circle, under, cellWidth, outlined) {
                    val edge = if (outlined) DAY_OUTLINE_DP / 2f else 0f
                    todayOval(
                        cellWidth = cellWidth,
                        numeral = numeralInCell(cellWidth, numeral.line, numeral.ink, under).inflate(edge),
                        // The neighbours' widest numeral, its outline included.
                        neighbour = widest.ink.width + DAY_OUTLINE_DP,
                        above = DAY_RULE_DP,
                        below = underTop(numeral.line, under),
                        circle = circle,
                    )
                }
                PencilMark(
                    asset = PencilAsset.TODAY_CIRCLE,
                    color = colors.primary,
                    alpha = 0.92f,
                    progress = progress,
                    squareness = oval.squareness,
                    modifier = Modifier
                        .matchParentSize()
                        .then(pressed)
                        .markInView(ink)
                        .todayOval(oval, cellWidth),
                )
            }
            DayOverlay.X -> PencilMark(
                asset = PencilAsset.GRID_X,
                color = colors.primary,
                alpha = 0.9f,
                progress = progress,
                modifier = Modifier
                    .matchParentSize()
                    .then(pressed)
                    .markInView(ink)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
            )
            null -> Unit
        }
    }
}

/** A row of the grid, in dp (board Main). */
internal const val DAY_ROW_DP = 56f

/** The rule across the top of each row, in dp. */
private const val DAY_RULE_DP = 1f

/** The gap between a day's number and what sits under it, in dp. */
private const val DAY_UNDER_GAP_DP = 4f

/** An outlined day number's stroke, in dp. */
private const val DAY_OUTLINE_DP = 1.1f

/** The widest day number in Alfa Slab One ([WIDEST_DAY_EM]): what a neighbour may show beside today. */
private const val WIDEST_DAY = "20"

/**
 * Where a day's numeral [ink], in dp from its [line]'s top-left, sits in its
 * [cellWidth] dp cell: the cell's column, the line over [under] dp of room
 * and the gap between them, is centred in the row and across the cell.
 */
internal fun numeralInCell(cellWidth: Float, line: Size, ink: Rect, under: Float): Rect =
    ink.translate((cellWidth - line.width) / 2f, (DAY_ROW_DP - dayColumn(line, under)) / 2f)

/** The top, in dp down its row, of what sits under a day's number: its room, or with none the next row's rule. */
internal fun underTop(line: Size, under: Float): Float =
    if (under > 0f) (DAY_ROW_DP - dayColumn(line, under)) / 2f + line.height + DAY_UNDER_GAP_DP else DAY_ROW_DP

private fun dayColumn(line: Size, under: Float): Float = line.height + if (under > 0f) DAY_UNDER_GAP_DP + under else 0f

/** A numeral's [line] as Compose lays it out and its glyphs' [ink] in it, both in dp. */
private class NumeralInk(val line: Size, val ink: Rect)

/**
 * [text]'s line in [style] and its digits' ink: Compose lays out the line, and
 * the platform's paint measures the glyphs from the same typeface at the same
 * size, from the line's baseline.
 */
@Composable
private fun rememberNumeralInk(text: String, style: TextStyle): NumeralInk {
    val measurer = rememberTextMeasurer()
    val fonts = LocalFontFamilyResolver.current
    val density = LocalDensity.current
    return remember(text, style, measurer, fonts, density) {
        val layout = measurer.measure(text, style, softWrap = false, maxLines = 1)
        val typeface = fonts.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal, style.fontStyle ?: FontStyle.Normal)
            .value as? android.graphics.Typeface
        val glyphs = android.graphics.Rect()
        android.graphics.Paint().apply {
            this.typeface = typeface
            textSize = with(density) { style.fontSize.toPx() }
        }.getTextBounds(text, 0, text.length, glyphs)
        with(density) {
            NumeralInk(
                line = Size(layout.size.width.toDp().value, layout.size.height.toDp().value),
                ink = Rect(
                    glyphs.left.toDp().value,
                    (layout.firstBaseline + glyphs.top).toDp().value,
                    glyphs.right.toDp().value,
                    (layout.firstBaseline + glyphs.bottom).toDp().value,
                ),
            )
        }
    }
}

/** Today's circle's ink, read once from its asset. */
@Composable
private fun rememberTodayCircle(): TodayCircle {
    val paths = rememberPencilPaths(PencilAsset.TODAY_CIRCLE)
    return remember(paths) { TodayCircle(paths.shape) }
}

/**
 * Today's [oval], laid out from its cell's top-left and past the cell's edges
 * where it reaches them. The cell is [cellWidth] dp across; its content may be
 * wider (the 48 dp touch target), centred on it.
 */
private fun Modifier.todayOval(oval: TodayOval, cellWidth: Float): Modifier = layout { measurable, constraints ->
    val box = oval.box
    val placeable = measurable.measure(Constraints.fixed(box.width.dp.roundToPx(), box.height.dp.roundToPx()))
    val offset = (constraints.maxWidth - cellWidth.dp.toPx()) / 2f
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place((box.left.dp.toPx() + offset).roundToInt(), box.top.dp.toPx().roundToInt())
    }
}

/** A surprise type's glyph under a day's number (boards Main and Cal-Armo). */
private val DayGlyphSize = DAY_GLYPH_DP.dp

/**
 * How much of its hue, muted ink or gold, a builder's day keeps while it waits
 * for its fill ([DayTone.faint]): at least 0.7 (UX S4), so the number still reads.
 */
internal const val FAINT_ALPHA = 0.7f

/** How long a builder's day takes to fade from waiting for its fill into its state. */
private const val FILL_REVEAL_MS = 150

/**
 * 0 while a builder's day waits for its fill, then 1 over [FILL_REVEAL_MS],
 * linear; at once with animations off ("Quitar animaciones"), as the page's
 * other motion.
 */
@Composable
private fun rememberFillReveal(waiting: Boolean): Animatable<Float, AnimationVector1D> {
    val reveal = remember { Animatable(if (waiting) 0f else 1f) }
    LaunchedEffect(waiting) {
        when {
            waiting -> reveal.snapTo(0f)
            animatorsEnabled() -> reveal.animateTo(1f, tween(FILL_REVEAL_MS, easing = LinearEasing))
            else -> reveal.snapTo(1f)
        }
    }
    return reveal
}

/**
 * The room under a day's number ([underNumberDp]) with what [underNumber] puts
 * there at its top ([UnderMark]); nothing when it has no room. [glyphFlight]
 * goes on the type's glyph.
 */
@Composable
private fun UnderRoom(
    look: DayLook,
    tone: Color,
    isBuilder: Boolean,
    modifier: Modifier = Modifier,
    glyphFlight: Modifier = Modifier,
) {
    val room = underNumberDp(look, isBuilder)
    if (room > 0f) {
        Box(contentAlignment = Alignment.TopCenter, modifier = modifier.height(room.dp)) {
            UnderMark(look, tone, glyphFlight)
        }
    }
}

/**
 * What sits under a day's number ([underNumber]): the lock in the number's
 * [tone]; the type's glyph in primary, muted on a drawn day (board Cal-Armo),
 * a seen day's second shared element ([glyphFlight], abrir-dia "A seen day");
 * its room while it loads; or «Por llenar»'s dashed line in the number's [tone].
 */
@Composable
private fun UnderMark(look: DayLook, tone: Color, glyphFlight: Modifier = Modifier) {
    when (underNumber(look)) {
        UnderNumber.NONE -> Unit
        UnderNumber.LOCK -> Icon(imageVector = LockGlyph, contentDescription = null, tint = tone, modifier = Modifier.size(9.dp))
        UnderNumber.GLYPH -> look.glyph?.let { type ->
            Icon(
                painter = painterResource(type.glyph),
                contentDescription = null,
                tint = if (look.fill == FillState.DRAWN) LocalPalette.current.muted else MaterialTheme.colorScheme.primary,
                modifier = glyphFlight.size(DayGlyphSize),
            )
        }
        UnderNumber.GLYPH_ROOM -> Spacer(Modifier.size(DayGlyphSize))
        // 14 dp of 1.5 dp dashes, 6 dp under the number, as the board's dashed border.
        UnderNumber.DASH -> Spacer(
            Modifier
                .padding(top = 2.dp)
                .size(width = 14.dp, height = 1.5.dp)
                .drawBehind {
                    val y = size.height / 2
                    drawLine(
                        color = tone,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = size.height,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                    )
                },
        )
    }
}

/**
 * The legend's items spread across the row as on board Cal-Armo, but never
 * closer than 16 dp: a [FlowRow] breaks its lines by its arrangement's
 * [spacing], so at a large font size the items wrap instead of running together
 * (window 2, item 11: at 130 % the gaps fell to 5 dp).
 */
internal object LegendArrangement : Arrangement.Horizontal {
    override val spacing: Dp = 16.dp

    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) {
        with(Arrangement.SpaceBetween) { arrange(totalSize, sizes, layoutDirection, outPositions) }
    }
}

/**
 * Board Cal-Armo's legend under the builder's grid: a number as it reads
 * «Lleno», «Sorteado», «Por llenar» or «Especial». Drawing only: each day says
 * its own state to a screen reader ([dayDescription]). At a large font size the
 * items wrap ([LegendArrangement]), 6 dp from each sample to its label.
 */
@Composable
private fun FillLegend(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val muted = LocalPalette.current.muted
    val outline = with(LocalDensity.current) { Stroke(width = 0.9.dp.toPx()) }
    val items = listOf(
        LegendItem("Lleno", colors.onSurface, outlined = false),
        LegendItem("Sorteado", colors.onSurface, outlined = true),
        LegendItem("Por llenar", muted, outlined = true),
        LegendItem("Especial", colors.tertiary, outlined = false),
    )
    FlowRow(
        horizontalArrangement = LegendArrangement,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) {
        items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "8",
                    style = AlmanacType.dayNumber.copy(
                        fontSize = 15.sp,
                        lineHeight = 1.em,
                        drawStyle = if (item.outlined) outline else null,
                    ),
                    color = item.color,
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = muted,
                )
            }
        }
    }
}

/** One entry of [FillLegend]: its [label] beside a number in [color], [outlined] or solid. */
private class LegendItem(val label: String, val color: Color, val outlined: Boolean)

/**
 * Board Cal-Armo's «Por llenar» card, on a loose sheet of the almanac: how many
 * days the builder still has to fill ([toFill]) and, when there is one, the
 * next. A screen reader hears it as one. Without a [card] yet (the fills
 * still loading), only its label holds the place, silent, so «Las X» beside
 * it keeps its width. At a large font size «días» goes under the count.
 */
@Composable
private fun ToFillCard(card: ToFill?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val muted = LocalPalette.current.muted
    if (card == null) {
        SheetCard(modifier = modifier.clearAndSetSemantics {}) {
            Text(text = "Por llenar", style = typography.labelMedium, color = muted)
        }
        return
    }
    SheetCard(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(text = "Por llenar", style = typography.labelMedium, color = muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "${card.count}",
                style = typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 40.sp),
                color = colors.primary,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = daysWord(card.count),
                style = typography.labelLarge,
                color = colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
        }
        card.next?.let { next ->
            Text(
                text = nextToFillLine(next, card.nextType),
                style = typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                color = muted,
            )
        }
    }
}
