package com.calendariosorpresas.app.ui.almanac

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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

/** A torn sheet's upper edge, as board Abrir-Aviso draws the waiting sheet's (x and y in hundredths of the strip). */
private val tornTopPoints = listOf(
    0 to 40, 4 to 70, 9 to 20, 14 to 60, 19 to 10, 25 to 55, 31 to 25, 36 to 70, 42 to 15, 48 to 60,
    53 to 30, 59 to 75, 65 to 20, 70 to 55, 76 to 10, 82 to 60, 87 to 30, 93 to 70, 97 to 25, 100 to 50,
)

private val TornTop = GenericShape { size, _ ->
    moveTo(0f, size.height)
    tornTopPoints.forEach { (x, y) -> lineTo(size.width * x / 100f, size.height * y / 100f) }
    lineTo(size.width, size.height)
    close()
}

/**
 * The element's top torn [depth] deep in [paper] (board Abrir-Aviso's sheet):
 * drawn above the element, so it takes no room and no touches, and 1 dp into
 * it, so no seam shows between them.
 */
fun Modifier.tornTop(paper: Color, depth: Dp = 10.dp): Modifier = drawBehind {
    val outline = TornTop.createOutline(Size(size.width, (depth + 1.dp).toPx()), layoutDirection, this)
    translate(top = -depth.toPx()) { drawOutline(outline, paper) }
}

private val RingShadow = Color.Black.copy(alpha = 0.35f)

/** The most the band's label grows with the phone's font size. */
private const val BAND_LABEL_MAX_SCALE = 1.3f

/** The sheet's room around its content. */
private val SheetPadding = PaddingValues(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 14.dp)

/**
 * The pad's top sheet at the daily ritual (ritual SPEC, "The tear"), holding
 * [content]: it [lift]s on its binding, tears along [tear]'s edge once lifted,
 * and [fall]s turning as its [alpha] fades. The three are read while drawing.
 */
class TornSheet(
    val tear: Tear,
    val lift: () -> Float,
    val fall: () -> Float,
    val alpha: () -> Float,
    val content: @Composable () -> Unit,
)

/**
 * The almanac's sheet (board "Main", "Cuenta regresiva"): the band with its two
 * rings and [label] ("ALMANAQUE 2026"), the strip of torn pages under it, and
 * the sheet holding [content], with two more pages showing below. Its tones
 * follow the palette on screen ([LocalPalette]). The band and the strip are
 * drawing only: give [modifier] the sheet's semantics. At the daily ritual the
 * [torn] sheet lies on top and falls away; it crosses what lies below, so give
 * [modifier] a `zIndex` above it.
 */
@Composable
fun AlmanacSheet(
    label: String,
    modifier: Modifier = Modifier,
    torn: TornSheet? = null,
    content: @Composable () -> Unit,
) {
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
                .background(tones.sheet),
        ) {
            Box(modifier = Modifier.padding(SheetPadding)) { content() }
            torn?.let { TornPage(it, tones.sheet, Modifier.matchParentSize()) }
        }
    }
}

/**
 * A loose sheet of the almanac's paper, a page showing 2 dp under it (board
 * Cal-Armo's «Por llenar» card), holding [content] in a column 4 dp apart. Its
 * tones follow the palette on screen.
 */
@Composable
fun SheetCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tones = LocalPalette.current.almanac
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RectangleShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .drawBehind { drawRect(tones.pageNear, Offset(0f, 2.dp.toPx()), size) }
            .background(tones.sheet)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    )
}

/**
 * The torn sheet: hinged at its top edge, with the camera 390 dp away so the
 * paper comes toward the person as it lifts, and its shape cast 3 dp lower in
 * ink, unblurred (`Modifier.blur` does nothing below API 31). It covers the
 * sheet below, and runs past its foot when yesterday's face takes more lines
 * than today's, so nothing of it is cut.
 */
@Composable
private fun TornPage(torn: TornSheet, paper: Color, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val edge = remember(torn.tear) { TornEdgeShape(torn.tear) }
    // Whole while it lifts (T1); torn along its edge from the fall on (T2).
    val isTorn by remember(torn) { derivedStateOf { torn.lift() >= 1f } }
    val shape = if (isTorn) edge else RectangleShape
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                // At least the sheet's height, more if its face needs it; the sheet keeps its size.
                val page = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
                layout(constraints.maxWidth, constraints.maxHeight) { page.place(0, 0) }
            }
            .clearAndSetSemantics {}
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = RitualTiming.CAMERA_DP.dp.toPx() / 72f
                rotationX = RitualTiming.LIFT_DEGREES * torn.lift()
                rotationZ = torn.tear.sign * RitualTiming.TURN_DEGREES * torn.fall()
                translationY = RitualTiming.FALL_DP.dp.toPx() * torn.fall()
                alpha = torn.alpha()
            }
            .drawBehind {
                val lift = torn.lift()
                if (lift > 0f) {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    translate(top = RitualTiming.SHADOW_DP.dp.toPx() * lift) {
                        drawOutline(outline, ink, alpha = RitualTiming.SHADOW_ALPHA * lift)
                    }
                }
            }
            .clip(shape)
            .background(paper)
            .padding(SheetPadding),
    ) {
        torn.content()
    }
}

/** The sheet with [tear]'s edge across its top: x as a share of the width, the depth in dp. */
private class TornEdgeShape(private val tear: Tear) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        tear.edge.forEachIndexed { i, (x, depth) ->
            val y = depth * density.density
            if (i == 0) path.moveTo(0f, y) else path.lineTo(x * size.width, y)
        }
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()
        return Outline.Generic(path)
    }
}
