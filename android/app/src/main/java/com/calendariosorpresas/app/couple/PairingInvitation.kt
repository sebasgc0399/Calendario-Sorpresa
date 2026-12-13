package com.calendariosorpresas.app.couple

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.account.PaperDialog
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.ButtonStack
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.StateBlock
import com.calendariosorpresas.app.ui.StateKind
import com.calendariosorpresas.app.ui.almanac.AlmanacSheet
import com.calendariosorpresas.app.ui.theme.DisplayText
import com.calendariosorpresas.app.ui.theme.LocalPalette

private const val TAG = "PairingInvitation"

/** The QR's side on the sheet: about 4.9 dp for each of its 41 modules (a legibility phone check). */
private val QrSide = 200.dp

/** The sheet's widest: the QR with the sheet's margins, centred on wider phones. */
private val SheetMaxWidth = 280.dp

/** The skeleton's shapes, in the ink at 12 % (the sheet's paper shows through). */
private const val SKELETON_ALPHA = 0.12f

/**
 * P2 «Tu invitación» (U3.4) in [state]: the QR on an almanac sheet with the
 * code printed large and the status line under it, then the pinned block
 * (S9) with its buttons for the state ([invitationActions], S3): «Compartir
 * enlace» (the sharesheet with answer 78's message and the link), «Copiar
 * código» and «Crear otra invitación», which asks first while the code
 * still works (text 95); with no code that works, «Crear otra invitación»
 * on top, the old code ([coupleCode]) struck through; after a failed write,
 * its state block and «Reintentar» ([onRetry]). While a code is written the
 * sheet is a skeleton and the Primary says «Invitando…». «Tengo una
 * invitación» ([onHaveInvitation]) is a compact Secondary in the content,
 * centred 24 dp under the status line, in every state.
 */
@Composable
internal fun InvitationPage(
    state: InvitationState,
    coupleCode: String?,
    onRenew: () -> Unit,
    onRetry: () -> Unit,
    onHaveInvitation: () -> Unit,
) {
    val context = LocalContext.current
    val code = (state as? InvitationState.Ready)?.code
    val actions = invitationActions(state)
    var asking by remember { mutableStateOf(false) }
    // «Código copiado» after a copy, until the invitation moves on (Android 12 and older only).
    var copied by remember(state) { mutableStateOf(false) }

    val run: (InvitationButton) -> Unit = { button ->
        when (button) {
            InvitationButton.SHARE -> code?.let { shareInvite(context, it) }
            InvitationButton.COPY -> code?.let {
                copyCode(context, it)
                copied = confirmsCopy(Build.VERSION.SDK_INT)
            }
            InvitationButton.RENEW -> if (renewAsks(state)) asking = true else onRenew()
            InvitationButton.RETRY -> onRetry()
            InvitationButton.HAVE_INVITATION -> onHaveInvitation()
        }
    }

    if (asking) {
        PaperDialog(
            title = RENEW_QUESTION,
            text = RENEW_WARNING,
            confirmText = RENEW_CONFIRM,
            onConfirm = {
                asking = false
                onRenew()
            },
            onDismissRequest = { asking = false },
            destructive = true,
        )
    }

    PinnedStep(
        actions = {
            if (copied) EditorStatus(CODE_COPIED, failed = false, placement = StatusPlacement.ABOVE_ACTIONS)
            ButtonStack {
                PrimaryButton(
                    text = invitationButtonText(actions.primary),
                    onClick = { run(actions.primary) },
                    enabled = invitationButtonEnabled(actions.primary, state),
                    busy = actions.busy,
                    busyText = INVITING,
                )
                actions.secondaries.forEach { button ->
                    SecondaryButton(
                        text = invitationButtonText(button),
                        onClick = { run(button) },
                        enabled = invitationButtonEnabled(button, state),
                    )
                }
            }
        },
    ) {
        Title(INVITATION_TITLE)
        Text(
            text = INVITATION_LINE,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = Spacing.TitleToText),
        )
        val sheetTop = Modifier.padding(top = Spacing.TextToControl)
        when (inviteSheet(state, coupleCode)) {
            InviteSheet.CODE -> CodeSheet(sheetTop) { code?.let { WorkingCode(it) } }
            InviteSheet.SKELETON -> CodeSheet(sheetTop) { SheetSkeleton(announced = state == InvitationState.Creating) }
            InviteSheet.STRUCK_CODE -> CodeSheet(sheetTop) { coupleCode?.let { StruckCode(it) } }
            InviteSheet.FAILURE -> StateBlock(
                kind = StateKind.ERROR,
                message = INVITE_FAILED,
                // «Reintentar» is the pinned Primary.
                action = null,
                modifier = Modifier
                    .padding(top = Spacing.Section)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            null -> Unit
        }
        // The status line under the sheet (F5): waiting, plain and muted, or the code that no longer works.
        invitationLine(state)?.takeUnless { state is InvitationState.Failed }?.let { line ->
            val waits = invitationLineWaits(state)
            EditorStatus(
                text = line,
                failed = !waits,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                placement = StatusPlacement.UNDER_CONTROL,
                waiting = waits,
            )
        }
        // «Tengo una invitación» is not pinned: a compact Secondary, centred 24 dp under the line (UX answer 1).
        SecondaryButton(
            text = invitationButtonText(InvitationButton.HAVE_INVITATION),
            onClick = { run(InvitationButton.HAVE_INVITATION) },
            enabled = invitationButtonEnabled(InvitationButton.HAVE_INVITATION, state),
            compact = true,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = Spacing.Section),
        )
    }
}

/** The almanac sheet, centred, at most [SheetMaxWidth] wide, holding [content]. */
@Composable
private fun CodeSheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxWidth()) {
        AlmanacSheet(label = "", modifier = Modifier.widthIn(max = SheetMaxWidth)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/** The QR and, under it, the code as shown (K7P4·QX2M). */
@Composable
private fun WorkingCode(code: String) {
    InviteQr(code = code, side = QrSide)
    // On one line, shrinking rather than breaking the code at a large font (S6).
    DisplayText(
        text = displayCode(code),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** A code that no longer works: muted and struck through, with no QR to scan (S4); on one line, as the working code. */
@Composable
private fun StruckCode(code: String) {
    DisplayText(
        text = displayCode(code),
        color = LocalPalette.current.muted,
        textAlign = TextAlign.Center,
        textDecoration = TextDecoration.LineThrough,
    )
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

/** «Copiar código»: the code as shown; Android 13 and later confirm the copy themselves, older ones get [CODE_COPIED]. */
private fun copyCode(context: Context, code: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, copiedCode(code)))
}
