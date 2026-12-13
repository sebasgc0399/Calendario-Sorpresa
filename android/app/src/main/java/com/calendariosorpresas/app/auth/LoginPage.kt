package com.calendariosorpresas.app.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.couple.LOGIN_INVITATION_LINE
import com.calendariosorpresas.app.ui.almanac.AlmanacSheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The top and bottom padding [AlmanacSheet] puts around its content. */
private val SheetPadding = 8.dp + 14.dp

private val spanish = Locale.forLanguageTag("es")

private val monthFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

private val weekdayFormat = DateTimeFormatter.ofPattern("EEEE", spanish)

/** What a tear-off page prints: its month and weekday in capitals, as the boards do. */
internal data class PageDate(val month: String, val number: String, val weekday: String)

/** The login page for [date] (the user: «la fecha de hoy»): "DICIEMBRE", "24", "JUEVES". */
internal fun pageDate(date: LocalDate): PageDate = PageDate(
    month = monthFormat.format(date).uppercase(spanish),
    number = date.dayOfMonth.toString(),
    weekday = weekdayFormat.format(date).uppercase(spanish),
)

/**
 * The login screen's one line about an invitation (U3.5, answer 90): shown
 * while a link's [pendingCode] waits for the user to sign in; none without one.
 */
internal fun loginInvitationLine(pendingCode: String?): String? = pendingCode?.let { LOGIN_INVITATION_LINE }

/**
 * [this] style at [size], whatever the phone's font size: the pages are
 * drawings with a fixed sheet, and the screen says the same in its own text.
 */
@Composable
internal fun TextStyle.drawn(size: Dp, letterSpacing: Dp = 0.dp): TextStyle = with(LocalDensity.current) {
    copy(fontSize = size.toSp(), lineHeight = size.toSp(), letterSpacing = letterSpacing.toSp())
}

/**
 * A tear-off calendar page (boards Entrar-*): the almanac's band and sheet,
 * [sheetHeight] high, with [month] over the day's [number] and, on the login
 * page, a [weekday] under it. A drawing only: the screen reader skips it.
 * [numberModifier] lets a page circle its number; [monthColor] replaces the
 * caps' muted ink (P5 draws the paper without its ink, then inks it).
 */
@Composable
internal fun DatePage(
    month: String,
    number: String,
    sheetHeight: Dp,
    numberSize: Dp,
    numberColor: Color,
    modifier: Modifier = Modifier,
    weekday: String? = null,
    labelSize: Dp = 10.dp,
    gap: Dp = 4.dp,
    numberModifier: Modifier = Modifier,
    monthColor: Color = Color.Unspecified,
) {
    val label = MaterialTheme.typography.labelSmall.drawn(labelSize, letterSpacing = labelSize * 0.25f)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AlmanacSheet(label = "", modifier = modifier.clearAndSetSemantics {}) {
        Column(
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight - SheetPadding),
        ) {
            Text(text = month, style = label, color = monthColor.takeOrElse { muted })
            Text(
                text = number,
                style = MaterialTheme.typography.displayLarge.drawn(numberSize),
                color = numberColor,
                modifier = numberModifier,
            )
            weekday?.let { Text(text = it, style = label, color = muted) }
        }
    }
}
