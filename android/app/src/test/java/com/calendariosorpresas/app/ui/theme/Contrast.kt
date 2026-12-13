package com.calendariosorpresas.app.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/** WCAG 2 relative luminance of an opaque sRGB color. */
internal fun luminance(color: Color): Double {
    fun linear(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
}

/** The WCAG 2 contrast ratio between two opaque colors. */
internal fun contrast(a: Color, b: Color): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}
