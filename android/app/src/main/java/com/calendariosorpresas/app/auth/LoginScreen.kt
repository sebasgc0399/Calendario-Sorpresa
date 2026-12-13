package com.calendariosorpresas.app.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.LocalPalette
import java.time.LocalDate
import kotlinx.coroutines.launch

/** The Google button's pill, 52 high (board Entrar-Login). */
private val PillShape = RoundedCornerShape(percent = 50)

/**
 * Sign-in (board Entrar-Login): a torn-off almanac page, the app's name, and
 * Google's button; while it works the button reads «Entrando…», and a failure
 * shows under it. [invitationLine] ([loginInvitationLine]) says, under the
 * app's name, that a link brought an invitation, which opens after sign-in.
 */
@Composable
fun LoginScreen(modifier: Modifier = Modifier, invitationLine: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TornOffPage()
        Text(
            text = "Calendario de Sorpresas",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 44.dp, start = 8.dp, end = 8.dp)
                .semantics { heading() },
        )
        invitationLine?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp, start = 8.dp, end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        GoogleButton(
            busy = busy,
            onClick = {
                scope.launch {
                    busy = true
                    error = null
                    val result = signInWithGoogle(context)
                    if (result is SignInResult.Failed) error = result.message
                    busy = false
                }
            },
            modifier = Modifier
                .padding(top = 64.dp, start = 8.dp, end = 8.dp)
                .fillMaxWidth(),
        )
        error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        TestAccountForm()
    }
}

/** Today's page, tilted, with its corner lifting. A drawing only. */
@Composable
private fun TornOffPage() {
    val today = remember { pageDate(LocalDate.now()) }
    Box(
        modifier = Modifier
            .width(236.dp)
            .rotate(-2.5f)
            .clearAndSetSemantics {},
    ) {
        DatePage(
            month = today.month,
            number = today.number,
            weekday = today.weekday,
            sheetHeight = 222.dp,
            numberSize = 120.dp,
            numberColor = MaterialTheme.colorScheme.primary,
            labelSize = 11.dp,
            gap = 16.dp,
        )
        LiftedCorner(
            Modifier
                .align(Alignment.BottomEnd)
                .size(width = 61.dp, height = 58.dp),
        )
    }
}

/**
 * The sheet's corner folding up: the page under it shows in the palette's
 * primary, and the fold is the paper's back, with a faint shadow on the sheet.
 */
@Composable
private fun LiftedCorner(modifier: Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tones = LocalPalette.current.almanac
    Canvas(modifier) {
        val under = Path().apply {
            moveTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        val fold = Path().apply {
            moveTo(size.width, 0f)
            lineTo(0f, size.height)
            lineTo(0f, 0f)
            close()
        }
        drawPath(under, primary)
        val shadow = -2.dp.toPx()
        translate(left = shadow, top = shadow) { drawPath(fold, tones.shadow) }
        drawPath(fold, tones.notebook)
    }
}

/**
 * Google's button in the board's shape, in the palette's tones: the almanac's
 * whitest paper, the outline and the ink. Only Google's mark keeps its own
 * colors. While signing in it reads «Entrando…», without the mark.
 */
@Composable
private fun GoogleButton(busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        enabled = !busy,
        onClick = onClick,
        shape = PillShape,
        border = if (busy) null else BorderStroke(1.dp, colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = LocalPalette.current.almanac.notebook,
            contentColor = colors.onSurface,
            disabledContainerColor = colors.onSurface.copy(alpha = 0.06f),
            disabledContentColor = colors.onSurface.copy(alpha = 0.5f),
        ),
        modifier = modifier.height(52.dp),
    ) {
        if (!busy) {
            Image(
                painter = painterResource(R.drawable.entrar_google_g),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = if (busy) "Entrando…" else "Entrar con Google",
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
