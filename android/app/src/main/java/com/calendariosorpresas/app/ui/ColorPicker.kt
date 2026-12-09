package com.calendariosorpresas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.Palette
import com.calendariosorpresas.app.ui.theme.Palettes
import com.calendariosorpresas.app.ui.theme.paletteById

/**
 * Lets the builder choose the calendar's colors, as a group of radio buttons
 * with a small preview of the grid in each palette.
 *
 * It only shows the choice: the caller saves it with
 * [com.calendariosorpresas.app.ui.theme.savePalette] and passes the saved id
 * back as [selectedId]. Null or an unknown id marks the classic palette, which
 * is also what the theme shows for them.
 */
@Composable
fun ColorPicker(
    selectedId: String?,
    onSelect: (Palette) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val selected = paletteById(selectedId)
    Column(modifier) {
        Text(
            text = "Colores del calendario",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Quien abre el calendario lo verá con estos colores.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            modifier = Modifier
                .padding(top = 8.dp)
                .selectableGroup(),
        ) {
            Palettes.forEach { palette ->
                val isSelected = palette.id == selected.id
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { if (!isSelected) onSelect(palette) },
                        )
                        .padding(horizontal = 8.dp),
                ) {
                    // onClick = null: the whole row is the radio button for TalkBack.
                    RadioButton(selected = isSelected, onClick = null, enabled = enabled)
                    Text(
                        text = palette.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp),
                    )
                    Swatch(palette)
                }
            }
        }
    }
}

/** A tiny grid in [palette]'s colors: an open day and a locked one. */
@Composable
private fun Swatch(palette: Palette) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            // Decorative: the label already names the palette.
            .clearAndSetSemantics {}
            .background(palette.colorScheme.background, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(6.dp),
    ) {
        MiniDay(
            number = "1",
            background = palette.colorScheme.primary,
            content = palette.colorScheme.onPrimary,
        )
        MiniDay(number = "2", background = palette.locked, content = palette.muted)
    }
}

@Composable
private fun MiniDay(number: String, background: Color, content: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .background(background, RoundedCornerShape(6.dp)),
    ) {
        Text(text = number, color = content, style = MaterialTheme.typography.labelLarge)
    }
}
