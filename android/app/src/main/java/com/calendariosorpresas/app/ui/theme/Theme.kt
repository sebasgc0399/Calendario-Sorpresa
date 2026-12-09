package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// The classic look (DefaultPalette). The other palettes live in Palettes.kt.
val Brand = Color(0xFFB3123A)
val BrandDark = Color(0xFF7D0C28)
val Paper = Color(0xFFFFF8F0)
val Ink = Color(0xFF2B1A1D)
val Muted = Color(0xFF7A6A6D)
val Locked = Color(0xFFEAD9D3)

/**
 * The palette on screen. The grid reads its locked and muted tones from here
 * (`LocalPalette.current.locked`), so they follow the builder's choice.
 */
val LocalPalette = staticCompositionLocalOf { DefaultPalette }

/**
 * The app theme. [paletteId] is the `palette` the builder saved on the
 * calendar; null or an unknown id keeps the classic look.
 */
@Composable
fun CalendarioTheme(paletteId: String? = null, content: @Composable () -> Unit) {
    val palette = paletteById(paletteId)
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = palette.colorScheme, content = content)
    }
}
