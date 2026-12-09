package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Base look shared by every occasion. The colors the builder picks belong to front C.
val Brand = Color(0xFFB3123A)
val BrandDark = Color(0xFF7D0C28)
val Paper = Color(0xFFFFF8F0)
val Ink = Color(0xFF2B1A1D)
val Muted = Color(0xFF7A6A6D)
val Locked = Color(0xFFEAD9D3)

private val colors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    secondary = BrandDark,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Locked,
    onSurfaceVariant = Muted,
)

@Composable
fun CalendarioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
