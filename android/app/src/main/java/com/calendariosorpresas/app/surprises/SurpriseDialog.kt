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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.almanac.PressVeilMotion
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import com.calendariosorpresas.app.ui.theme.LocalPalette
import java.time.Instant
import java.time.LocalDate

/**
 * One day, full screen, for both roles (boards Abrir-*, Armar-Ruleta,
 * Armar-Visto; doc L49), in a window of its own over the calendar, in the
 * calendar's palette. The builder spins the roulette (or picks the type on a
 * special day), fills the surprise (text, or a photo, video or audio) and sees
 * whether it was seen; after that, the builder may redeem a voucher and sees a
 * challenge's proof. The recipient opens the surprise, which marks it seen,
 * and sends the proof of a challenge. Once seen, both write in the day's
 * conversation, that day only. The back arrow and the system back both call
 * [onClose]. What it shows is [DayScreen].
 *
 * [dayId] is the two-digit day number ("01".."31"); [unlockAt] is the day's
 * opening time, stored with a new surprise so the lock matches the grid.
 * [isBuilder] only picks the view: `firestore.rules` and `storage.rules`
 * decide what each one may read and write.
 *
 * For the header: [calendarTitle] titles the top bar; [date] gives the caps
 * line («MIÉRCOLES · DICIEMBRE»); [isToday] and [isEmptyDay] colour the
 * number; [knownType] is the type known before the day is read (the grid's
 * fill, or the sheet's surprise). [numberModifier], [glyphModifier] and
 * [contentModifier] are [DayScreen]'s slots for the day's motion; shared
 * bounds do not cross windows, so they fly only once the day is in the
 * calendar's own window.
 */
@Composable
fun SurpriseDialog(
    calendarId: String,
    dayId: String,
    dayNumber: Int,
    unlockAt: Instant,
    isBuilder: Boolean,
    isSpecialDay: Boolean,
    onClose: () -> Unit,
    calendarTitle: String = "",
    date: LocalDate? = null,
    isToday: Boolean = false,
    isEmptyDay: Boolean = false,
    knownType: SurpriseType? = null,
    numberModifier: Modifier = Modifier,
    glyphModifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BarIconsForPalette()
        DayScreen(
            calendarId = calendarId,
            dayId = dayId,
            dayNumber = dayNumber,
            unlockAt = unlockAt,
            isBuilder = isBuilder,
            isSpecialDay = isSpecialDay,
            onBack = onClose,
            calendarTitle = calendarTitle,
            date = date,
            isToday = isToday,
            isEmptyDay = isEmptyDay,
            knownType = knownType,
            numberModifier = numberModifier,
            glyphModifier = glyphModifier,
            contentModifier = contentModifier,
        )
    }
}

/**
 * The full-screen day, wherever it is hosted: the top bar (the back arrow,
 * [onBack], and the calendar's title), the shared [DayHeader], and below it
 * the role's day, [BuilderDay] or [RecipientDay]. It fills what it is given,
 * paints the palette's background and keeps its content out of the system
 * bars and the keyboard (insets its host already took are not taken twice).
 *
 * The header scrolls with the day, so the roulette's winner flies into its
 * glyph slot inside the same scrolling clip. [numberModifier] and
 * [glyphModifier] go on the header's number and glyph box, [contentModifier]
 * on everything under the header: the slots for the flights and the content's
 * entrance. The other parameters are [SurpriseDialog]'s.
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
    contentModifier: Modifier = Modifier,
) {
    val slot = remember(calendarId, dayId) { DayHeaderSlot() }
    var builderRead by remember(calendarId, dayId) { mutableStateOf<BuilderHeader?>(null) }
    var openedType by remember(calendarId, dayId) { mutableStateOf<SurpriseType?>(null) }
    val line = dayTypeLine(isBuilder, knownType, isEmptyDay, builderRead, openedType)
    val pane = daySpoken(dayNumber, date)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = pane },
        color = colors.background,
        contentColor = colors.onBackground,
    ) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            DayTopBar(title = dayTopBarTitle(calendarTitle, isBuilder), onBack = onBack)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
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
                    numberModifier = numberModifier,
                    glyphModifier = glyphModifier,
                )
                Column(
                    contentModifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
                ) {
                    // Body text as the dialog had it, and as the boards' state lines are (14 sp).
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        if (isBuilder) {
                            BuilderDay(calendarId, dayId, dayNumber, unlockAt, isSpecialDay, header = slot) { builderRead = it }
                        } else {
                            RecipientDay(calendarId, dayId, unlockAt, isSpecialDay) { openedType = it }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The day's top bar (boards Abrir-*, Armar-Ruleta): the 48 dp back arrow,
 * «Volver al calendario», a button pressed with the batch's veil (abrir-dia
 * A0) instead of a ripple, and the [title] centred, 13 sp, muted.
 */
@Composable
private fun DayTopBar(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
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
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(48.dp))
    }
}

/**
 * The system bars' icons over the day's own window: light on a dark palette
 * and dark on a light one, as `MainActivity` sets them for the calendar.
 */
@Composable
private fun BarIconsForPalette() {
    val view = LocalView.current
    val dark = LocalPalette.current.isDark
    SideEffect {
        val provider = view as? DialogWindowProvider ?: view.parent as? DialogWindowProvider
        val window = provider?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
