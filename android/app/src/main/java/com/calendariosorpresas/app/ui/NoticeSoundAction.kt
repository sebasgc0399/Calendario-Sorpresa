package com.calendariosorpresas.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.notifications.midnightSoundOn
import com.calendariosorpresas.app.notifications.setMidnightSound
import com.calendariosorpresas.app.ui.theme.LocalPalette

/** The notice settings' title (board Cuenta-Avisos keeps the dialog's words). */
internal const val NOTICES_TITLE = "Avisos en este celular"

/** What the choice is about. */
internal const val NOTICES_PROMPT =
    "Cuando a las 12 de la noche se abre un día del calendario que recibes, el aviso llega:"

/** Answer 55: each one decides on their own phone. */
internal const val NOTICES_FOOTNOTE = "Solo cambia en este celular: tu pareja elige en el suyo."

/** A choice's name: [on] is with sound. */
internal fun noticeSoundLabel(on: Boolean): String = if (on) "Con sonido" else "En silencio"

/**
 * Whether the midnight notice sounds on this phone ([on]), read when first
 * remembered and again with [reload]; [choose] saves a choice at once, and it
 * applies from the next notice.
 */
@Stable
class MidnightSound internal constructor(private val context: Context) {
    var on by mutableStateOf(midnightSoundOn(context))
        private set

    /** Reads the saved choice again, as a settings page does each time it opens. */
    fun reload() {
        on = midnightSoundOn(context)
    }

    fun choose(sound: Boolean) {
        on = sound
        setMidnightSound(context, sound)
    }
}

/** This phone's [MidnightSound]. */
@Composable
fun rememberMidnightSound(): MidnightSound {
    val context = LocalContext.current.applicationContext
    return remember(context) { MidnightSound(context) }
}

/**
 * The "Avisos" entry: a button that opens a dialog to choose whether, on this
 * phone, the midnight notice of a surprise waiting sounds or stays silent
 * (answer 55: each one decides on their own phone). A choice is saved at once
 * and applies from the next notice. The account sheet shows the same choice
 * on its own page (board Cuenta-Avisos).
 */
@Composable
fun NoticeSoundAction(modifier: Modifier = Modifier) {
    val sound = rememberMidnightSound()
    var dialogOpen by remember { mutableStateOf(false) }

    TextButton(
        onClick = {
            sound.reload()
            dialogOpen = true
        },
        modifier = modifier,
    ) { Text("Avisos") }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            confirmButton = {
                TextButton(onClick = { dialogOpen = false }) { Text("Listo") }
            },
            title = { Text(NOTICES_TITLE) },
            text = {
                Column {
                    Text(NOTICES_PROMPT)
                    NoticeSoundChoice(
                        soundOn = sound.on,
                        onChoose = sound::choose,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Text(
                        text = NOTICES_FOOTNOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

/**
 * The two choices as board Cuenta-Avisos draws them: outlined cards 10 dp
 * apart, the chosen one on the notebook's paper inside a [primary][androidx.compose.material3.ColorScheme.primary]
 * border, each with its bell. A radio group for TalkBack; a tap on a choice
 * calls [onChoose] with whether it is the one with sound.
 */
@Composable
fun NoticeSoundChoice(soundOn: Boolean, onChoose: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.selectableGroup()) {
        SoundOption(sound = true, selected = soundOn, onSelect = { onChoose(true) })
        SoundOption(sound = false, selected = !soundOn, onSelect = { onChoose(false) })
    }
}

/** One choice; the whole card is the radio button for TalkBack. */
@Composable
private fun SoundOption(sound: Boolean, selected: Boolean, onSelect: () -> Unit) {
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
        Text(
            text = noticeSoundLabel(sound),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(if (sound) R.drawable.account_bell_ring else R.drawable.account_bell_off),
            // The name says it; the bell only shows it.
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(24.dp),
        )
    }
}
