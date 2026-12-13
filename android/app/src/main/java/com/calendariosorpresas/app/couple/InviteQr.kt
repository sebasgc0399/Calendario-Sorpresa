package com.calendariosorpresas.app.couple

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.floor

/** The QR's quiet zone, in modules on every side: ISO 18004's 4, ZXing's default. */
internal const val QR_QUIET_ZONE = 4

/**
 * A QR's modules, quiet zone included: [size] on each side, [isDark] per
 * module, column [x] and row [y] from the top left.
 */
internal data class QrModules(private val bits: BitMatrix) {
    val size: Int get() = bits.width

    fun isDark(x: Int, y: Int): Boolean = bits[x, y]
}

/**
 * [link] as a QR (U3.7), encode-only: level M, which a phone's camera reads
 * off a screen with room to spare, and a [QR_QUIET_ZONE]-module quiet zone,
 * one bit per module.
 */
internal fun inviteQrModules(link: String): QrModules = QrModules(
    QRCodeWriter().encode(
        link,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to QR_QUIET_ZONE),
    ),
)

/**
 * A module's side in whole pixels for [modules] across [availablePx], at
 * least one: whole pixels keep the edges between modules sharp, with no
 * seams for a camera to misread.
 */
internal fun qrModulePx(availablePx: Float, modules: Int): Float = floor(availablePx / modules).coerceAtLeast(1f)

/**
 * The invitation's QR for [code]: the same https link the share sends,
 * [side] square, dark modules in the ink on the sheet's paper, centred on
 * whole pixels. A drawing only: the code printed under it says the same.
 */
@Composable
internal fun InviteQr(code: String, side: Dp, modifier: Modifier = Modifier) {
    val modules = remember(code) { inviteQrModules(inviteLink(code)) }
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(side)
            .clearAndSetSemantics {}
            .drawWithCache {
                val cell = qrModulePx(size.minDimension, modules.size)
                val drawn = cell * modules.size
                val left = floor((size.width - drawn) / 2f)
                val top = floor((size.height - drawn) / 2f)
                val dark = Path()
                for (y in 0 until modules.size) {
                    for (x in 0 until modules.size) {
                        if (modules.isDark(x, y)) {
                            dark.addRect(Rect(Offset(left + x * cell, top + y * cell), Size(cell, cell)))
                        }
                    }
                }
                onDrawBehind { drawPath(dark, ink) }
            },
    )
}
