package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

// The proof of a challenge ("ambos", 17): the recipient uploads a photo or a
// video, and the builder sees it, with no approval step ("basta con subirla",
// 34). The builder sets the deadline ("El plazo lo pone el creador", 51). Proof
// after it is no longer accepted (Ticket #6, answer 51), nor once the day's month
// has ended (answer 61); one sent late before that rule still shows as late.

private sealed interface ProofState {
    data object Loading : ProofState
    data object Error : ProofState
    data class Loaded(val proof: ProofFile?) : ProofState
}

/** What the recipient reads once a proof went up. */
private const val PROOF_SENT = "¡Prueba enviada!"

/** Reads the proof of [dayId] once, and again whenever [revision] changes. */
@Composable
private fun rememberProof(calendarId: String, dayId: String, revision: Int): ProofState {
    var state by remember(calendarId, dayId) { mutableStateOf<ProofState>(ProofState.Loading) }
    LaunchedEffect(calendarId, dayId, revision) {
        state = try {
            ProofState.Loaded(fetchProof(calendarId, dayId))
        } catch (e: StorageException) {
            Log.w("ChallengeProof", "Could not read the proof of $dayId", e)
            ProofState.Error
        }
    }
    return state
}

/** The months as a deadline's little page prints them (board Abrir-Reto: «DIC»). */
private val pageMonths = listOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC")

/** A deadline's little calendar page (board Abrir-Reto): its [month] and its last valid [day]. */
internal data class DeadlineTile(val month: String, val day: String)

/** The page of the deadline [dueAt]: the last day it still holds in [zone] ([lastDayOf]), the date the builder picked. */
internal fun deadlineTile(dueAt: Instant, zone: ZoneId): DeadlineTile {
    val day = lastDayOf(dueAt, zone)
    return DeadlineTile(month = pageMonths[day.monthValue - 1], day = "${day.dayOfMonth}")
}

/** A challenge's deadline as both read it; the phone's clock ([now]) only picks the wording. */
internal fun deadlineLine(dueAt: Instant, now: Instant, zone: ZoneId): String {
    val label = deadlineFormat.format(lastDayOf(dueAt, zone))
    return if (hasPassed(dueAt, now)) "El plazo era hasta el $label." else "Plazo: hasta el $label."
}

/** The ink stamp beside a proof's timing (board Abrir-Reto; «A TIEMPO» and «FUERA DE PLAZO», answer 65). */
internal enum class ProofStamp(val label: String) {
    ON_TIME("A TIEMPO"),
    LATE("FUERA\nDE PLAZO"),
}

/** The stamp of a proof sent at [sentAt]: late from the deadline [dueAt] on ([isLate]); none without either. */
internal fun proofStamp(sentAt: Instant?, dueAt: Instant?): ProofStamp? = when {
    sentAt == null || dueAt == null -> null
    isLate(sentAt, dueAt) -> ProofStamp.LATE
    else -> ProofStamp.ON_TIME
}

/**
 * The words beside the [stamp]: whether the proof came in time, and, while it
 * can still be sent ([canChange]), that it can be replaced.
 */
internal fun proofTimingText(stamp: ProofStamp?, canChange: Boolean): String? = listOfNotNull(
    when (stamp) {
        ProofStamp.ON_TIME -> "Enviada a tiempo."
        ProofStamp.LATE -> "Enviada después del plazo."
        null -> null
    },
    "Puedes cambiarla por otra.".takeIf { canChange },
).joinToString(" ").ifEmpty { null }

/**
 * A challenge as both read it (board Abrir-Reto): a notebook page with its
 * margin line, «EL RETO», the challenge's title and words, and its deadline.
 */
