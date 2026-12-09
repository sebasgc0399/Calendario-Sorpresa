package com.calendariosorpresas.app.ui.almanac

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette

private val NotebookShape = RoundedCornerShape(2.dp)

/**
 * A notebook page (board "Main", «Las X»): rules 24 apart, so [content] set in
 * 24-high lines sits on them, and a margin line on the left. Its tones follow
 * the palette on screen.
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
                val step = 24.dp.toPx()
                val rule = 1.dp.toPx()
                var y = step - rule
                while (y < size.height) {
                    drawRect(tones.notebookRule, Offset(0f, y), size.copy(height = rule))
                    y += step
                }
                drawRect(tones.notebookMargin, Offset(16.dp.toPx(), 0f), size.copy(width = rule))
            }
            .padding(start = 26.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
    )
}

/**
 * «Las X» on the notebook: both members' X, a count above zero in the
 * palette's primary, and the rule in a line ("A la tercera, se paga", answer
 * 65). A screen reader hears the counts and the rule in one sentence.
 */
@Composable
fun XCard(mine: Long, theirs: Long, modifier: Modifier = Modifier) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            XCount(who = "Tú", count = mine, modifier = Modifier.weight(1f))
            XCount(who = "Tu pareja", count = theirs, modifier = Modifier.weight(1f))
        }
        Text(
            text = "A la tercera, se paga",
            style = AlmanacType.notebookLine.copy(fontSize = 12.sp),
            color = palette.muted,
        )
    }
}

@Composable
private fun XCount(who: String, count: Long, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier) {
        Text(
            text = who,
            style = AlmanacType.notebookLine,
            color = colors.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = "$count",
            style = AlmanacType.xCount,
            color = if (count > 0) colors.primary else colors.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
