package com.calendariosorpresas.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// The classic look (DefaultPalette). The other palettes live in Palettes.kt.
val Brand = Color(0xFFB3123A)
val BrandDark = Color(0xFF7D0C28)
val Paper = Color(0xFFFFF8F0)
val Ink = Color(0xFF2B1A1D)
// Darker than the first 0xFF7A6A6D, so a locked day's number reaches 4.7:1 on Locked.
val Muted = Color(0xFF6A5B5E)
val Locked = Color(0xFFEAD9D3)

/**
 * The palette on screen. Its locked and muted tones are also the color
 * scheme's `surfaceVariant` and `onSurfaceVariant`, which the grid uses, and
 * its special-day accent is `tertiary`.
 */
val LocalPalette = staticCompositionLocalOf { DefaultPalette }

/** Where a [CalendarioTheme] tells the [AppFrameTheme] around it which palette it shows. */
@Stable
private class FramePalette {
    var palette: Palette by mutableStateOf(DefaultPalette)
}

private val LocalFramePalette = staticCompositionLocalOf<FramePalette?> { null }

/**
 * The app's outer theme, around every screen. Its colors follow the palette
 * of the [CalendarioTheme] shown inside it (the classic one while there is
 * none), so the strips behind the status and navigation bars match the
 * calendar; [content] gets that palette to set the bars' icons.
 */
@Composable
fun AppFrameTheme(content: @Composable (Palette) -> Unit) {
    val frame = remember { FramePalette() }
    val palette = frame.palette
    CompositionLocalProvider(LocalFramePalette provides frame) {
        PaletteTheme(palette) { content(palette) }
    }
}

/**
 * The theme of one calendar. [paletteId] is the `palette` the builder saved on
 * the calendar; null or an unknown id keeps the classic look. Inside an
 * [AppFrameTheme], the frame takes the same palette while this is shown.
 */
@Composable
fun CalendarioTheme(paletteId: String? = null, content: @Composable () -> Unit) {
    val palette = paletteById(paletteId)
    val frame = LocalFramePalette.current
    if (frame != null) {
        DisposableEffect(frame, palette) {
            frame.palette = palette
            onDispose { frame.palette = DefaultPalette }
        }
    }
    PaletteTheme(palette, content)
}

/**
 * The app's corners (UX batch F1): `small`, 6 dp, is every button's and the
 * fields' controls'; the other sizes stay Material's.
 */
val AppShapes = Shapes(small = RoundedCornerShape(6.dp))

/**
 * Press feedback (F3) comes from here too: MaterialTheme provides Material's
 * ripple as `LocalIndication`, so the buttons, and the rows and cards that are
 * plain `clickable`s, answer with a ripple bounded to their shape (clip the
 * row to its shape before `clickable`). The press veil
 * ([com.calendariosorpresas.app.ui.almanac.PressVeil]) is only for the drawn
 * almanac objects, which ask for it by name.
 */
@Composable
private fun PaletteTheme(palette: Palette, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = palette.colorScheme, shapes = AppShapes, typography = AlmanacTypography, content = content)
    }
}
