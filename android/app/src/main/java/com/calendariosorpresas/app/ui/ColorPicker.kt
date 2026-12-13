package com.calendariosorpresas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.auth.drawn
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.Palette
import com.calendariosorpresas.app.ui.theme.Palettes
import com.calendariosorpresas.app.ui.theme.paletteById

/** A heading of board Cuenta-Colores over its [palettes]. */
internal data class PaletteGroup(val title: String, val palettes: List<Palette>)

/** The palettes as board Cuenta-Colores groups them: the light ones, then the dark ones, each in [Palettes]' order. */
internal fun paletteGroups(): List<PaletteGroup> {
    val (dark, light) = Palettes.partition { it.isDark }
    return listOf(PaletteGroup("CLAROS", light), PaletteGroup("OSCUROS", dark))
}

/**
 * Lets the builder choose the calendar's colors (board Cuenta-Colores): the
 * light palettes, then the dark ones, each a card in [columns] columns with a
 * small almanac page in its own colors. The chosen card has a ring and a tick
 * in the page's primary. A radio group for TalkBack; the caller titles it.
 *
 * It only shows the choice: the caller saves it ([rememberPaletteChoice]) and
 * passes the saved id back as [selectedId]. Null or an unknown id marks the
 * classic palette, which is also what the theme shows for them.
 */
@Composable
fun ColorPicker(
    selectedId: String?,
    onSelect: (Palette) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    columns: Int = 2,
) {
    val selected = paletteById(selectedId)
    Column(modifier = modifier.selectableGroup()) {
        paletteGroups().forEachIndexed { index, group ->
            Text(
                text = group.title,
                // The overline: Roboto Medium 11 in capitals, tracked by the role itself (K8).
                style = MaterialTheme.typography.labelSmall,
                color = LocalPalette.current.muted,
                // The board hides the headings from the screen reader: each card names its palette.
                modifier = Modifier
                    .padding(top = if (index == 0) 0.dp else 20.dp, bottom = 12.dp)
                    .clearAndSetSemantics {},
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                group.palettes.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { palette ->
                            val isSelected = palette.id == selected.id
                            PaletteCard(
                                palette = palette,
                                selected = isSelected,
                                enabled = enabled,
                                onClick = { if (!isSelected) onSelect(palette) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * One palette: its band, a small page in its colors, and its name. The card is
 * the radio button; the page is a drawing, so it keeps its size at any font size.
 */
@Composable
private fun PaletteCard(
    palette: Palette,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val page = MaterialTheme.colorScheme
    val tones = LocalPalette.current
    val own = palette.colorScheme
    val shape = RoundedCornerShape(4.dp)
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (selected) 6.dp else 3.dp, shape, ambientColor = tones.almanac.shadow, spotColor = tones.almanac.shadow)
                .clip(shape)
                .background(own.background)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) page.primary else tones.muted.copy(alpha = 0.35f),
                    shape = shape,
                )
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(own.secondary),
            )
            MiniPage(palette, Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp))
            Text(
                text = palette.label,
                style = MaterialTheme.typography.labelLarge,
                color = own.onBackground,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        if (selected) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 9.dp, y = (-9).dp)
                    .size(26.dp)
                    .background(page.background, CircleShape)
                    .border(1.5.dp, page.primary, CircleShape)
                    .clearAndSetSemantics {},
            ) {
                Icon(
                    painter = painterResource(R.drawable.account_check),
                    contentDescription = null,
                    tint = page.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * The board's small almanac page in [palette]'s colors: the countdown's sheet
 * ("15" under its band), an opened day in ink, today's day circled in pencil,
 * and a special day still closed, outlined in its accent. A drawing only.
 */
@Composable
private fun MiniPage(palette: Palette, modifier: Modifier) {
    val own = palette.colorScheme
    val alfa = MaterialTheme.typography.displayLarge
    val number = alfa.drawn(17.dp)
    val outline = with(LocalDensity.current) { 1.dp.toPx() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) {
        Column(Modifier.width(46.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(own.secondary, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(palette.locked),
            ) {
                Text("15", style = alfa.drawn(24.dp), color = own.primary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            MiniDay { Text("8", style = number, color = own.onBackground) }
            MiniDay {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(max = 30.dp)
                        .fillMaxWidth()
                        .height(30.dp),
                ) {
                    PencilMark(PencilAsset.TODAY_CIRCLE, own.primary, Modifier.matchParentSize())
                    Text("9", style = number, color = own.primary)
                }
            }
            MiniDay { Text("24", style = number.copy(drawStyle = Stroke(width = outline)), color = own.tertiary) }
        }
    }
}

/** One of the small page's days, a third of the room beside the sheet. */
@Composable
private fun RowScope.MiniDay(content: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) { content() }
}
