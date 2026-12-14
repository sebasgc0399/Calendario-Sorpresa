package com.calendariosorpresas.app.account

import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.DestructiveButton
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.primaryLabel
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

/** An entry's name: bodyStrong, Roboto Medium 15/20. */
@Composable
internal fun entryTitleStyle(): TextStyle = MaterialTheme.typography.labelLarge

/** The pages' running text: body, Roboto 15/22. */
@Composable
internal fun pageTextStyle(): TextStyle = MaterialTheme.typography.bodyLarge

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
 * «Agregar fecha especial»). The title wraps and is never cut (a date's name).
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

/**
 * The boards' main button, now the set's full-width Primary (UX batch F2).
 * [busy] shows the primary at 85 % and takes no tap, with [text] as the busy
 * words («Saliendo…»); [enabled] false is the disabled look.
 */
@Composable
internal fun AlmanacButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    PrimaryButton(text = text, onClick = onClick, modifier = modifier, enabled = enabled, busy = busy)
}

/** The boards' second button, now the set's full-width Secondary: the muted outline at full strength, ink words. */
@Composable
internal fun PlainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    SecondaryButton(text = text, onClick = onClick, modifier = modifier, enabled = enabled)
}

/**
 * A question on a sheet of paper over the page (boards Cuenta-Salir and
 * Cuenta-YaPago), the app's only dialog chrome (F9): the almanac's band and
 * torn edge on top, the [title] at 24, the [text] when there is one, then its
 * [buttons] stacked 12 dp apart ([ButtonStack]), each the full width and 52
 * tall: the confirming one first, «Cancelar» as a Secondary under it.
 * [onDismissRequest] runs on a tap outside it and on the system's back.
 */
@Composable
internal fun PaperDialog(
    title: String,
    text: String?,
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
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                text?.let {
                    Text(
                        text = it,
                        style = pageTextStyle(),
                        color = colors.onBackground,
                        modifier = Modifier.padding(top = Spacing.TitleToText),
                    )
                }
                ButtonStack(Modifier.padding(top = Spacing.TextToControl), content = buttons)
            }
        }
    }
}

/**
 * A [PaperDialog] that confirms one action (F9, the confirmations of S5):
 * [confirmText] on top, a Primary, or a Destructive with [destructiveIcon]
 * when [destructive]; «Cancelar» under it runs [onDismissRequest]. While
 * [busy] the confirming button shows [busyText] and takes no tap, «Cancelar»
 * is off, and neither a tap outside nor back closes it.
 */
@Composable
internal fun PaperDialog(
    title: String,
    text: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    destructive: Boolean = false,
    @DrawableRes destructiveIcon: Int = R.drawable.armar_remove,
    busy: Boolean = false,
    busyText: String? = null,
) {
    PaperDialog(title = title, text = text, onDismissRequest = { if (!busy) onDismissRequest() }) {
        if (destructive) {
            DestructiveButton(
                text = primaryLabel(confirmText, busy, busyText),
                onClick = { if (!busy) onConfirm() },
                icon = destructiveIcon,
            )
        } else {
            PrimaryButton(text = confirmText, onClick = onConfirm, busy = busy, busyText = busyText)
        }
        SecondaryButton(text = CANCEL_TEXT, onClick = onDismissRequest, enabled = !busy)
    }
}

/**
 * A whole page over the sheet (boards Cuenta-Colores and Cuenta-Monto), drawn
 * under both system bars in the page colour, as the sheet's own pages are (UX
 * window 2, item 6), with the bars' icons light on a dark palette and dark on
 * a light one, as MainActivity sets them. [content] starts under the status
 * bar and ends over an open keyboard; a
 * [com.calendariosorpresas.app.ui.PinnedActions] last in it takes the
 * navigation bar's inset. [onDismissRequest] runs on the system's back.
 */
@Composable
internal fun FullPage(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        PageWindowBars(lightBars = !LocalPalette.current.isDark)
        val colors = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                    .imePadding(),
                content = content,
            )
        }
    }
}

/**
 * The page dialog's own window: its bars transparent over the page (API 35
 * and later draw them so anyway), their icons dark when [lightBars], and the
 * window resized by the keyboard, so the insets padding sees it on every API.
 */
@Composable
private fun PageWindowBars(lightBars: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }
}

/** The scrim behind the account's sheet and dialogs: the board's ink at 48 %, or black on a dark palette. */
@Composable
internal fun accountScrim(): Color {
    val palette = LocalPalette.current
    return if (palette.isDark) Color.Black.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f)
}
