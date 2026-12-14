package com.calendariosorpresas.app.calendar

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.surprises.DashedRule
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.ui.RETRY_TEXT
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.StateBlock
import com.calendariosorpresas.app.ui.StateKind
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilPen
import com.calendariosorpresas.app.ui.almanac.rememberPencilPaths
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.CalendarioTheme
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.paletteById
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.semantics.Role as SemanticsRole

private val spanish = Locale.forLanguageTag("es")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", spanish)
private val monthOnlyFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

private fun monthTitle(month: YearMonth): String =
    monthFormat.format(month).replaceFirstChar { it.titlecase(spanish) }

private fun monthName(calendar: Calendar): String = monthTitle(calendar.month())

private fun roleText(role: Role): String = when (role) {
    Role.BUILDER -> "Lo armaste tú"
    Role.RECIPIENT -> "Te lo armó tu pareja"
}

/** A month's days, and whether reading them failed (then no day shows its empty mark). */
private data class AlbumMonthDays(val days: List<CalendarDay>, val failed: Boolean)

private val CardShape = RoundedCornerShape(4.dp)

/** The torn pages under a dialog's band, as the album's boards draw them (x and y in hundredths of the strip). */
private val tornEdgePoints = listOf(
    100 to 60, 94 to 100, 86 to 40, 78 to 95, 70 to 35, 62 to 100, 54 to 45,
    46 to 95, 38 to 40, 30 to 100, 22 to 40, 14 to 95, 6 to 35, 0 to 80,
)

private val DialogTornEdge = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    tornEdgePoints.forEach { (x, y) -> lineTo(size.width * x / 100f, size.height * y / 100f) }
    close()
}

/**
 * The album (requirement 11, "Queda como álbum de recuerdos"): the calendars
 * whose month has ended ([albumEntries]), then one month's grid, then a day as
 * it was. Back goes up one level, and from the list back to the calendar.
 * [owesDebt]: the user has an open debt, which keeps the days they never opened
 * closed here too (`firestore.rules`).
 *
 * An open month lies over the list, which stays composed and still under it:
 * the month is a sheet hinged at the top edge ([AlbumFlip]) that comes down
 * when opened and lifts away by its arrow, the back button or a predictive back.
 */
@Composable
internal fun AlbumScreen(
    entries: List<AlbumEntry>,
    now: Instant,
    owesDebt: Boolean,
    dates: CoupleDates,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val flip = rememberSaveable(saver = AlbumFlip.saver(scope)) { AlbumFlip(initialId = null, scope = scope) }
    val selected = entries.firstOrNull { it.calendar.id == flip.openId }
    Box(modifier = modifier.fillMaxSize()) {
        BackHandler(enabled = selected == null, onBack = onClose)
        AlbumList(
            entries = entries,
            onOpen = { flip.open(it.calendar.id) },
            onClose = onClose,
            covered = selected != null,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected != null) {
            // Composed after the album's own back, so it gets the back first.
            PredictiveBackHandler { progress -> flip.followBack(progress) }
            // The list's own palette, read directly: another CalendarioTheme would also set the system bars' colors.
            FlipShadow(theta = { flip.angle.value }, color = paletteById(null).almanac.shadow, modifier = Modifier.fillMaxSize())
            AlbumMonth(
                entry = selected,
                now = now,
                owesDebt = owesDebt,
                dates = dates,
                onBack = { flip.leave() },
                modifier = Modifier
                    .fillMaxSize()
                    .flipSheet { flip.angle.value },
            )
        }
    }
}

/**
 * The boards' top row: the back arrow, named by [backLabel], and a small [title]
 * in the middle. [covered]: something lies over it, so keyboard focus skips the arrow.
 */
@Composable
private fun AlbumTopBar(backLabel: String, title: String?, onBack: () -> Unit, covered: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        // A back arrow is an icon button, with Material's ripple, as every arrow (F3).
        IconButton(onClick = onBack, modifier = Modifier.focusProperties { canFocus = !covered }) {
            Icon(painter = painterResource(R.drawable.album_back), contentDescription = backLabel)
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.size(48.dp))
    }
}

/**
 * Every ended calendar under its month (board Album-Lista), the newest month
 * first, each with a small sheet in its builder's colors. [covered]: a month
 * lies over the list, which screen readers, the keyboard and the D-pad then skip.
 */
