package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val redeemedFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

/** The stamp on a voucher's ticket (boards Abrir-Vale and Armar-Visto). */
internal enum class VoucherStamp(val label: String) {
    REDEEMED("CANJEADO"),
    EXPIRED("VENCIDO"),
}

/**
 * How a voucher reads: the line at the foot of its ticket ([ticketLine]), the
 * status line under the ticket ([status], the recipient's), its [stamp], and
 * the recipient's [hint].
 */
internal data class VoucherLook(
    val ticketLine: String?,
    val status: String?,
    val stamp: VoucherStamp?,
    val hint: String?,
)

/**
 * Whether a voucher was redeemed, and until when it can be. Both see it; only
 * the builder marks it ("solo el creador"). There is no warning before it
 * expires (50); once [expired] it reads "Vencido" and cannot be redeemed.
 * [redeemedOn] and [validUntil] are its dates as read («20 de diciembre»).
 *
 * The builder's ticket holds the state in one sentence (board Armar-Visto).
 * The recipient's ticket holds only the date while it can be redeemed, with
 * the state under it and, while the builder can still mark it ([redeemable]),
 * who does (board Abrir-Vale); a redeemed or expired one reads under its stamp.
 */
internal fun voucherLook(redeemedOn: String?, validUntil: String?, expired: Boolean, isRecipient: Boolean, redeemable: Boolean): VoucherLook {
    val state = when {
        redeemedOn != null -> "Vale canjeado el $redeemedOn."
        validUntil == null -> "Este vale todavía no se ha canjeado."
        expired -> "Vencido: valía hasta el $validUntil. Ya no se puede canjear."
        else -> "Vale hasta el $validUntil. Todavía no se ha canjeado."
    }
    val stamp = when {
        redeemedOn != null -> VoucherStamp.REDEEMED
        validUntil != null && expired -> VoucherStamp.EXPIRED
        else -> null
    }
    if (!isRecipient) return VoucherLook(ticketLine = state, status = null, stamp = stamp, hint = null)
    val pending = stamp == null
    val dated = pending && validUntil != null
    return VoucherLook(
        ticketLine = "Vale hasta el $validUntil.".takeIf { dated },
        status = if (dated) "Todavía no se ha canjeado." else state,
        stamp = stamp,
        hint = "Quien lo armó lo marca como canjeado cuando lo cumpla.".takeIf { pending && redeemable },
    )
}

/** The notches' radius where the ticket meets its stub. */
private val NotchRadius = 9.dp

/** The stub's width, with the day's number. */
private val StubWidth = 76.dp

/** The ticket's outline: a rectangle with a notch at the top and the bottom of the stub's seam, [stub] from the right. */
private fun ticketPath(size: Size, stub: Float, notch: Float): Path {
    val seam = size.width - stub
    val body = Path().apply { addRect(Rect(Offset.Zero, size)) }
    val notches = Path().apply {
        addOval(Rect(Offset(seam, 0f), notch))
        addOval(Rect(Offset(seam, size.height), notch))
    }
    return Path.combine(PathOperation.Difference, body, notches)
}

/** [ticketPath] as a shape, for the ticket's shadow. */
private object TicketShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(with(density) { ticketPath(size, StubWidth.toPx(), NotchRadius.toPx()) })
}

/**
 * A voucher as both read it: a ticket (boards Abrir-Vale and Armar-Visto)
 * with «VALE POR», its title and words, its state ([voucherLook]) and the stub
 * with the day's [dayNumber]; for the recipient ([isRecipient]), the status
 * line and the hint under it. [unlockAt], the day's, tells whether the builder
 * can still redeem it ([canRedeem]); without it, no hint. The state's text is
 * a polite live region, so a redemption is heard.
 */
@Composable
internal fun VoucherTicket(surprise: Surprise, isRecipient: Boolean, dayNumber: Int?, unlockAt: Instant?) {
    val now = Instant.now()
    val look = voucherLook(
        redeemedOn = surprise.redeemedAt?.let { redeemedFormat.format(it.atZone(ZoneId.systemDefault())) },
        validUntil = surprise.expiresAt?.let(::deadlineLabel),
        // The phone's clock picks the wording; the rules refuse redeeming it on the server clock.
        expired = hasPassed(surprise.expiresAt, now),
        isRecipient = isRecipient,
        redeemable = unlockAt != null && canRedeem(unlockAt, surprise.expiresAt, now),
    )
    val announce = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Ticket(surprise, look, isRecipient, dayNumber, announce)
        look.status?.let { status ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                StatusDot(look.stamp)
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.75.sp),
                    modifier = announce,
                )
            }
        }
        look.hint?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.85.sp),
                color = LocalPalette.current.muted,
                modifier = Modifier.padding(start = 20.dp),
            )
        }
    }
}

