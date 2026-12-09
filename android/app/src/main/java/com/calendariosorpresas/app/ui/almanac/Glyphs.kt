package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The boards' lock (Main and Cal-Deuda): a closed day's 9 dp lock in the grid
 * and the 16 dp one beside the notice. A 24-unit glyph filled even-odd, so
 * the keyhole stays open; tint it with `Icon`.
 */
val LockGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "AlmanacLock",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes("M7 10V7a5 5 0 0 1 10 0v3h-2V7a3 3 0 0 0-6 0v3z M5 10h14v11H5z M11 14h2v4h-2z"),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black),
    ).build()
}
