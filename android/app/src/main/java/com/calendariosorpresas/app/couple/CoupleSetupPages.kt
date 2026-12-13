package com.calendariosorpresas.app.couple

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.auth.DatePage
import com.calendariosorpresas.app.auth.drawn
import com.calendariosorpresas.app.ui.picker.MonthDayPicker
import com.calendariosorpresas.app.ui.picker.PickerMode
import com.calendariosorpresas.app.ui.picker.formatPickerDate
import com.calendariosorpresas.app.ui.picker.parsePickerDate
import java.time.MonthDay

/** The page's face under its band and torn edge, as [DatePage] draws it on P5. */
private val FaceHeight = 150.dp

/** The number's size on P5's pages (board Entrar-Espera: Alfa Slab One 78). */
private val NumberSize = 78.dp

/**
 * Where [DatePage] prints its caps and number inside the face: AlmanacSheet's
 * content padding (18 at the sides, 8 over, 14 under), so the ink drawn over
 * the paper sits exactly where the paper would print it.
 */
private val InkSide = 18.dp
private val InkBottom = 14.dp
private val InkHeight = FaceHeight - 8.dp - InkBottom

/** The dashed outline: 2 dp, `rgba(106, 91, 94, 0.55)`, radius 3. */
private const val OUTLINE_ALPHA = 0.55f

/** The waiting caps' and outlined number's ink on the dashed sheet. */
private const val WAITING_CAPS_ALPHA = 0.7f
private const val WAITING_NUMBER_ALPHA = 0.6f

/** The joiner's sheet's opacity while it is still a dashed outline. */
private const val WAITING_SHEET_ALPHA = 0.85f

/**
 * The two birthday pages of P5 (board Entrar-Espera, emparejar SPEC), [pages]
 * as [pairingPages] orders them on both phones: the inviter's solid on the
 * left, tilted −2°, and the joiner's on the right, tilted +2°, a dashed
 * outline becoming paper as [paper] goes from 0 to 1 (J2) and taking its ink
 * as [ink] does (J3). A page whose birthday is unknown stays a dashed outline
 * with no date. A drawing only: the words under it say the couple is together.
 */
@Composable
internal fun PairingPages(pages: List<MonthDay?>, paper: Float, ink: Float, modifier: Modifier = Modifier) {
    if (pages.size < 2) return
    val (first, second) = pages
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            if (first != null) {
                PairPage(first, Modifier.weight(1f).rotate(-2f))
            } else {
                BlankPage(Modifier.weight(1f).fillMaxHeight().rotate(-2f).alpha(WAITING_SHEET_ALPHA))
            }
            val right = Modifier.weight(1f).fillMaxHeight().rotate(2f)
            if (second != null) {
                PartnerSheet(second, paper.coerceIn(0f, 1f), ink.coerceIn(0f, 1f), right)
            } else {
                BlankPage(right.alpha(WAITING_SHEET_ALPHA))
            }
        }
    }
}

@Composable
private fun PairPage(day: MonthDay, modifier: Modifier) {
    DatePage(
        month = pageMonth(day),
        number = day.dayOfMonth.toString(),
        sheetHeight = FaceHeight,
        numberSize = NumberSize,
        numberColor = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

/**
 * The joiner's sheet (emparejar SPEC, J2 and J3): the paper (band, rings,
 * torn edge, face and shadow) comes in as the dashed outline leaves and the
 * sheet goes from 0.85 to 1 opaque, over [paper]; the caps darken and the
 * outlined number fills, in place, over [ink]. At 1 and 1 it is drawn as the
 * inviter's sheet is.
 */
@Composable
private fun PartnerSheet(day: MonthDay, paper: Float, ink: Float, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val solid = MaterialTheme.colorScheme.primary
    val outline = with(LocalDensity.current) { 1.5.dp.toPx() }
    Box(modifier.graphicsLayer { alpha = WAITING_SHEET_ALPHA + (1f - WAITING_SHEET_ALPHA) * paper }) {
        // The paper alone, its ink drawn over it below.
        DatePage(
            month = pageMonth(day),
            number = day.dayOfMonth.toString(),
            sheetHeight = FaceHeight,
            numberSize = NumberSize,
            numberColor = Color.Transparent,
            monthColor = Color.Transparent,
            modifier = Modifier.graphicsLayer { alpha = paper },
        )
        DashedOutline(Modifier.matchParentSize().graphicsLayer { alpha = 1f - paper })
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = InkSide, end = InkSide, bottom = InkBottom)
                .fillMaxWidth()
                .height(InkHeight),
        ) {
            Text(
                text = pageMonth(day),
                style = MaterialTheme.typography.labelSmall.drawn(10.dp, letterSpacing = 2.5.dp),
                color = lerp(muted.copy(alpha = WAITING_CAPS_ALPHA), muted, ink),
            )
            Box(contentAlignment = Alignment.Center) {
                val number = day.dayOfMonth.toString()
                val style = MaterialTheme.typography.displayLarge.drawn(NumberSize)
                Text(
                    text = number,
                    style = style.copy(drawStyle = Stroke(width = outline)),
                    color = muted.copy(alpha = WAITING_NUMBER_ALPHA * (1f - ink)),
                )
                Text(text = number, style = style, color = solid.copy(alpha = ink))
            }
        }
    }
}

/** A page whose birthday is not known: the dashed outline alone. */
@Composable
private fun BlankPage(modifier: Modifier) {
    DashedOutline(modifier)
}

/** The waiting sheet's dashed outline, over its whole box. */
@Composable
private fun DashedOutline(modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier.drawBehind {
            val stroke = 2.dp.toPx()
            drawRoundRect(
                color = muted.copy(alpha = OUTLINE_ALPHA),
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                ),
            )
        },
    )
}

/**
 * The user's own birthday on P1 and P4 (U2.4, A1 and A16: inline, under the
 * screen's question line): the month-day picker in its birthday mode, on its
 * result when [birthday] is already chosen. [onChosen] gets the choice at the
 * circle's close (D1's end, with CONFIRM), when the screen's button enables.
 */
@Composable
internal fun BirthdayPicker(birthday: MonthDay?, onChosen: (MonthDay) -> Unit) {
    MonthDayPicker(
        value = birthday?.let(::formatPickerDate),
        mode = PickerMode.BIRTHDAY,
        startOnResult = birthday != null,
        onChosen = { text -> parsePickerDate(text)?.let(onChosen) },
        // Only an anniversary's result has «Quitar».
        onRemoved = {},
    )
}
