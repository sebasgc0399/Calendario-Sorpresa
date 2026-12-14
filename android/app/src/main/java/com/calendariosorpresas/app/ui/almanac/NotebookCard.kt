package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.textLinePx

private val NotebookShape = RoundedCornerShape(2.dp)

/**
 * Where a notebook page's rules go, down from its top, on a page [height]
 * high: 11/24 into the first line of text, which starts under the page's 12
 * of padding, then one every [AlmanacType.notebookLine] line as it is laid out
 * ([textLinePx]): with a larger font the rules spread with the lines instead
 * of running through the letters, Android's nonlinear scaling included.
 */
internal fun Density.notebookCardRules(height: Float): List<Float> {
    val rules = mutableListOf<Float>()
    val line = textLinePx(AlmanacType.notebookLine)
    var y = 12.dp.toPx() + line * 11 / 24
    while (y < height) {
        rules += y
        y += line
    }
    return rules
}

/**
 * A notebook page (board "Main", «Las X»): a rule under each of its 24-high
 * lines ([notebookCardRules]), so [content] set in them sits on the rules at
 * any font size, and a margin line on the left. Its tones follow the palette
 * on screen.
 */
@Composable
fun NotebookCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tones = LocalPalette.current.almanac
    Column(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, NotebookShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .drawBehind {
                drawRect(tones.pageNear, Offset(0f, 1.dp.toPx()), size)
            }
            .background(tones.notebook, NotebookShape)
            .drawBehind {
                val rule = 1.dp.toPx()
                for (y in notebookCardRules(size.height)) {
                    drawRect(tones.notebookRule, Offset(0f, y), size.copy(height = rule))
                }
                drawRect(tones.notebookMargin, Offset(16.dp.toPx(), 0f), size.copy(width = rule))
            }
            .padding(start = 26.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
    )
}

/**
 * «Las X» on the notebook: both members' X, a count above zero in the
 * palette's primary, and the rule in a line ("A la tercera, se paga", answer
 * 65). A screen reader hears the counts and the rule in one sentence. While a
 * new X is still being drawn, its count shows [mineShown] or [theirsShown],
 * the value before it, and fades to the new one once it lands (x-lapiz §3).
 * [stacked]: each member's X on a line of its own, as on board Cal-Armo, where
 * the card is half the page wide; side by side otherwise.
 */
@Composable
fun XCard(
    mine: Long,
    theirs: Long,
    modifier: Modifier = Modifier,
    mineShown: Long = mine,
    theirsShown: Long = theirs,
    stacked: Boolean = false,
) {
    val palette = LocalPalette.current
    NotebookCard(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "Tienes $mine X y tu pareja $theirs. Cada tres X se debe el monto a la pareja."
        },
    ) {
        Text(
            text = "Las X",
            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
            color = palette.muted,
        )
        if (stacked) {
            XCount(who = "Tú", count = mineShown, modifier = Modifier.fillMaxWidth(), countFirst = true)
            XCount(who = "Tu pareja", count = theirsShown, modifier = Modifier.fillMaxWidth(), countFirst = true)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                XCount(who = "Tú", count = mineShown, modifier = Modifier.weight(1f))
                XCount(who = "Tu pareja", count = theirsShown, modifier = Modifier.weight(1f))
            }
        }
        Text(
            text = "A la tercera, se paga",
            style = AlmanacType.notebookLine.copy(fontSize = 12.sp),
            color = palette.muted,
        )
    }
}

/**
 * One member's X. A count above zero is in primary; on the dark palettes,
 * whose primary is nearly as light as their ink (1.1 to 1.7:1), it is also
 * circled in pencil, so it does not rest on color alone. A new count fades in
 * over 150 ms, linear (x-lapiz §3). [countFirst]: the count keeps its width
 * and the name wraps in what is left, for a narrow card at a large font size.
 */
@Composable
private fun XCount(who: String, count: Long, modifier: Modifier, countFirst: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalPalette.current.isDark
    val circle = rememberPencilPaths(PencilAsset.TODAY_CIRCLE)
    val pen = remember { PencilPen() }
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier) {
        Text(
            text = who,
            style = AlmanacType.notebookLine,
            color = colors.onSurface,
            modifier = (if (countFirst) Modifier.weight(1f, fill = false) else Modifier).alignByBaseline(),
        )
        Crossfade(
            targetState = count,
            animationSpec = tween(COUNT_FADE_MS, easing = LinearEasing),
            modifier = Modifier.alignByBaseline(),
            label = "x-count",
        ) { shown ->
            Text(
                text = "$shown",
                style = AlmanacType.xCount,
                color = if (shown > 0) colors.primary else colors.onSurface,
                modifier = Modifier.drawBehind {
                    if (shown <= 0 || !dark) return@drawBehind
                    // Around the number, past its 24-high line, without moving the notebook's rules.
                    val side = 7.dp.toPx()
                    val edge = 1.dp.toPx()
                    inset(-side, -edge, -side, -edge) { pen.draw(this, circle, colors.primary, 0.92f) { 1f } }
                },
            )
        }
    }
}