@Composable
internal fun ChallengeCard(surprise: Surprise) {
    val tones = LocalPalette.current.almanac
    val edge = LocalPalette.current.muted.copy(alpha = 0.3f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RectangleShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .background(tones.notebook)
            .border(1.dp, edge)
            .drawBehind {
                val rule = 1.dp.toPx()
                var y = 41.dp.toPx()
                while (y < size.height) {
                    drawRect(tones.notebookRule, Offset(0f, y), size.copy(height = rule))
                    y += 28.dp.toPx()
                }
                drawRect(tones.notebookMargin, Offset(18.dp.toPx(), 0f), size.copy(width = 1.5.dp.toPx()))
            }
            .padding(start = 30.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        Text(
            text = "EL RETO",
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 11.sp, letterSpacing = 2.4.sp),
            color = MaterialTheme.colorScheme.primary,
        )
        if (surprise.title.isNotBlank()) {
            Text(
                text = surprise.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 28.8.sp),
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (surprise.body.isNotBlank()) {
            Text(
                text = surprise.body,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.75.sp),
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        surprise.dueAt?.let { dueAt ->
            Spacer(Modifier.height(14.dp))
            ChallengeDeadline(dueAt)
        }
    }
}

/** A challenge's deadline, as both see it: its little page and its line ([deadlineLine]). */
@Composable
internal fun ChallengeDeadline(dueAt: Instant) {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DeadlinePage(deadlineTile(dueAt, zone), passed = hasPassed(dueAt, now))
        Text(
            text = deadlineLine(dueAt, now, zone),
            style = MaterialTheme.typography.labelLarge.copy(lineHeight = 18.9.sp),
        )
    }
}

/**
 * The deadline's 44 × 48 dp page, hidden from TalkBack (its line says it): a
 * band with the month over the day, greyed once the deadline has [passed].
 */
@Composable
private fun DeadlinePage(tile: DeadlineTile, passed: Boolean) {
    val palette = LocalPalette.current
    val tones = palette.almanac
    val density = LocalDensity.current
    val band = if (passed) palette.muted else MaterialTheme.colorScheme.primary
    val monthSize = with(density) { 9.dp.toSp() }
    val daySize = with(density) { 21.dp.toSp() }
    Column(
        modifier = Modifier
            .size(44.dp, 48.dp)
            .clearAndSetSemantics {}
            .shadow(2.dp, RectangleShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .background(if (passed) tones.sheet else tones.notebook),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(band),
        ) {
            Text(
                text = tile.month,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = monthSize, lineHeight = monthSize, letterSpacing = 1.4.sp),
                color = MaterialTheme.colorScheme.background,
            )
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Text(
                text = tile.day,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = daySize, lineHeight = daySize),
                color = if (passed) palette.muted else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * An ink stamp (boards Abrir-Reto and Abrir-Vale): [text] in Alfa Slab One
 * inside a rounded box, tilted [degrees], in [color]. Static and hidden from
 * TalkBack: the words beside it say the same. Its size is fixed ([textSize]),
 * like a stamp's.
 */
@Composable
internal fun InkStamp(text: String, color: Color, degrees: Float, textSize: Dp, letterSpacing: Float) {
    val size = with(LocalDensity.current) { textSize.toSp() }
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = size,
            lineHeight = size * 1.05f,
            letterSpacing = letterSpacing.sp,
            textAlign = TextAlign.Center,
        ),
        color = color,
        modifier = Modifier
            .clearAndSetSemantics {}
            .graphicsLayer { rotationZ = degrees }
            .border(2.5.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
    )
}

/**
 * Whether a proof came in time (board Abrir-Reto): its words
 * ([proofTimingText]) under an optional [lead], and its stamp ([proofStamp])
 * beside them.
 */
@Composable
private fun ProofTiming(proof: ProofFile, dueAt: Instant?, canChange: Boolean, lead: @Composable () -> Unit = {}) {
    val stamp = proofStamp(proof.sentAt, dueAt)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 18.2.sp)) { lead() }
            proofTimingText(stamp, canChange)?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.2.sp)) }
        }
        when (stamp) {
            ProofStamp.ON_TIME -> InkStamp(stamp.label, MaterialTheme.colorScheme.primary, degrees = -12f, textSize = 14.dp, letterSpacing = 1f)
            ProofStamp.LATE -> InkStamp(stamp.label, LocalPalette.current.muted, degrees = -8f, textSize = 12.dp, letterSpacing = 0.8f)
            null -> Unit
        }
    }
}

/**
 * Why the proof can no longer be sent at [now], or null while it can ([canSendProof]):
 * the deadline passed (answer 51) or the month of the day ([unlockAt]) ended (answer 61).
 */
