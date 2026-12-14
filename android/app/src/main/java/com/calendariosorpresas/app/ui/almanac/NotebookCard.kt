package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.textLinePx
import kotlin.math.roundToInt

private val NotebookShape = RoundedCornerShape(2.dp)

/** How far under a line's baseline a notebook's rule sits: the letters rest on it, the descenders cross it. */
internal val RuleUnderBaseline = 2.dp

/**
 * One block of a notebook's text, as it is laid out: the baselines of its
 * first and last lines, in px down the notebook. A row of texts aligned by
 * baseline is one line, its two baselines a hair apart at most.
 */
internal data class NotebookBlock(val firstBaseline: Int, val lastBaseline: Int)

/**
 * Where a notebook's rules go: [RuleUnderBaseline] under each of its text's
 * lines, rounded to whole px, each from its own [blocks]' baselines, so text
 * of mixed sizes can't drift off its rules. A block's lines are evenly spaced
 * between its first and last baselines; a block whose two are less than half
 * a [line] apart is one line, ruled under the lower. Between blocks and under
 * the text the rules go on one [line] apart, while above [end]. Both
 * notebooks (the page and the ruled field) place their rules with it, so they
 * can't drift apart. No text, no rules.
 */
internal fun Density.notebookRulesUnder(blocks: List<NotebookBlock>, line: Float, end: Float): List<Float> {
    val under = RuleUnderBaseline.toPx()
    val baselines = blocks.flatMap { block ->
        val span = (block.lastBaseline - block.firstBaseline).toFloat()
        val lines = (span / line).roundToInt()
        if (lines <= 0) {
            listOf(block.lastBaseline.toFloat())
        } else {
            (0..lines).map { block.firstBaseline + span * it / lines }
        }
    }.sorted()
    val rules = mutableListOf<Float>()
    for (baseline in baselines) {
        val y = (baseline + under).roundToInt().toFloat()
        val above = rules.lastOrNull()
        if (above != null) {
            // An empty stretch between two blocks keeps the page's lines.
            var fill = above + line
            while (fill < y - line / 2) {
                rules += fill
                fill += line
            }
        }
        rules += y
    }
    var y = (rules.lastOrNull() ?: return emptyList()) + line
    while (y < end) {
        rules += y
        y += line
    }
    return rules.filter { it < end }
}

/**
 * Where a notebook page's rules go, down from its top, on a page [height]
 * high: under each line of its text ([blocks], as it is laid out), then one
 * every [AlmanacType.notebookLine] line as it is laid out ([textLinePx]). With
 * a larger font, Android's nonlinear scaling included, the rules move with the
 * lines and stay under the letters.
 */
internal fun Density.notebookCardRules(height: Float, blocks: List<NotebookBlock>): List<Float> =
    notebookRulesUnder(blocks, textLinePx(AlmanacType.notebookLine), end = height)

/** The page's padding around its text: the margin's side, the right, and above and under the text. */
private val PageStart = 26.dp
private val PageEnd = 14.dp
private val PageTopBottom = 12.dp

/**
 * A notebook page (boards "Main", Cuenta-Monto, «Las X»): a rule under each
 * line of [content], from each line's own baseline as it lays out
 * ([notebookCardRules]), so its text sits on the rules at any font size and in
 * mixed sizes, and a margin line on the left. [content]'s children stack as in
 * a Column. Its tones follow the palette on screen.
 */
@Composable
fun NotebookCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tones = LocalPalette.current.almanac
    // Read in the draw phase only: new baselines redraw the rules, they don't recompose.
    var blocks by remember { mutableStateOf(emptyList<NotebookBlock>()) }
    Layout(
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
                for (y in notebookCardRules(size.height, blocks)) {
                    drawRect(tones.notebookRule, Offset(0f, y), size.copy(height = rule))
                }
                drawRect(tones.notebookMargin, Offset(16.dp.toPx(), 0f), size.copy(width = rule))
            },
    ) { measurables, constraints ->
        val start = PageStart.roundToPx()
        val end = PageEnd.roundToPx()
        val edge = PageTopBottom.roundToPx()
        val inner = Constraints(
            maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth - start - end).coerceAtLeast(0) else Constraints.Infinity,
            maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - 2 * edge).coerceAtLeast(0) else Constraints.Infinity,
        )
        val placeables = measurables.map { it.measure(inner) }
        val tops = placeables.runningFold(edge) { top, placeable -> top + placeable.height }
        // Each child's lines, in the page's coordinates: a Text's, or a Row's or Column's inherited from its texts.
        blocks = placeables.mapIndexedNotNull { index, placeable ->
            val first = placeable[FirstBaseline]
            val last = placeable[LastBaseline]
            if (first == AlignmentLine.Unspecified) {
                null
            } else {
                NotebookBlock(tops[index] + first, tops[index] + if (last == AlignmentLine.Unspecified) first else last)
            }
        }
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            (placeables.maxOfOrNull { it.width } ?: 0) + start + end
        }
        layout(width, constraints.constrainHeight(tops.last() + edge)) {
            placeables.forEachIndexed { index, placeable -> placeable.placeRelative(start, tops[index]) }
        }
    }
}

/**
 * The X's rule, under «Las X» and the ledger's boxes. A no-break space keeps
 * «se paga» together, so a large font wraps it after the comma, never as
 * «A la tercera, se / paga» (UX, A16).
 */
internal const val THIRD_X_PAYS = "A la tercera, se paga"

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
            text = THIRD_X_PAYS,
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
