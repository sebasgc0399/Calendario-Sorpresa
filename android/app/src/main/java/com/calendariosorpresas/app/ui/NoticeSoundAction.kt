package com.calendariosorpresas.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.notifications.midnightSoundOn
import com.calendariosorpresas.app.notifications.setMidnightSound

/**
 * The "Avisos" entry: a button that opens a dialog to choose whether, on this
 * phone, the midnight notice of a surprise waiting sounds or stays silent
 * (answer 55: each one decides on their own phone). A choice is saved at once
 * and applies from the next notice.
 */
@Composable
fun NoticeSoundAction(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    var dialogOpen by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }

    fun choose(on: Boolean) {
        soundOn = on
        setMidnightSound(context, on)
    }

    TextButton(
        onClick = {
            soundOn = midnightSoundOn(context)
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
            title = { Text("Avisos en este celular") },
            text = {
                Column {
                    Text("Cuando a las 12 de la noche se abre un día del calendario que recibes, el aviso llega:")
                    Column(
                        Modifier
                            .padding(vertical = 8.dp)
                            .selectableGroup(),
                    ) {
                        SoundOption(label = "Con sonido", selected = soundOn, onSelect = { choose(true) })
                        SoundOption(label = "En silencio", selected = !soundOn, onSelect = { choose(false) })
                    }
                    Text(
                        text = "Solo cambia en este celular: tu pareja elige en el suyo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

/** One choice; the whole row is the radio button for TalkBack. */
@Composable
private fun SoundOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}