@Composable
private fun AlbumList(
    entries: List<AlbumEntry>,
    onOpen: (AlbumEntry) -> Unit,
    onClose: () -> Unit,
    covered: Boolean,
    modifier: Modifier = Modifier,
) {
    CalendarioTheme {
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = modifier
                .fillMaxSize()
                .then(if (covered) Modifier.clearAndSetSemantics {} else Modifier),
            color = colors.background,
        ) {
            Column {
                AlbumTopBar(backLabel = "Volver al calendario", title = null, onBack = onClose, covered = covered)
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
                    item(key = "title") {
                        Text(
                            text = "Álbum de recuerdos",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier
                                .padding(start = 20.dp, top = 4.dp, end = 20.dp)
                                .semantics { heading() },
                        )
                    }
                    item(key = "intro") {
                        Text(
                            text = "Los calendarios cuyo mes ya terminó, con lo que guardó cada día.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp),
                        )
                    }
                    albumMonths(entries).forEach { (month, monthEntries) ->
                        item(key = "month-$month") { MonthLabel(month) }
                        itemsIndexed(monthEntries, key = { _, entry -> entry.calendar.id }) { index, entry ->
                            AlbumCard(
                                entry = entry,
                                onOpen = { onOpen(entry) },
                                covered = covered,
                                modifier = Modifier.padding(start = 20.dp, top = if (index == 0) 0.dp else 12.dp, end = 20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A month's label over its calendars ("DICIEMBRE DE 2026"), in the scale's overline, spoken as written. */
@Composable
private fun MonthLabel(month: YearMonth) {
    val title = monthTitle(month)
    Text(
        text = title.uppercase(spanish),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 12.dp)
            .semantics {
                heading()
                contentDescription = title
            },
    )
}

/**
 * One ended calendar: its small sheet, its title and the side the user had.
 * [covered]: a month lies over it, so keyboard focus skips it.
 */
@Composable
private fun AlbumCard(entry: AlbumEntry, onOpen: () -> Unit, covered: Boolean, modifier: Modifier = Modifier) {
    val tones = LocalPalette.current.almanac
    val colors = MaterialTheme.colorScheme
    val calendar = entry.calendar
    val role = roleText(entry.role)
    // Read as before the redesign: the title, then the month and the side.
    val spoken = "${calendar.title}, ${monthName(calendar)} · $role"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, CardShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .drawBehind {
                drawRoundRect(tones.pageNear, Offset(0f, 1.dp.toPx()), size, CornerRadius(4.dp.toPx()))
            }
            .background(tones.notebook, CardShape)
            .clip(CardShape)
            .focusProperties { canFocus = !covered }
            // While a month lies over the list, even lifting away, the list takes no tap.
            // A card answers with Material's ripple, bounded by the clip above (F3).
            .clickable(
                enabled = !covered,
                role = SemanticsRole.Button,
                onClick = onOpen,
            )
            .padding(start = 14.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
    ) {
        MonthSheet(calendar)
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = spoken },
        ) {
            Text(text = calendar.title, style = MaterialTheme.typography.titleMedium)
            Text(text = role, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Icon(
            painter = painterResource(R.drawable.album_chevron),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * A small almanac sheet in the calendar's own colors, as its builder chose them
 * (requirement 8): its band, its month and its date's day. Drawing only.
 */
@Composable
private fun MonthSheet(calendar: Calendar) {
    val palette = paletteById(calendar.palette)
    val shade = LocalPalette.current.almanac.shadow
    val rings = palette.almanac.rings.copy(alpha = 0.8f)
    Column(
        modifier = Modifier
            .width(60.dp)
            .clearAndSetSemantics {}
            .drawBehind { drawRect(shade, Offset(0f, 2.dp.toPx()), size) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .background(palette.almanac.band, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                .drawBehind {
                    val ring = Size(8.dp.toPx(), 3.dp.toPx())
                    val inset = 14.dp.toPx()
                    listOf(inset, size.width - inset - ring.width).forEach { left ->
                        drawRoundRect(rings, Offset(left, 3.dp.toPx()), ring, CornerRadius(1.dp.toPx()))
                    }
                },
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .background(palette.locked),
        ) {
            // A drawing on a 60 dp sheet: a fixed 8 dp size, whatever the phone's
            // font size, and spacing that fits SEPTIEMBRE (about 57 dp at 0.12 em;
            // 0.2 em made it 63.7 dp and clipped it, the T9 verifier's B1).
            Text(
                text = monthOnlyFormat.format(calendar.month()).uppercase(spanish),
                style = with(LocalDensity.current) {
                    AlmanacType.bandLabel.copy(fontSize = 8.dp.toSp(), lineHeight = 8.dp.toSp(), letterSpacing = 0.12.em)
                },
                color = palette.muted,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "${calendar.targetDate.atZone(calendar.timeZone).dayOfMonth}",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

/**
 * One ended month (board Album-Mes), one surface in the builder's colors: its
 * grid, every day open, the days left empty crossed when they cost an X, then
 * «Lo que guardó …». The days' types ([loadDayFills]) load once the grid shows,
 * which never waits for them: a day whose type could not be read has no glyph
 * and counts nowhere. The summary waits for them, and is left out when any
 * count would be partial ([monthTallies]): the days themselves could not be
 * read, or a surprise could not, as for a member who owes their partner.
 */
@Composable
private fun AlbumMonth(
    entry: AlbumEntry,
    now: Instant,
    owesDebt: Boolean,
    dates: CoupleDates,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val calendar = entry.calendar
    val isBuilder = entry.role == Role.BUILDER
    // Saved by id, so a font, dark-mode or locale change keeps the open day (and
    // its conversation's draft): it comes back once the days load again.
    var openDayId by rememberSaveable(calendar.id) { mutableStateOf<String?>(null) }
    // «Reintentar» reads the days again; the month shown stays until they come.
    var reloads by remember(calendar.id) { mutableIntStateOf(0) }
    val month by produceState<AlbumMonthDays?>(null, calendar.id, reloads) {
        value = try {
            AlbumMonthDays(loadMonth(calendar), failed = false)
        } catch (e: FirebaseFirestoreException) {
            Log.w("AlbumScreen", "Could not load the days of ${calendar.id}", e)
            AlbumMonthDays(monthDays(calendar, emptyMap()), failed = true)
        }
    }
    // Null while the types load. An empty day holds no surprise, so it is not read.
    // The album shows only the type: every day it holds has ended, filled or not.
    val reading by produceState<DayFillReading?>(null, calendar.id, month) {
        val days = month?.days ?: return@produceState
        value = loadDayFillReading(calendar.id, days.filter { !it.leftEmpty }.map { it.id })
    }
    val types = remember(reading) { reading?.fills?.mapValues { it.value.type }.orEmpty() }
    val openDay = albumOpenDay(month?.days, openDayId)
    LaunchedEffect(month, openDayId) {
        if (albumDayGone(month?.days, openDayId)) openDayId = null
    }

    CalendarioTheme(paletteId = calendar.palette) {
        val colors = MaterialTheme.colorScheme
        Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
            Column {
                AlbumTopBar(backLabel = "Volver al álbum", title = "Álbum de recuerdos", onBack = onBack)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                ) {
                    Text(
                        text = calendar.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() },
                    )
                    Text(
                        text = "${monthName(calendar)} · ${roleText(entry.role)}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    when (val loaded = month) {
                        null -> StateBlock(
                            kind = StateKind.LOADING,
                            message = LOADING_TEXT,
                            skeleton = { AlbumGridSkeleton(spoken = LOADING_TEXT, modifier = Modifier.padding(top = 8.dp)) },
                        )
                        else -> {
                            AlbumGrid(
                                calendar = calendar,
                                days = loaded.days,
                                isBuilder = isBuilder,
                                now = now,
                                dates = dates,
                                onDayClick = { openDayId = it.id },
                                modifier = Modifier.padding(top = 8.dp),
                                types = types,
                            )
                            val tallies = monthTallies(loaded.days, daysFailed = loaded.failed, reading = reading)
                            if (tallies.isNotEmpty()) {
                                AlbumSummary(calendar.month(), tallies, Modifier.padding(top = 26.dp))
                            }
                            if (loaded.failed) LoadNotice(onRetry = { reloads++ }, modifier = Modifier.padding(top = 24.dp))
                        }
                    }
                }
            }
        }

        openDay?.let { day ->
            AlbumDayDialog(day = day, special = specialDayOn(day.date, dates), onClose = { openDayId = null }) {
                AlbumDay(calendarId = calendar.id, day = day, isBuilder = isBuilder, owesDebt = owesDebt)
            }
        }
    }
}

/**
 * The album's open day, saved by its [id] ([AlbumMonth]): the day it names
 * among the loaded [days]; null while they load, or once it is gone.
 */
internal fun albumOpenDay(days: List<CalendarDay>?, id: String?): CalendarDay? =
    if (id == null) null else days?.firstOrNull { it.id == id }

/** Whether the open day [id] is gone from the loaded [days], so it closes quietly; never while they load. */
internal fun albumDayGone(days: List<CalendarDay>?, id: String?): Boolean =
    id != null && days != null && days.none { it.id == id }

/**
 * The board's "Si algo falla": some days could not be read, so an empty one
 * may lack its ✕. Under the boards' dashed rule, the status line (UX F5) and
 * «Reintentar», which reads the days again ([onRetry]).
 */
@Composable
private fun LoadNotice(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        DashedRule()
        EditorStatus(
            text = "No se pudieron cargar todos los días: los vacíos pueden no tener su ✕.",
            failed = true,
            modifier = Modifier.padding(top = Spacing.TextToControl),
        )
        SecondaryButton(
            text = RETRY_TEXT,
            onClick = onRetry,
            compact = true,
            modifier = Modifier.padding(top = Spacing.TextToControl),
        )
    }
}

/**
 * A day of the album on a torn sheet (board Album-Vacio): the band, the torn
 * pages, the day's title, [content] scrolling when it is long, and «Cerrar».
 * The title is read once, as the sheet's heading, which screen readers reach
 * first when it opens (no pane title besides).
 */
@Composable
private fun AlbumDayDialog(day: CalendarDay, special: SpecialDay?, onClose: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tones = LocalPalette.current.almanac
    val sheet = RoundedCornerShape(4.dp)
    Dialog(onDismissRequest = onClose) {
        CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, sheet, ambientColor = tones.shadow, spotColor = tones.shadow)
                    .background(colors.background, sheet),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(tones.band, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(tones.sheetEdge, DialogTornEdge),
                )
                Column(modifier = Modifier.padding(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 20.dp)) {
                    DayTitle(day = day, special = special)
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(top = Spacing.TitleToText)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
                            content()
                        }
                    }
                    // The band keeps its drawing; its button is the set's (UX F9): «Cerrar» only reads, so a Secondary.
                    SecondaryButton(
                        text = "Cerrar",
                        onClick = onClose,
                        modifier = Modifier.padding(top = Spacing.TextToControl),
                    )
                }
            }
        }
    }
}

/**
 * The album's day as its sheet titles it: «Día 7», with the name of the
 * [special] day it is after a « · » («Día 7 · Navidad»), the couple's name for
 * one of their own dates (answer 102: «Día 9 · El día que nos conocimos»).
 * With [breakAfterDot] the name starts its own line: a title that wraps breaks
 * after «·», never inside the name (UX 1.1.0, item i, as item 13).
 */
internal fun albumDayTitle(day: CalendarDay, special: SpecialDay?, breakAfterDot: Boolean = false): String {
    val head = "Día ${day.number}"
    val name = special?.name ?: return head
    return if (breakAfterDot) "$head ·\n$name" else "$head · $name"
}

/** Whether the album's day title breaks after «·»: it has a name and takes more than one line as [oneLineCount] says. */
internal fun albumTitleBreaksAfterDot(oneLineCount: Int, hasName: Boolean): Boolean = hasName && oneLineCount > 1

/**
 * The day's [albumDayTitle], wrapping onto a second line for a long name: an
 * empty day's number in the muted tone, crossed with the kit's pencil ✕, whole
 * and still, when the day cost an X; a grace month's empty day is not crossed.
 */
@Composable
private fun DayTitle(day: CalendarDay, special: SpecialDay?) = BoxWithConstraints {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.headlineSmall
    val prefix = "Día "
    val number = "${day.number}"
    // Measured on one line first: only a title that wraps puts its name on a line of its own.
    val measurer = rememberTextMeasurer()
    val oneLine = albumDayTitle(day, special)
    val width = constraints.maxWidth
    val breakAfterDot = remember(oneLine, style, width) {
        val lines = measurer.measure(oneLine, style, constraints = Constraints(maxWidth = width)).lineCount
        albumTitleBreaksAfterDot(lines, hasName = special != null)
    }
    val text = buildAnnotatedString {
        append(albumDayTitle(day, special, breakAfterDot))
        if (day.leftEmpty) addStyle(SpanStyle(color = colors.onSurfaceVariant), prefix.length, prefix.length + number.length)
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val pencil = colors.primary
    val paths = rememberPencilPaths(PencilAsset.GRID_X)
    val pen = remember { PencilPen() }
    Text(
        text = text,
        style = style,
        color = colors.onBackground,
        onTextLayout = { layout = it },
        modifier = Modifier
            .semantics { heading() }
            .drawWithContent {
                drawContent()
                val drawn = layout
                if (day.costAnX && drawn != null) {
                    val first = drawn.getBoundingBox(prefix.length)
                    val last = drawn.getBoundingBox(prefix.length + number.length - 1)
                    // The board's box: the number's, 5 dp wider on each side (it may pass the text's edge).
                    val reach = 5.dp.toPx()
                    inset(
                        left = first.left - reach,
                        top = first.top,
                        right = size.width - last.right - reach,
                        bottom = size.height - first.bottom,
                    ) {
                        pen.draw(this, paths, pencil) { 1f }
                    }
                }
            },
    )
}
