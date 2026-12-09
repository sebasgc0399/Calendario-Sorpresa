package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The 5 quick messages ("la app tendrá 5 respuestas/mensajes rápidas",
 * requirement 10). "Creador y receptor pueden utilizarlos" (52): the builder
 * fills a written-message surprise with one, and both drop one into the day's
 * conversation. The wording is the developer's ("No voy a decir todo,
 * coopere") and waits for the user's approval: change it here, and only here.
 * Each one avoids "tú" and "usted", so it reads right whoever sends it.
 */
val QUICK_MESSAGES: List<String> = listOf(
    "Hoy me acordé de nosotros y se me alegró el día.",
    "Gracias por aguantarme y por hacerme reír tanto.",
    "Va un abrazo bien apretado, de esos que duran.",
    "Me encanta que seamos equipo, hasta para las bobadas.",
    "Ojalá hoy salga todo bien. Aquí estoy pa' lo que sea.",
)

/** The quick messages as chips; [onPick] gets the one tapped. */
@Composable
internal fun QuickMessageChips(enabled: Boolean, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Mensajes rápidos",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            QUICK_MESSAGES.forEach { message ->
                SuggestionChip(enabled = enabled, onClick = { onPick(message) }, label = { Text(message) })
            }
        }
    }
}

/** [draft] with [quick] added: alone when the draft is empty, after a space otherwise. */
internal fun withQuickMessage(draft: String, quick: String): String =
    if (draft.isBlank()) quick else "${draft.trimEnd()} $quick"
