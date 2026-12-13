package com.calendariosorpresas.app.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.auth.SignOut
import com.calendariosorpresas.app.auth.drawn
import com.calendariosorpresas.app.auth.signOutLabel
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.AppSoundsRow
import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.DestructiveButton
import com.calendariosorpresas.app.ui.PageHeader
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.MidnightSound
import com.calendariosorpresas.app.ui.NOTICES_FOOTNOTE
import com.calendariosorpresas.app.ui.NOTICES_PROMPT
import com.calendariosorpresas.app.ui.NOTICES_TITLE
import com.calendariosorpresas.app.ui.NoticeSoundChoice
import com.calendariosorpresas.app.ui.noticeSoundLabel
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.Palette
import java.time.YearMonth

/**
 * The sheet's list (board Cuenta-Hoja): its title and the way to close it, who
 * is signed in and with whom, the [dates] rows first (A19: no heading of their
 * own; [onDate] opens a row's page, with [datesProblem] under the rows when a
 * date's save failed after its page closed), then the [entries], and signing
 * out apart, under a dashed rule. [colors] is the built calendar's palette
 * when [entries] has the colors, with [colorsProblem] under it when its last
 * save failed after the colors page closed; [ledger] is what the ledger's
 * entry says, when it shows; [onAlbum] is null while no month is kept, and
 * the album's entry then only says which month goes there.
 */
@Composable
internal fun AccountHome(
    email: String?,
    partnerEmail: String?,
    dates: List<DateRow>,
    datesProblem: String?,
    onDate: (DateRow) -> Unit,
    entries: List<AccountEntry>,
    soundOn: Boolean,
    colors: Palette?,
    colorsProblem: String?,
    ledger: String?,
    albumMonth: YearMonth?,
    onClose: () -> Unit,
    onNotices: () -> Unit,
    onColors: () -> Unit,
    onLedger: () -> Unit,
    onAlbum: (() -> Unit)?,
    onSignOut: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.Side, top = 12.dp, end = 8.dp),
        ) {
            Text(
                text = ACCOUNT_TITLE,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.account_close), contentDescription = "Cerrar", modifier = Modifier.size(24.dp))
            }
        }
        email?.let { ProfileCard(it, partnerEmail, Modifier.padding(start = 20.dp, top = 10.dp, end = 20.dp)) }
        Column(Modifier.padding(top = 12.dp)) {
            homeRows(dates, entries).forEachIndexed { index, row ->
                if (index > 0) EntryRule()
                when (row) {
                    is HomeRow.Date -> {
                        DateRowEntry(row.row, onClick = { onDate(row.row) })
                        if (index == dates.lastIndex) datesProblem?.let { RowFailure(it) }
                    }
                    is HomeRow.Entry -> when (row.entry) {
                        AccountEntry.NOTICES -> AccountRow(
                            icon = R.drawable.account_bell,
                            title = NOTICES_ENTRY,
                            summary = noticeSoundLabel(soundOn),
                            onClick = onNotices,
                        )
                        AccountEntry.COLORS -> colors?.let { palette ->
                            AccountRow(
                                icon = R.drawable.account_palette,
                                title = COLORS_ENTRY,
                                summary = colorsSummary(palette),
                                onClick = onColors,
                            ) { PaletteSwatch(palette) }
                            colorsProblem?.let { RowFailure(it) }
                        }
                        AccountEntry.LEDGER -> ledger?.let { summary ->
                            AccountRow(
                                icon = R.drawable.account_money,
                                title = LEDGER_ENTRY,
                                summary = summary,
                                onClick = onLedger,
                            )
                        }
                        AccountEntry.ALBUM -> AccountRow(
                            icon = R.drawable.account_album,
                            title = ALBUM_ENTRY,
                            summary = albumSummary(albumMonth),
                            onClick = { onAlbum?.invoke() },
                            enabled = onAlbum != null,
                        )
                    }
                }
            }
        }
        // Signing out sits apart, under the rule; its icon and words in the primary (UX batch S2).
        DashedRule(Modifier.padding(start = Spacing.Side, top = 8.dp, end = Spacing.Side))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onSignOut)
                .padding(horizontal = Spacing.Side),
        ) {
            Icon(painterResource(R.drawable.account_exit), contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
            Text(text = SIGN_OUT_ENTRY, style = entryTitleStyle(), color = ink)
        }
        Spacer(Modifier.height(Spacing.Section))
    }
}

