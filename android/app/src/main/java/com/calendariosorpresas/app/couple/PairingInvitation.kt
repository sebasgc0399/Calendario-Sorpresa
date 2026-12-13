package com.calendariosorpresas.app.couple

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.AlmanacSheet

private const val TAG = "PairingInvitation"

/** The QR's side on the sheet: about 4.9 dp for each of its 41 modules (a legibility phone check). */
private val QrSide = 200.dp

/** The sheet's widest: the QR with the sheet's margins, centred on wider phones. */
private val SheetMaxWidth = 280.dp

/** The skeleton's shapes, in the ink at 12 % (the sheet's paper shows through). */
private const val SKELETON_ALPHA = 0.12f

/**
 * P2 «Tu invitación» (U3.4) in [state]: the QR on an almanac sheet with the
 * code printed large, «Compartir enlace» (the sharesheet with answer 78's
 * message and the link), «Copiar código», the status line, and «Crear otra
 * invitación». While a code is being written the sheet is a skeleton; with
 * no code that works it has no QR. [onRetry] runs a failed write again.
 */
@Composable
internal fun InvitationPage(
    state: InvitationState,
    onRenew: () -> Unit,
    onRetry: () -> Unit,
    onHaveInvitation: () -> Unit,
) {
    val context = LocalContext.current
    val code = (state as? InvitationState.Ready)?.code

    Title(INVITATION_TITLE)
    Text(
        text = INVITATION_LINE,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 10.dp),
    )
    InviteSheet(state, Modifier.padding(top = 20.dp))
    MainAction(
        text = SHARE_LINK,
        enabled = canShare(state),
        onClick = { code?.let { shareInvite(context, it) } },
        modifier = Modifier.padding(top = 24.dp),
    )
    SecondaryAction(
        text = COPY_CODE,
        enabled = canShare(state),
        onClick = { code?.let { copyCode(context, it) } },
        modifier = Modifier.padding(top = 12.dp),
    )
    invitationLine(state)?.let { line ->
        if (invitationRetries(state)) {
            OutcomeLine(line, retries = true, onRetry = onRetry, modifier = Modifier.padding(top = 12.dp))
        } else {
            // The board marks this line role="status": TalkBack reads it when it changes.
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    SecondaryLink(NEW_INVITATION, onClick = onRenew, enabled = canRenew(state), modifier = Modifier.padding(top = 8.dp))
    SecondaryLink(HAVE_INVITATION, onClick = onHaveInvitation)
}

/**
 * The almanac sheet with the QR and, under it, the code as shown
 * (K7P4·QX2M); a skeleton of both while there is no code that works, read
 * out as «Invitando…» while a code is being written.
 */
@Composable
private fun InviteSheet(state: InvitationState, modifier: Modifier = Modifier) {
    val code = (state as? InvitationState.Ready)?.code
    Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxWidth()) {
        AlmanacSheet(label = "", modifier = Modifier.widthIn(max = SheetMaxWidth)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (code != null) {
                    InviteQr(code = code, side = QrSide)
                    Text(
                        text = displayCode(code),
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                } else {
                    SheetSkeleton(announced = state == InvitationState.Creating)
                }
            }
        }
    }
}

/** The QR's and the code's places, in the same sizes, so nothing moves when the code arrives. */
@Composable
private fun SheetSkeleton(announced: Boolean) {
    val shade = MaterialTheme.colorScheme.onSurface.copy(alpha = SKELETON_ALPHA)
    val codeLine = with(LocalDensity.current) { MaterialTheme.typography.displaySmall.lineHeight.toDp() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clearAndSetSemantics {
            if (announced) {
                contentDescription = INVITING
                liveRegion = LiveRegionMode.Polite
            }
        },
    ) {
        Box(Modifier.size(QrSide).background(shade, RoundedCornerShape(2.dp)))
        Box(
            Modifier
                .padding(top = 12.dp)
                .height(codeLine)
                .width(QrSide * 0.8f)
                .padding(vertical = 8.dp)
                .background(shade, RoundedCornerShape(2.dp)),
        )
    }
}

/** «Compartir enlace»: the Android sharesheet with answer 78's message, which carries the link and the code. */
private fun shareInvite(context: Context, code: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, inviteShareMessage(code))
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No app can share the invitation", e)
    }
}

/** «Copiar código»: the code as shown; Android 13 and later confirm the copy themselves. */
private fun copyCode(context: Context, code: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, copiedCode(code)))
}
