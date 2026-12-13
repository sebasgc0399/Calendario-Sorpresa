package com.calendariosorpresas.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.LocalPalette

/**
 * A page's header (UX batch F6): the back arrow, which TalkBack reads as
 * [backDescription], with the muted [context] line centred beside it, then
 * the [title] at 24 (`headlineSmall`) on the page's 20 dp margin. The page's
 * text follows 8 dp under it ([Spacing.TitleToText]). [backEnabled] false
 * draws the arrow disabled, while the page can't be left (a save running).
 */
@Composable
internal fun PageHeader(
    title: String,
    onBack: () -> Unit,
    backDescription: String,
    modifier: Modifier = Modifier,
    context: String? = null,
    backEnabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 12.dp, end = 8.dp),
        ) {
            IconButton(onClick = onBack, enabled = backEnabled) {
                Icon(painterResource(R.drawable.account_back), contentDescription = backDescription, modifier = Modifier.size(24.dp))
            }
            Text(
                text = context.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = LocalPalette.current.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            // The arrow's width on the other side, so the context line sits in the middle.
            Spacer(Modifier.size(48.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(start = Spacing.Side, top = 4.dp, end = Spacing.Side)
                .semantics { heading() },
        )
    }
}