/** A save that failed after its page closed, 8 dp under the row it belongs to (F5), on the list's margin. */
@Composable
private fun RowFailure(message: String) {
    EditorStatus(
        text = message,
        failed = true,
        modifier = Modifier.padding(horizontal = Spacing.Side),
        placement = StatusPlacement.UNDER_CONTROL,
    )
}

/**
 * Who is signed in: the email's initial in a circle of the palette's primary,
 * the [email] and, once known, the partner's (board Cuenta-Hoja), on the
 * notebook's paper, flat: it does nothing, so it does not rise (UX batch S3).
 * Read as one line.
 */
@Composable
private fun ProfileCard(email: String, partnerEmail: String?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val tones = LocalPalette.current
    val shape = RoundedCornerShape(4.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(tones.almanac.notebook, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        accountInitial(email)?.let { initial ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .clearAndSetSemantics {},
            ) {
                // A drawing: the circle keeps its letter at any font size.
                Text(text = initial, style = MaterialTheme.typography.displayLarge.drawn(20.dp), color = colors.onPrimary)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(text = email, style = entryTitleStyle(), color = colors.onBackground)
            partnerEmail?.let {
                Text(text = partnerLine(it), style = MaterialTheme.typography.bodySmall, color = tones.muted)
            }
        }
    }
}

/** The built calendar's three colors, small, before the colors entry's chevron. */
@Composable
private fun PaletteSwatch(palette: Palette) {
    val scheme = palette.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(end = 2.dp)) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach { color ->
            Box(
                Modifier
                    .size(12.dp)
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
    }
}

/**
 * This phone's midnight notice (board Cuenta-Avisos), on the sheet: the
 * question, the two choices saved at once ([sound]), and «Listo», which goes
 * back to the list as the arrow does.
 */
@Composable
internal fun NoticesPage(sound: MidnightSound, onBack: () -> Unit) {
    val side = Modifier.padding(horizontal = Spacing.Side)
    Column(Modifier.fillMaxWidth()) {
        PageHeader(title = NOTICES_TITLE, onBack = onBack, backDescription = BACK_TO_ACCOUNT, context = ACCOUNT_TITLE)
        Text(
            text = NOTICES_PROMPT,
            style = pageTextStyle(),
            modifier = side.padding(top = Spacing.TitleToText),
        )
        NoticeSoundChoice(
            soundOn = sound.on,
            onChoose = sound::choose,
            modifier = side.padding(top = Spacing.TextToControl),
        )
        // The app's own sounds (U4.3): also this phone's choice, so the footnote below covers both.
        AppSoundsRow(side.padding(top = Spacing.TextToControl))
        Text(
            text = NOTICES_FOOTNOTE,
            style = MaterialTheme.typography.bodySmall,
            color = LocalPalette.current.muted,
            modifier = side.padding(top = Spacing.TextToControl),
        )
        PrimaryButton(text = "Listo", onClick = onBack, modifier = side.padding(top = Spacing.TextToControl))
        Spacer(Modifier.height(Spacing.Section))
    }
}

/**
 * Board Cuenta-Salir: asks before signing out. «Salir», the Destructive with
 * the exit icon, starts [signOut], which says «Saliendo…» and takes no second
 * tap; meanwhile the dialog stays, since closing it could not stop the
 * sign-out anyway, and «Cancelar» is off.
 */
@Composable
internal fun SignOutDialog(signOut: SignOut, onCancel: () -> Unit) {
    val busy = signOut.signingOut
    PaperDialog(title = SIGN_OUT_TITLE, text = SIGN_OUT_TEXT, onDismissRequest = { if (!busy) onCancel() }) {
        DestructiveButton(
            text = signOutLabel(busy),
            onClick = { if (!busy) signOut.start() },
            icon = R.drawable.account_exit,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SecondaryButton(text = CANCEL_TEXT, onClick = onCancel, enabled = !busy)
    }
}
