package com.calendariosorpresas.app.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.COLORS_HINT
import com.calendariosorpresas.app.ui.COLORS_TITLE
import com.calendariosorpresas.app.ui.ColorPicker
import com.calendariosorpresas.app.ui.PaletteChoice
import com.calendariosorpresas.app.ui.theme.LocalPalette

/**
 * Board Cuenta-Colores, a whole page over the sheet: the calendar it colors
 * ([calendarTitle]), the palettes as cards ([ColorPicker], [paletteId] marked)
 * chosen through [choice], «Listo», and why the last choice did not stay when
 * its save failed. The arrow, «Listo» and the system's back return to the sheet.
 */
@Composable
internal fun ColorsPage(calendarTitle: String, paletteId: String?, choice: PaletteChoice, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = MaterialTheme.colorScheme
        val muted = LocalPalette.current.muted
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.account_back), contentDescription = BACK_TO_ACCOUNT, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = colorsContext(calendarTitle),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(48.dp))
                }
                Text(
                    text = COLORS_TITLE,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(start = 20.dp, top = 4.dp, end = 20.dp)
                        .semantics { heading() },
                )
                Text(
                    text = COLORS_HINT,
                    style = pageTextStyle(),
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp),
                )
                ColorPicker(
                    selectedId = paletteId,
                    onSelect = choice::choose,
                    modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp),
                )
                AlmanacButton("Listo", onClick = onBack, modifier = Modifier.padding(start = 20.dp, top = 22.dp, end = 20.dp))
                choice.message?.let { SaveFailed(it) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** A failed save, under a dashed rule, with its circled mark (boards Cuenta-Colores and Cuenta-Monto). */
@Composable
internal fun SaveFailed(message: String) {
    val error = MaterialTheme.colorScheme.error
    Column(Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp)) {
        DashedRule()
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .padding(top = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Icon(
                painterResource(R.drawable.account_alert),
                contentDescription = null,
                tint = error,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = error)
        }
    }
}