/** The ticket: paper with a primary stub (greyed once expired), its stamp beside «VALE POR». */
@Composable
private fun Ticket(surprise: Surprise, look: VoucherLook, isRecipient: Boolean, dayNumber: Int?, announce: Modifier) {
    val palette = LocalPalette.current
    val tones = palette.almanac
    val primary = MaterialTheme.colorScheme.primary
    val expired = look.stamp == VoucherStamp.EXPIRED
    val paper = if (expired) tones.sheet else tones.notebook
    val stub = if (expired) palette.muted else primary
    val onStub = MaterialTheme.colorScheme.background
    val edge = (if (expired) palette.muted else primary).copy(alpha = 0.35f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .shadow(8.dp, TicketShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .drawWithCache {
                val stubWidth = StubWidth.toPx()
                val notch = NotchRadius.toPx()
                val outline = ticketPath(size, stubWidth, notch)
                val seam = size.width - stubWidth
                onDrawBehind {
                    clipPath(outline) {
                        drawRect(paper, size = Size(seam, size.height))
                        drawRect(stub, topLeft = Offset(seam, 0f), size = Size(stubWidth, size.height))
                        // Where it tears off.
                        drawLine(
                            color = onStub,
                            start = Offset(seam + 1.dp.toPx(), notch),
                            end = Offset(seam + 1.dp.toPx(), size.height - notch),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        )
                    }
                    clipRect(right = seam) { drawPath(outline, edge, style = Stroke(1.dp.toPx())) }
                }
            },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VALE POR",
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 11.sp, letterSpacing = 2.4.sp),
                    color = if (expired) palette.muted else primary,
                    modifier = Modifier.weight(1f),
                )
                when (look.stamp) {
                    VoucherStamp.REDEEMED -> InkStamp(look.stamp.label, primary, degrees = -12f, textSize = 15.dp, letterSpacing = 1f)
                    VoucherStamp.EXPIRED -> InkStamp(look.stamp.label, palette.muted, degrees = -8f, textSize = 15.dp, letterSpacing = 1f)
                    null -> Unit
                }
            }
            if (surprise.title.isNotBlank()) {
                val size = if (isRecipient) 26.sp else 24.sp
                Text(
                    text = surprise.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = size, lineHeight = size * 1.15f),
                    color = if (expired) palette.muted else MaterialTheme.colorScheme.onSurface,
                    textDecoration = TextDecoration.LineThrough.takeIf { expired },
                )
            }
            if (surprise.body.isNotBlank()) {
                Text(
                    text = surprise.body,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.3.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            look.ticketLine?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 16.9.sp),
                    color = palette.muted,
                    // The builder's ticket line is the state: heard when it changes.
                    modifier = if (look.status == null) announce.padding(top = 4.dp) else Modifier.padding(top = 4.dp),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier
                .width(StubWidth)
                .fillMaxHeight()
                .clearAndSetSemantics {},
        ) {
            dayNumber?.let { number ->
                val density = LocalDensity.current
                val small = with(density) { 10.dp.toSp() }
                val big = with(density) { 34.dp.toSp() }
                Text(
                    text = "N.º",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = small, lineHeight = small, letterSpacing = 1.6.sp),
                    color = onStub,
                )
                Text(
                    text = "$number".padStart(2, '0'),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = big, lineHeight = big),
                    color = onStub,
                )
            }
        }
    }
}

/** The 10 dp dot before the recipient's status: a ring while pending, full once redeemed, grey once expired. */
@Composable
private fun StatusDot(stamp: VoucherStamp?) {
    val color = if (stamp == VoucherStamp.EXPIRED) LocalPalette.current.muted else MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(10.dp).clearAndSetSemantics {}) {
        if (stamp == VoucherStamp.REDEEMED) {
            drawCircle(color)
        } else {
            val width = 2.dp.toPx()
            drawCircle(color, radius = (size.minDimension - width) / 2, style = Stroke(width))
        }
    }
}

private enum class RedeemStatus { Idle, Confirming, Saving, Failed }

/**
 * The builder marks the voucher redeemed (board Armar-Visto), after
 * confirming: it happens once and cannot be undone.
 */
@Composable
internal fun RedeemVoucherButton(calendarId: String, dayId: String, onRedeemed: (Instant) -> Unit) {
    val scope = rememberCoroutineScope()
    var status by remember(calendarId, dayId) { mutableStateOf(RedeemStatus.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            enabled = status != RedeemStatus.Saving,
            onClick = { status = RedeemStatus.Confirming },
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text("Marcar como canjeado", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 21.6.sp))
        }
        if (status == RedeemStatus.Failed) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    painter = painterResource(R.drawable.armar_alert),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "No se pudo marcar. Revisa tu conexión e inténtalo de nuevo; un vale vencido ya no se puede canjear.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.2.sp),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }

    if (status == RedeemStatus.Confirming) {
        AlertDialog(
            onDismissRequest = { status = RedeemStatus.Idle },
            title = { Text("¿Marcar el vale como canjeado?") },
            text = { Text("Lo verán los dos, y no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        status = RedeemStatus.Saving
                        scope.launch {
                            try {
                                onRedeemed(redeemVoucher(calendarId, dayId))
                                status = RedeemStatus.Idle
                            } catch (e: FirebaseFirestoreException) {
                                Log.w("RedeemVoucher", "Could not redeem $dayId", e)
                                status = RedeemStatus.Failed
                            }
                        }
                    },
                ) { Text("Marcar", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { status = RedeemStatus.Idle },
                    colors = ButtonDefaults.textButtonColors(contentColor = LocalPalette.current.muted),
                ) { Text("Cancelar") }
            },
        )
    }
}
