package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.PressVeilMotion
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import java.time.Instant
import java.time.LocalDate

/**
 * One day, full screen, for both roles (boards Abrir-*, Armar-Ruleta,
 * Armar-Visto; doc L49), in the calendar's palette. The builder spins the
 * roulette (or picks the type on a special day), fills the surprise (text, or
 * a photo, video or audio) and sees whether it was seen; after that, the
 * builder may redeem a voucher and sees a challenge's proof. The recipient
 * opens the surprise, which marks it seen, and sends the proof of a challenge.
 * Once seen, both write in the day's conversation, that day only.
 *
 * It is no longer a window of its own: the calendar page hosts it in its own
 * window (`calendar/DayDestination.kt`, T5 unit C1), as shared bounds do not
 * cross windows, so the system bars' strips and icons, the insets and the
 * keyboard are the page's. The back arrow calls [onBack]; the host's system
 * back does the same.
 *
 * The top bar holds the back arrow and the calendar's title, then the shared
 * [DayHeader], and below it the role's day, [BuilderDay] or [RecipientDay]. It
 * fills what it is given, paints the palette's background and keeps its
 * content out of the system bars and the keyboard (insets its host already
 * took are not taken twice).
 *
 * [dayId] is the two-digit day number ("01".."31"); [unlockAt] is the day's
 * opening time, stored with a new surprise so the lock matches the grid.
 * [isBuilder] only picks the view: `firestore.rules` and `storage.rules`
 * decide what each one may read and write.
 *
 * For the header: [calendarTitle] titles the top bar; [date] gives the caps
 * line («MIÉRCOLES · DICIEMBRE»); [isToday] and [isEmptyDay] colour the
 * number; [knownType] is the type known before the day is read (the grid's
 * fill, or the sheet's surprise). The header scrolls with the day, so the
 * roulette's winner flies into its glyph slot inside the same scrolling clip.
 * [numberModifier] and [glyphModifier] go on the header's number and glyph
 * box, [topBarModifier] on the top bar, [headerModifier] on the whole header
 * and [contentModifier] on everything under the header: the slots for the
 * flights and for the entrance of the parts that do not fly (sorpresa H5).
 *
 * Only the block under the type label waits for the day's read
 * ([DayContentSlot], abrir-dia §4), on the clock of the [opening] the day came
 * by, with the skeleton of the [knownType]. [onContentIn] hears that block's
 * content fully in (W6), and [onContentOut] that it left.
 */
@Composable
internal fun DayScreen(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    unlockAt: Instant,
    isBuilder: Boolean,
    isSpecialDay: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    calendarTitle: String = "",
    date: LocalDate? = null,
    isToday: Boolean = false,
    isEmptyDay: Boolean = false,
    knownType: SurpriseType? = null,
    numberModifier: Modifier = Modifier,
    glyphModifier: Modifier = Modifier,
    topBarModifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    opening: DayOpening = DayOpening.GRID,
    onContentIn: () -> Unit = {},
    onContentOut: () -> Unit = {},
) {
    val slot = remember(calendarId, dayId) { DayHeaderSlot() }
    val contentSlot = DaySlot(opening, daySkeletonShape(knownType), onContentIn, onContentOut)
    var builderRead by remember(calendarId, dayId) { mutableStateOf<BuilderHeader?>(null) }
    var openedType by remember(calendarId, dayId) { mutableStateOf<SurpriseType?>(null) }
    var recipientRead by remember(calendarId, dayId) { mutableStateOf(false) }
    val line = dayTypeLine(isBuilder, knownType, builderRead, openedType, recipientRead, knownEmpty = isEmptyDay)
    val pane = daySpoken(dayNumber, date)
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // The scrolling area's height and the header's, for the room a centred state takes under the header (F4).
    var viewportHeight by remember { mutableIntStateOf(0) }
    var headerHeight by remember { mutableIntStateOf(0) }
    val stateHeight = with(density) { (viewportHeight - headerHeight).toDp() } - ContentTop - ContentBottom
    Surface(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = pane },
        color = colors.background,
        contentColor = colors.onBackground,
    ) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            DayTopBar(title = dayTopBarTitle(calendarTitle, isBuilder), onBack = onBack, modifier = topBarModifier)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { viewportHeight = it.height }
                    .verticalScroll(rememberScrollState()),
            ) {
                DayHeader(
                    dayNumber = dayNumber,
                    date = date,
                    line = line,
                    isToday = isToday,
                    isEmptyDay = isEmptyDay,
                    isSpecial = isSpecialDay,
                    slot = slot,
                    modifier = headerModifier.onSizeChanged { headerHeight = it.height },
                    numberModifier = numberModifier,
                    glyphModifier = glyphModifier,
                )
                Column(
                    contentModifier
                        .fillMaxWidth()
                        .padding(start = Spacing.Side, end = Spacing.Side, top = ContentTop, bottom = ContentBottom),
                ) {
                    // Body text as the dialog had it, and as the boards' state lines are: the body style (S6).
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        if (isBuilder) {
                            BuilderDay(calendarId, dayId, dayNumber, unlockAt, isSpecialDay, header = slot, contentSlot = contentSlot) {
                                builderRead = it
                            }
                        } else {
                            RecipientDay(
                                calendarId,
                                dayId,
                                unlockAt,
                                isSpecialDay,
                                contentSlot = contentSlot,
                                onBackToCalendar = onBack,
                                stateHeight = stateHeight.coerceAtLeast(0.dp),
                            ) {
                                openedType = it
                                recipientRead = true
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The gaps above and under the day's content, under its header. */
private val ContentTop = 20.dp
private val ContentBottom = 24.dp

/**
 * The day's top bar (boards Abrir-*, Armar-Ruleta): the 48 dp back arrow,
 * «Volver al calendario», a button pressed with the batch's veil (abrir-dia
 * A0) instead of a ripple, and the [title] centred in the small style, muted.
 */
@Composable
private fun DayTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = rememberPressVeil(CircleShape, PressVeilMotion.DISC),
                    role = Role.Button,
                    onClick = onBack,
                ),
        ) {
            Icon(
                painter = painterResource(R.drawable.album_back),
                contentDescription = "Volver al calendario",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(48.dp))
    }
}
