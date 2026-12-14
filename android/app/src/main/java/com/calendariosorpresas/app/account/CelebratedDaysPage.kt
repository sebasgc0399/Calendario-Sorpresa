package com.calendariosorpresas.app.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.theme.LocalPalette

/**
 * «Días que celebras» (answer 110), a sibling of «Avisos en este celular»
 * built from the same parts: the header with the account as its context, the
 * intro, the country question over its two choices, the four switches with
 * each day's date in the chosen country, a failed save's line under the last
 * one, and «Listo», which goes back to the list as the arrow does.
 *
 * It opens on [uid]'s own days on [ledger]'s couple and, when none of them
 * tells the country, on the phone's region ([CelebratedDaysChoice.opened]);
 * each change saves at once through [saves].
 */
@Composable
internal fun CelebratedDaysPage(uid: String, ledger: Ledger, saves: DateSaves, onBack: () -> Unit) {
    val latest by rememberUpdatedState(ledger)
    val region = LocalConfiguration.current.locales[0]?.country
    val choice = rememberSaveable(saver = CelebratedDaysChoice.Saver) {
        CelebratedDaysChoice.opened(ledger.dates.personalDays[uid].orEmpty(), region)
    }
    val save: PersonalDaysSave = { days, onFailed -> saves.setPersonalDays(latest, days, onFailed) }
    val side = Modifier.padding(horizontal = Spacing.Side)
    Column(Modifier.fillMaxWidth()) {
        PageHeader(title = CELEBRATED_DAYS_ENTRY, onBack = onBack, backDescription = BACK_TO_ACCOUNT, context = ACCOUNT_TITLE)
        Text(
            text = CELEBRATED_DAYS_INTRO,
            style = pageTextStyle(),
            modifier = side.padding(top = Spacing.TitleToText),
        )
        Text(
            text = DATES_COUNTRY_QUESTION,
            style = pageTextStyle(),
            modifier = side.padding(top = Spacing.TextToControl),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = side
                .padding(top = Spacing.TextToControl)
                .selectableGroup(),
        ) {
            DatesCountry.entries.forEach { country ->
                CountryOption(label = country.label, selected = choice.country == country, onSelect = { choice.choose(country, save) })
            }
        }
        // 24 dp under the countries, so the two groups read apart (UX 1.1.0, item j).
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = side.padding(top = Spacing.Section)) {
            CelebratedDay.entries.forEach { day ->
                CelebratedDayRow(
                    title = day.title,
                    date = celebratedDateLine(day, choice.country),
                    on = day in choice.marked,
                    onChoose = { on -> choice.set(day, on, save) },
                )
            }
        }
        choice.problem?.let { EditorStatus(text = it, failed = true, modifier = side, placement = StatusPlacement.UNDER_CONTROL) }
        PrimaryButton(text = "Listo", onClick = onBack, modifier = side.padding(top = Spacing.TextToControl))
        Spacer(Modifier.height(Spacing.Section))
    }
}

/**
 * A country, drawn as the notices page's choices are (`NoticeSoundChoice`):
 * an outlined card at least 60 dp tall, the chosen one on the notebook's paper
 * inside a primary border. The whole card is the radio button.
 */
@Composable
private fun CountryOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(6.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(palette.almanac.notebook, shape)
                        .border(2.dp, colors.primary, shape)
                } else {
                    Modifier.border(1.dp, palette.muted.copy(alpha = 0.55f), shape)
                },
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        // onClick = null: the whole card is the radio button.
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = colors.primary, unselectedColor = palette.muted),
        )
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
    }
}

/**
 * A day's switch, drawn as «Sonidos de la app» is (`AppSoundsRow`): an
 * outlined card at least 60 dp tall, its [title] over its [date] in muted.
 * The whole card is the switch.
 */
@Composable
private fun CelebratedDayRow(title: String, date: String, on: Boolean, onChoose: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(6.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .border(1.dp, palette.muted.copy(alpha = 0.55f), shape)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChoose)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
            Text(text = date, style = MaterialTheme.typography.bodySmall, color = palette.muted)
        }
        // onCheckedChange = null: the whole card is the switch.
        Switch(checked = on, onCheckedChange = null)
    }
}
