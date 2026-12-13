package com.calendariosorpresas.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R

/*
 * The app's button set (UX batch F2): Primary, Secondary and Destructive,
 * each full width (at least 52 tall) or compact (44 drawn in a 48 touch
 * target, as wide as its words). Corners are the theme's small shape, heights
 * are minimums, and a press answers with the button's own ripple, bounded to
 * its shape (F3). The looks below are plain values, so the tests pin them.
 */

/** The set's sizes. */
internal object AppButtonSize {
    /** A full-width button's least height. */
    val Full = 52.dp

    /** A compact button's drawn least height. */
    val Compact = 44.dp

    /** A compact button's least touch target. */
    val CompactTouch = 48.dp

    /** A full-width button's words from its sides. */
    val FullPadding = 16.dp

    /** A compact Primary's words from its sides. */
    val PrimaryCompactPadding = 22.dp

    /** A compact Secondary's or Destructive's words from its sides. */
    val SecondaryCompactPadding = 14.dp

    /** A leading icon. */
    val Icon = 18.dp

    /** From a leading icon to the words. */
    val IconGap = 8.dp

    /** An outlined button's line. */
    val Line = 1.dp

    /** A Primary's tinted shadow at rest. */
    val Shadow = 4.dp

    /** A Primary's tinted shadow while pressed, and while busy. */
    val PressedShadow = 1.dp
}

/** A busy Primary's primary, over the background (5.48:1 under white on the classic palette). */
internal const val BUSY_ALPHA = 0.85f

/** «Cancelar», the second button of every confirmation (F9). */
internal const val CANCEL_TEXT = "Cancelar"

/** What a Primary shows. */
internal enum class PrimaryState {
    /** Takes a tap. */
    READY,

    /** Working on a tap: its busy words on a lighter primary, taking no other. */
    BUSY,

    /** Can't be used now: surfaceVariant, no shadow. */
    DISABLED,
}

/** A Primary's state; busy wins, since a caller may also turn it off while it works. */
internal fun primaryState(enabled: Boolean, busy: Boolean): PrimaryState = when {
    busy -> PrimaryState.BUSY
    !enabled -> PrimaryState.DISABLED
    else -> PrimaryState.READY
}

/** A Primary's words: [busyText] while [busy], when there is one; otherwise [text]. */
internal fun primaryLabel(text: String, busy: Boolean, busyText: String?): String =
    if (busy && busyText != null) busyText else text

/** A filled button's look. */
@Immutable
internal data class FilledLook(val container: Color, val content: Color, val shadow: Dp)

/** A busy Primary's fill: the primary at [BUSY_ALPHA] over the background, opaque so no shadow shows through. */
internal fun busyPrimary(scheme: ColorScheme): Color =
    scheme.primary.copy(alpha = BUSY_ALPHA).compositeOver(scheme.background)

/** A Primary's look in [state]; [pressed] lowers the shadow. */
internal fun primaryLook(scheme: ColorScheme, state: PrimaryState, pressed: Boolean): FilledLook = when (state) {
    PrimaryState.READY -> FilledLook(
        container = scheme.primary,
        content = scheme.onPrimary,
        shadow = if (pressed) AppButtonSize.PressedShadow else AppButtonSize.Shadow,
    )
    PrimaryState.BUSY -> FilledLook(busyPrimary(scheme), scheme.onPrimary, AppButtonSize.PressedShadow)
    PrimaryState.DISABLED -> FilledLook(scheme.surfaceVariant, scheme.onSurfaceVariant, 0.dp)
}

/** An outlined button's look: its line and its words' (and icon's) colour. */
@Immutable
internal data class OutlinedLook(val line: BorderStroke, val content: Color)

/**
 * The set's 1 dp line in [color] at full strength: at 55 % a muted line
 * didn't reach the 3:1 a control's edge needs on the paper (T10). The
 * picker's «Cambiar» and «Quitar» draw it too.
 */
internal fun buttonLine(color: Color): BorderStroke = BorderStroke(AppButtonSize.Line, color)

/** Disabled, an outlined button keeps an opaque line, softer, and muted words. */
private fun disabledOutlined(scheme: ColorScheme) = OutlinedLook(buttonLine(scheme.outlineVariant), scheme.onSurfaceVariant)

/** A Secondary's look: the outline (the palette's muted) and ink words. */
internal fun secondaryLook(scheme: ColorScheme, enabled: Boolean): OutlinedLook =
    if (enabled) OutlinedLook(buttonLine(scheme.outline), scheme.onBackground) else disabledOutlined(scheme)

