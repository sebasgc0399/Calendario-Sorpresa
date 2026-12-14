package com.calendariosorpresas.app.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.COLORS_HINT
import com.calendariosorpresas.app.ui.COLORS_TITLE
import com.calendariosorpresas.app.ui.ColorPicker
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.PaletteChoice
import com.calendariosorpresas.app.ui.PinnedActions
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.Spacing

/**
 * Board Cuenta-Colores, a whole page over the sheet: the page header (F6)
 * with the calendar it colors ([calendarTitle]) as its context line, the
 * palettes as cards ([ColorPicker], [paletteId] marked) chosen through
 * [choice], and «Listo» pinned at the bottom (F8), with why the last choice
 * did not stay, when its save failed, directly above it (F5). The arrow,
 * «Listo» and the system's back return to the sheet.
 */
@Composable
internal fun ColorsPage(calendarTitle: String, paletteId: String?, choice: PaletteChoice, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scroll),
                ) {
                    PageHeader(
                        title = COLORS_TITLE,
                        onBack = onBack,
                        backDescription = BACK_TO_ACCOUNT,
                        context = colorsContext(calendarTitle),
                    )
                    Text(
                        text = COLORS_HINT,
                        style = pageTextStyle(),
                        modifier = Modifier.padding(start = Spacing.Side, top = Spacing.TitleToText, end = Spacing.Side),
                    )
                    ColorPicker(
                        selectedId = paletteId,
                        onSelect = choice::choose,
                        modifier = Modifier.padding(start = Spacing.Side, top = Spacing.TextToControl, end = Spacing.Side),
                    )
                    Spacer(Modifier.height(Spacing.Section))
                }
                // On its band, with the rule while palettes sit under it (UX window 2, item 5).
                PinnedActions(contentUnder = scroll.canScrollForward) {
                    choice.message?.let { EditorStatus(it, failed = true, placement = StatusPlacement.ABOVE_ACTIONS) }
                    PrimaryButton(text = "Listo", onClick = onBack)
                }
            }
        }
    }
}
