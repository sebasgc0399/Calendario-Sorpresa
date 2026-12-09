package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.auth.SignOutButton
import com.calendariosorpresas.app.couple.CoupleSetup
import com.calendariosorpresas.app.couple.LedgerPanel
import com.calendariosorpresas.app.couple.buildBlockedNotice
import com.calendariosorpresas.app.couple.rememberLedger
import com.calendariosorpresas.app.notifications.WaitingSurpriseWindow
import com.calendariosorpresas.app.surprises.SurpriseDialog
import com.calendariosorpresas.app.surprises.hasPassed
import com.calendariosorpresas.app.ui.NoticeSoundAction
import com.calendariosorpresas.app.ui.PaletteAction
import com.calendariosorpresas.app.ui.theme.CalendarioTheme
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DEFAULT_TITLE = "Calendario de Sorpresas"

private val spanish = Locale.forLanguageTag("es")
private val dayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", spanish)

/** The switch, in this order; only the roles the user has show up. */
private val roleLabels = listOf(Role.BUILDER to "El que armo", Role.RECIPIENT to "El que abro")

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

private sealed interface ScreenState {
    data object Loading : ScreenState
    data object Error : ScreenState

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

/** The day whose surprise is open, with what the surprise dialog may need. */
private data class OpenDay(val calendarId: String, val day: CalendarDay, val isBuilder: Boolean)

/** Home for a signed-in user: the month grid of the calendar they build or open. */
@Composable
fun CalendarScreen(user: FirebaseUser, modifier: Modifier = Modifier) {
    var state by remember(user.uid) { mutableStateOf<ScreenState>(ScreenState.Loading) }
    var chosenRole by rememberSaveable(user.uid) { mutableStateOf<Role?>(null) }
    var openDay by remember { mutableStateOf<OpenDay?>(null) }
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
                    shown = loadShownCalendars(update.calendars, now, verdict),
                    all = update.calendars,
                    provisional = verdict == LoadVerdict.PROVISIONAL,
                )
            }
        } catch (e: FirebaseFirestoreException) {
            Log.w("CalendarScreen", "Could not load the calendars", e)
            state = ScreenState.Error
        }
    }

    val shown = (state as? ScreenState.Ready)?.shown.orEmpty()
    // Opening is the daily ritual, so it comes first when the user has both.
    val role = chosenRole?.takeIf { it in shown } ?: listOf(Role.RECIPIENT, Role.BUILDER).firstOrNull { it in shown }
    val current = role?.let { shown[it] }
    val paletteId = current?.calendar?.let { chosenPalettes[it.id] ?: it.palette }

    // The third X (answers 27-28 and 45): a member who owes cannot open a day
    // they have not seen yet, nor build. firestore.rules enforce it; this only
    // explains a tap. The days already seen still open (debtBlocksDay), so the
    // seen marks are read for either role, again each minute while owing: the
    // partner may open a day meanwhile.
    val ledger = rememberLedger(user.uid, reloads)
    val owesDebt = ledger?.owes(user.uid) == true
    val owingCalendarId = current?.calendar?.id?.takeIf { owesDebt }
    val seenDayIds by produceState<Set<String>?>(null, owingCalendarId, now) {
        value = owingCalendarId?.let { id ->
            try {
                loadSeenDayIds(id)
            } catch (e: FirebaseFirestoreException) {
                Log.w("CalendarScreen", "Could not load the seen days", e)
                emptySet()
            }
        }
    }

    // The calendars whose month has ended (requirement 11), from both sides.
    val album = (state as? ScreenState.Ready)?.all?.let { albumEntries(it, now) }.orEmpty()
    if (albumOpen && album.isNotEmpty()) {
        AlbumScreen(entries = album, now = now, owesDebt = owesDebt, onClose = { albumOpen = false }, modifier = modifier)
        return
    }

    // The shown calendar's colors, chosen by its builder, for both members
    // (requirement 8); the Surface paints its background and text color.
    CalendarioTheme(paletteId = paletteId) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
                modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Header(
            title = current?.calendar?.title ?: DEFAULT_TITLE,
            onAlbum = if (album.isNotEmpty()) ({ albumOpen = true }) else null,
        )
        if ((state as? ScreenState.Ready)?.provisional == true) UpdatingHint()
        when (state) {
            ScreenState.Loading -> Status("Cargando…")
            ScreenState.Error -> Status("No se pudo cargar el calendario.")
            is ScreenState.Ready -> if (role == null || current == null) {
                Status("Todavía no hay ningún calendario.")
                // The only call site of pairing: once paired, reload to create and show the calendars.
                CoupleSetup(
                    user = user,
                    birthdays = BIRTHDAYS,
                    onPaired = {
                        state = ScreenState.Loading
                        reloads++
                    },
                )
            } else {
                val isBuilder = role == Role.BUILDER
                if (shown.size > 1) {
                    RoleSwitch(
                        roles = roleLabels.filter { (option, _) -> option in shown },
                        selected = role,
                        onSelect = {
                            chosenRole = it
                            notice = null
                        },
                    )
                }
                CalendarInfo(current.calendar, isBuilder, now)
                        if (isBuilder) {
                            PaletteAction(
                                calendarId = current.calendar.id,
                                paletteId = paletteId,
                                onPaletteChange = { chosenPalettes = chosenPalettes + (current.calendar.id to it) },
                            )
                        }
                ledger?.let { LedgerPanel(uid = user.uid, ledger = it, modifier = Modifier.padding(top = 8.dp)) }
                MonthGrid(
                    loaded = current,
                    isBuilder = isBuilder,
                    now = now,
                    onDayClick = { day, locked ->
                        val seen = seenDayIds?.contains(day.id) == true
                        if (locked) {
                            val opens = dayFormat.format(day.unlockAt.atZone(current.calendar.timeZone))
                            notice = "El día ${day.number} se abre el $opens."
                        } else if (
                            debtBlocksDay(
                                owesDebt,
                                seen,
                                day.emptyAt,
                                pastForBuilder = isBuilder && hasPassed(day.unlockAt, now),
                            )
                        ) {
                            // "No puede armar ni abrir, hasta pagar": the why, instead of the editor,
                            // the roulette or a surprise never opened.
                            notice = if (isBuilder) {
                                // owesDebt comes from the ledger, so it is there.
                                ledger?.let { buildBlockedNotice(it, user.uid) }
                            } else {
                                "El día ${day.number} está bloqueado por la deuda: se abre cuando tu pareja toque «Ya me pagó»."
                            }
                        } else {
                            notice = null
                            openDay = OpenDay(current.calendar.id, day, isBuilder)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                notice?.let { message ->
                    Text(
                        text = message,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
        }

    // The only call site of the surprise dialog (front B owns its signature).
    openDay?.let { open ->
        SurpriseDialog(
            calendarId = open.calendarId,
            dayId = open.day.id,
            dayNumber = open.day.number,
            unlockAt = open.day.unlockAt,
            isBuilder = open.isBuilder,
            isSpecialDay = specialDayOn(open.day.date) != null,
            onClose = { openDay = null },
        )
    }

    // The half-screen window when a surprise is waiting (front C, requirement 7).
    shown[Role.RECIPIENT]?.let { opening ->
        WaitingSurpriseWindow(opening) { day ->
            chosenRole = Role.RECIPIENT
            openDay = OpenDay(opening.calendar.id, day, isBuilder = false)
        }
    }
    }
}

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
 * the builder, a voucher's redemption); a day the midnight job left empty
 * ([emptyAt]) opens to say so. A day whose midnight has passed opens for its
 * builder ([pastForBuilder]), read-only or closed: no editor or roulette shows
 * there, and builder tiles are never locked.
 */
internal fun debtBlocksDay(
    owesDebt: Boolean,
    seen: Boolean,
    emptyAt: Instant?,
    pastForBuilder: Boolean = false,
): Boolean = owesDebt && !seen && emptyAt == null && !pastForBuilder

/**
 * The title, the album's entry once a month has ended ([onAlbum]), this phone's
 * midnight notice ("Avisos", answer 55: each one decides on their own phone, so
 * it shows in both roles), and signing out.
 */
@Composable
private fun Header(title: String, onAlbum: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        onAlbum?.let { TextButton(onClick = it) { Text("Álbum") } }
        NoticeSoundAction()
        SignOutButton()
    }
}

/** While the screen shows the phone's cache: something may still be missing. */
@Composable
private fun UpdatingHint() {
    Text(
        text = "Actualizando…",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Status(message: String) {
    Text(
        text = message,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
    )
}

@Composable
private fun RoleSwitch(roles: List<Pair<Role, String>>, selected: Role, onSelect: (Role) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        roles.forEachIndexed { index, (role, label) ->
            SegmentedButton(
                selected = role == selected,
                onClick = { onSelect(role) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = roles.size),
            ) {
                Text(label)
            }
        }
    }
}

/** The countdowns, the builder's hint and the month name above the grid. */
@Composable
private fun CalendarInfo(calendar: Calendar, isBuilder: Boolean, now: Instant) {
    countdown(calendar, now)?.let { text ->
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    SpecialCountdowns(calendar, now)
    if (isBuilder) {
        Text(
            text = "Tú armas este calendario: puedes ver todos los días.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        text = monthFormat.format(calendar.month()).replaceFirstChar { it.titlecase(spanish) },
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/**
 * A countdown for each special day (answer 38), the nearest first, in one row
 * that scrolls sideways. The day the shown calendar counts down to is left out:
 * its countdown is already above.
 */
@Composable
private fun SpecialCountdowns(calendar: Calendar, now: Instant) {
    val today = now.atZone(calendar.timeZone).toLocalDate()
    val target = calendar.targetDate.atZone(calendar.timeZone).toLocalDate()
    val lines = specialDayCountdowns(today)
        .filter { it.date != target }
        .mapNotNull { (special, date, days) ->
            val text = countdownText(days, special.occasion.countdownName) ?: return@mapNotNull null
            if (days == 0L) text else "$text (${dayFormat.format(date)})"
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 4.dp),
    ) {
        lines.forEach { line ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = line,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** The month grid, shared by the calendar and the album. */
@Composable
internal fun MonthGrid(
    loaded: LoadedCalendar,
    isBuilder: Boolean,
    now: Instant,
    onDayClick: (day: CalendarDay, locked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val month: YearMonth = loaded.calendar.month()
    LazyVerticalGrid(
        columns = GridCells.Fixed(7),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = modifier,
    ) {
        items(weekdays, key = { (initial, _) -> "weekday-$initial" }) { (initial, name) ->
            Text(
                text = initial,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = name },
            )
        }
        items(leadingBlanks(month), key = { "blank-$it" }) { Spacer(Modifier) }
        items(loaded.days, key = { it.id }) { day ->
            // This check only drives the UI; the real lock lives in firestore.rules.
            val locked = !isBuilder && day.unlockAt.isAfter(now)
            DayTile(
                day = day,
                special = specialDayOn(day.date),
                locked = locked,
                onClick = { onDayClick(day, locked) },
            )
        }
    }
}

@Composable
private fun DayTile(day: CalendarDay, special: SpecialDay?, locked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = listOfNotNull(
        "Día ${day.number}",
        special?.occasion?.title,
        if (locked) "cerrado" else null,
        if (day.emptyAt != null) "quedó vacío" else null,
    ).joinToString(", ")
    val marks = listOfNotNull(
        special?.let { "★" },
        if (locked) "🔒" else null,
        if (day.emptyAt != null) "✕" else null,
    ).joinToString("")
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (locked) colors.surfaceVariant else colors.primary,
        contentColor = if (locked) colors.onSurfaceVariant else colors.onPrimary,
        border = special?.let { BorderStroke(2.dp, colors.tertiary) },
        modifier = Modifier
            .aspectRatio(1f)
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clearAndSetSemantics {},
            ) {
                Text(text = "${day.number}", style = MaterialTheme.typography.titleMedium)
                if (marks.isNotEmpty()) Text(text = marks, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