/** A Destructive's look: line, icon and words in the primary; never filled. */
internal fun destructiveLook(scheme: ColorScheme, enabled: Boolean): OutlinedLook =
    if (enabled) OutlinedLook(buttonLine(scheme.primary), scheme.primary) else disabledOutlined(scheme)

/** A button's least drawn height. */
internal fun buttonMinHeight(compact: Boolean): Dp = if (compact) AppButtonSize.Compact else AppButtonSize.Full

/** A button's least touch target height. */
internal fun touchMinHeight(compact: Boolean): Dp = if (compact) AppButtonSize.CompactTouch else AppButtonSize.Full

/** A Secondary's and a Destructive's words, also on the picker's drawn buttons: bodyStrong, Roboto Medium 15. */
@Composable
internal fun outlinedButtonTextStyle(): TextStyle = MaterialTheme.typography.labelLarge

/**
 * The filled main action: Alfa 18/22 on the primary, a tinted 4 dp shadow
 * (1 dp pressed). [busy] shows [busyText] on the primary at 85 % and takes no
 * tap; [enabled] false is the disabled look. Full width, or [compact].
 */
@Composable
internal fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    busyText: String? = null,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val state = primaryState(enabled, busy)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val look = primaryLook(scheme, state, pressed)
    ButtonFrame(compact, modifier) { size ->
        Button(
            onClick = onClick,
            enabled = state == PrimaryState.READY,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = look.container,
                contentColor = look.content,
                disabledContainerColor = look.container,
                disabledContentColor = look.content,
            ),
            elevation = null,
            contentPadding = PaddingValues(
                horizontal = if (compact) AppButtonSize.PrimaryCompactPadding else AppButtonSize.FullPadding,
            ),
            interactionSource = interaction,
            modifier = size.shadow(look.shadow, shape, clip = false, ambientColor = scheme.primary, spotColor = scheme.primary),
        ) {
            Text(
                text = primaryLabel(text, busy, busyText),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The second action: ink words, Roboto Medium 15, on the 1 dp outline; an optional leading [icon] at 18 dp. */
@Composable
internal fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    OutlinedSetButton(text, onClick, modifier, enabled, compact, icon, secondaryLook(MaterialTheme.colorScheme, enabled))
}

/**
 * An action that removes or ends something: the Secondary's shape with line,
 * [icon] and words in the primary, never filled. The icon is armar_remove,
 * or account_exit for signing out.
 */
@Composable
internal fun DestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    @DrawableRes icon: Int = R.drawable.armar_remove,
) {
    OutlinedSetButton(text, onClick, modifier, enabled, compact, icon, destructiveLook(MaterialTheme.colorScheme, enabled))
}

/** Buttons stacked 12 dp apart, each the full width: the Primary first, the others under it. */
@Composable
internal fun ButtonStack(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.StackedButtons),
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun OutlinedSetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    compact: Boolean,
    @DrawableRes icon: Int?,
    look: OutlinedLook,
) {
    ButtonFrame(compact, modifier) { size ->
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            border = look.line,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = look.content,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = look.content,
            ),
            contentPadding = PaddingValues(
                horizontal = if (compact) AppButtonSize.SecondaryCompactPadding else AppButtonSize.FullPadding,
            ),
            modifier = size,
        ) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(AppButtonSize.Icon))
                Spacer(Modifier.width(AppButtonSize.IconGap))
            }
            Text(text = text, style = outlinedButtonTextStyle(), textAlign = TextAlign.Center)
        }
    }
}

/**
 * Where a set button sits. Full width, [modifier] and the least height go on
 * the button itself. Compact, the button is drawn at its 44 inside a box at
 * least 48 tall that takes [modifier], and the touches in the box's margin
 * reach it. Material's own 48 dp minimum is turned off inside, so it never
 * pads the drawn button (and its shadow) past 44.
 */
@Composable
private fun ButtonFrame(compact: Boolean, modifier: Modifier, button: @Composable (Modifier) -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        if (compact) {
            Box(contentAlignment = Alignment.Center, modifier = modifier.heightIn(min = touchMinHeight(compact = true))) {
                button(Modifier.heightIn(min = buttonMinHeight(compact = true)))
            }
        } else {
            button(modifier.fillMaxWidth().heightIn(min = buttonMinHeight(compact = false)))
        }
    }
}