internal fun proofClosedText(unlockAt: Instant, dueAt: Instant?, now: Instant): String? = when {
    canSendProof(unlockAt, dueAt, now) -> null
    hasPassed(dueAt, now) -> "El plazo ya pasó: la prueba ya no se puede enviar."
    else -> "Este mes ya se cerró: la prueba ya no se puede enviar."
}

/**
 * Whether «¡Prueba enviada!» shows beside the stamp: after an upload, and only
 * while the proof can still be sent, as the rest of [ProofUpload] (a deadline
 * that passes just after the upload leaves the closed text alone).
 */
internal fun showsProofSent(work: MediaWork, closed: Boolean): Boolean = work == MediaWork.Done && !closed

/** A proof section's title (board Abrir-Reto: Alfa Slab One, 18 sp). */
@Composable
private fun ProofTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 21.6.sp),
        modifier = Modifier.semantics { heading() },
    )
}

/**
 * The recipient's side (board Abrir-Reto): the proof sent so far with its
 * stamp, and the buttons to send one or replace it while it can still be sent
 * ([proofClosedText]).
 */
@Composable
internal fun ProofUpload(calendarId: String, dayId: String, unlockAt: Instant, dueAt: Instant?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The proof keeps one path, so a new upload bumps this to read and show it again.
    var revision by remember(calendarId, dayId) { mutableIntStateOf(0) }
    var work by remember(calendarId, dayId) { mutableStateOf<MediaWork>(MediaWork.Idle) }
    val state = rememberProof(calendarId, dayId, revision)
    // The phone's clock only hides the buttons: storage.rules decide on the server clock.
    val closedText = proofClosedText(unlockAt, dueAt, Instant.now())

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProofTitle("Tu prueba del reto")
        val proof = (state as? ProofState.Loaded)?.proof
        when (state) {
            ProofState.Loading -> Text("Buscando tu prueba…")
            ProofState.Error -> Text("No se pudo saber si ya enviaste una prueba.")
            is ProofState.Loaded -> if (proof == null) {
                if (closedText == null) {
                    Text(
                        "Cuando lo cumplas, envía una foto o un vídeo " +
                            "(de ${MediaLimits.PROOF_VIDEO_MAX.minutesLabel()} como máximo).",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.75.sp),
                    )
                }
            } else {
                key(revision) { RemoteMedia(proof.media, description = "Tu prueba del reto") }
                // «¡Prueba enviada!» stands over the timing, beside the stamp.
                ProofTiming(proof, dueAt, canChange = closedText == null) {
                    if (showsProofSent(work, closed = closedText != null)) MediaWorkStatus(work, doneText = PROOF_SENT)
                }
            }
        }
        if (closedText != null) {
            Text(closedText, style = MaterialTheme.typography.bodySmall)
        } else {
            if (work != MediaWork.Done || proof == null) MediaWorkStatus(work, doneText = PROOF_SENT)
            MediaSources(
                kinds = setOf(MediaKind.PHOTO, MediaKind.VIDEO),
                enabled = !work.isBusy && state !is ProofState.Loading,
                videoMax = MediaLimits.PROOF_VIDEO_MAX,
            ) { uris ->
                val uri = uris.first()
                scope.launch {
                    prepareAndUpload(
                        context,
                        storageDenied = "No se pudo enviar la prueba. Inténtalo de nuevo más tarde.",
                        report = { work = it },
                        prepare = { onProgress -> prepareProof(context, uri, onProgress) },
                        upload = { file, onProgress ->
                            uploadProof(calendarId, dayId, file, onProgress)
                            revision++
                        },
                    )
                }
            }
        }
    }
}

/** The builder's side: the proof, once the recipient has sent it, with its stamp. */
@Composable
internal fun ProofView(calendarId: String, dayId: String, dueAt: Instant?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProofTitle("Prueba del reto")
        when (val state = rememberProof(calendarId, dayId, revision = 0)) {
            ProofState.Loading -> Text("Buscando la prueba…")
            ProofState.Error -> Text("No se pudo cargar la prueba.")
            is ProofState.Loaded -> {
                val proof = state.proof
                if (proof == null) {
                    Text("Todavía no ha enviado la prueba.")
                } else {
                    RemoteMedia(proof.media, description = "La prueba del reto")
                    ProofTiming(proof, dueAt, canChange = false)
                }
            }
        }
    }
}
