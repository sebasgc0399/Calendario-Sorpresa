package com.calendariosorpresas.app.ui.almanac

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette

/** The torn pages' lower edge, as the board draws it (x and y in hundredths of the strip). */
private val tornEdgePoints = listOf(
    100 to 60, 96 to 100, 91 to 40, 85 to 90, 79 to 30, 73 to 100, 66 to 50, 60 to 100,
    53 to 35, 47 to 90, 40 to 40, 33 to 100, 27 to 45, 20 to 95, 14 to 35, 8 to 90, 3 to 40, 0 to 80,
)

private val TornEdge = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    tornEdgePoints.forEach { (x, y) -> lineTo(size.width * x / 100f, size.height * y / 100f) }
    close()
}

private val RingShadow = Color.Black.copy(alpha = 0.35f)

/** The most the band's label grows with the phone's font size. */
private const val BAND_LABEL_MAX_SCALE = 1.3f

/**
 * The almanac's sheet (board "Main", "Cuenta regresiva"): the band with its two
 * rings and [label] ("ALMANAQUE 2026"), the strip of torn pages under it, and
 * the sheet holding [content], with two more pages showing below. Its tones
 * follow the palette on screen ([LocalPalette]). The band and the strip are
 * drawing only: give [modifier] the sheet's semantics.
 */
@Composable
fun AlmanacSheet(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tones = LocalPalette.current.almanac
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(tones.band, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .drawBehind {
                    val ring = Size(18.dp.toPx(), 4.dp.toPx())
                    val top = 7.dp.toPx()
                    val corner = CornerRadius(1.dp.toPx())
                    listOf(size.width * 0.22f, size.width * 0.78f - ring.width).forEach { left ->
                        drawRoundRect(RingShadow, Offset(left, top + 1.dp.toPx()), ring, corner)
                        drawRoundRect(tones.rings, Offset(left, top), ring, corner)
                    }
                },
        ) {
            // Drawing only, in an 18 dp band: it grows at most 1.3 times with the font size,
            // so a large font keeps it between the rings.
            val scale = LocalDensity.current.fontScale
            val labelSize = AlmanacType.bandLabel.fontSize * minOf(1f, BAND_LABEL_MAX_SCALE / scale)
            Text(
                text = label,
                style = AlmanacType.bandLabel.copy(fontSize = labelSize, lineHeight = labelSize),
                color = tones.onBand,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(tones.sheetEdge, TornEdge),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RectangleShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
                .drawBehind {
                    // The two pages under the sheet, 2 and 4 below its edge.
                    drawRect(tones.pageFar, Offset(0f, 4.dp.toPx()), size)
                    drawRect(tones.pageNear, Offset(0f, 2.dp.toPx()), size)
                }
                .background(tones.sheet)
                .padding(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 14.dp),
        ) {
            content()
        }
    }
}
