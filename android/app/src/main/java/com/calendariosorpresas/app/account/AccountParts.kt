package com.calendariosorpresas.app.account

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.LocalPalette

/** The torn edge under the sheet's band, as boards Cuenta-* draw it (x and y in hundredths of the strip). */
private val tornPoints = listOf(
    100 to 60, 94 to 100, 86 to 40, 78 to 95, 70 to 35, 62 to 100, 54 to 45, 46 to 95,
    38 to 40, 30 to 100, 22 to 40, 14 to 95, 6 to 35, 0 to 80,
)

private val TornStripShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    tornPoints.forEach { (x, y) -> lineTo(size.width * x / 100f, size.height * y / 100f) }
    close()
}

/** An entry's name (Roboto 500, 16). */
@Composable
internal fun entryTitleStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 20.sp)

/** The pages' running text (Roboto 15, 1.5). */
@Composable
internal fun pageTextStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp)

/**
 * The top of the account's sheets and dialogs: the almanac's band ([height]
 * high, with a drag handle when [handle]) and the strip of torn paper under it,
 * in the palette's tones. A drawing only.
 */
@Composable
internal fun PaperTop(height: Int, handle: Boolean) {
    val tones = LocalPalette.current.almanac
    Column(Modifier.clearAndSetSemantics {}) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height.dp)
                .background(tones.band),
        ) {
            if (handle) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 5.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .background(tones.onBand.copy(alpha = 0.8f), RoundedCornerShape(2.dp)),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(tones.sheetEdge, TornStripShape),
        )
    }
}

/** A page's title with the way back to the sheet's list before it (board Cuenta-Avisos). */
@Composable
internal fun BackTitle(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 12.dp, end = 20.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.account_back), contentDescription = BACK_TO_ACCOUNT, modifier = Modifier.size(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 25.sp),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

/**
 * One entry of the sheet's list (board Cuenta-Hoja): its icon, its [title] over
 * its [summary], [trailing] marks and a chevron. The whole row is one button,
 * read as its title and summary; disabled, it keeps its words and drops the chevron.
 */
@Composable
internal fun AccountRow(
    @DrawableRes icon: Int,
    title: String,
    summary: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    AccountRow(
        icon = { ink -> Icon(painterResource(icon), contentDescription = null, tint = ink, modifier = Modifier.size(24.dp)) },
        title = title,
        summary = summary,
        onClick = onClick,
        enabled = enabled,
        trailing = trailing,
    )
}

/**
 * [AccountRow] with a drawn [icon], 24 dp in the given ink; with no
 * [summary] the row shows its title alone (a date row with nothing saved,
 * «Agregar aniversario»).
 */
@Composable
internal fun AccountRow(
    icon: @Composable (ink: Color) -> Unit,
    title: String,
    summary: String?,
    onClick: () -> Unit,
    enabled: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = LocalPalette.current.muted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
    ) {
        icon(ink)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(text = title, style = entryTitleStyle(), color = ink)
            summary?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = muted) }
        }
        trailing()
        if (enabled) {
            Icon(painterResource(R.drawable.account_chevron), contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
        }
    }
}

/** The faint rule between two entries, from under the first one's text. */
@Composable
internal fun EntryRule() {
    Box(
        Modifier
            .padding(start = 60.dp, end = 20.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalPalette.current.muted.copy(alpha = 0.2f)),
    )
}

/** A dashed rule across [modifier]'s width (board Cuenta-Hoja, above signing out). */
@Composable
internal fun DashedRule(modifier: Modifier = Modifier) {
    val color = LocalPalette.current.muted.copy(alpha = 0.45f)
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawLine(
                    color = color,
                    start = Offset(0f, size.height / 2),
                    end = Offset(size.width, size.height / 2),
                    strokeWidth = size.height,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            },
    )
}

/** The boards' main button: the palette's primary, 52 high, its words in Alfa Slab One. */
@Composable
internal fun AlmanacButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            // Busy rather than unavailable ("Saliendo…"): the same colors, a little faded.
            disabledContainerColor = colors.primary.copy(alpha = 0.7f),
            disabledContentColor = colors.onPrimary,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 21.sp))
    }
}

/**
 * The boards' second button's look, shared with the picker's «Cambiar» and
 * «Quitar» (which keep their own touch handling): 6 dp corners, a 1 dp line,
 * 48 dp tall, its words in Roboto 500 at 15.
 */
internal object PlainButtonLook {
    val shape = RoundedCornerShape(6.dp)
    val line = 1.dp
    val height = 48.dp
    val textSize = 15.sp
}

/**
 * [PlainButtonLook]'s 1 dp line in [color] at full strength (the palette's
 * muted, or primary for a destructive button): at 55 % neither reached the
 * 3:1 a control's edge needs on the paper (T10's contrast correction).
 */
internal fun plainButtonBorder(color: Color): BorderStroke = BorderStroke(PlainButtonLook.line, color)

/** [PlainButtonLook]'s words: Roboto 500, 15. */
@Composable
internal fun plainButtonTextStyle(): TextStyle = MaterialTheme.typography.labelLarge.copy(fontSize = PlainButtonLook.textSize)

/** The boards' second button: outlined in a soft muted line, 48 high. */
@Composable
internal fun PlainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = PlainButtonLook.shape,
        border = plainButtonBorder(LocalPalette.current.muted),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlainButtonLook.height),
    ) {
        Text(text = text, style = plainButtonTextStyle())
    }
}

/**
 * A question on a sheet of paper over the page (boards Cuenta-Salir and
 * Cuenta-YaPago): the almanac's band and torn edge on top, the [title], the
 * [text], then its [buttons], each the full width. [onDismissRequest] runs on
 * a tap outside it and on the system's back.
 */
@Composable
internal fun PaperDialog(
    title: String,
    text: String,
    onDismissRequest: () -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(4.dp)
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .fillMaxWidth()
                .shadow(18.dp, shape)
                .clip(shape)
                .background(colors.background),
        ) {
            PaperTop(height = 12, handle = false)
            Column(Modifier.padding(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 26.sp),
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = text,
                    style = pageTextStyle(),
                    color = colors.onBackground,
                    modifier = Modifier.padding(top = 10.dp),
                )
                buttons()
            }
        }
    }
}

/** The scrim behind the account's sheet and dialogs: the board's ink at 48 %, or black on a dark palette. */
@Composable
internal fun accountScrim(): Color {
    val palette = LocalPalette.current
    return if (palette.isDark) Color.Black.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f)
}
