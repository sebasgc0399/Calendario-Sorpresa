package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.launch
import java.time.Instant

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

/** A challenge's deadline, as both see it. */
@Composable
internal fun ChallengeDeadline(dueAt: Instant) {
    Text(
        // The phone's clock only picks the wording.
        text = if (hasPassed(dueAt, Instant.now())) {
            "El plazo era hasta el ${deadlineLabel(dueAt)}."
        } else {
            "Plazo: hasta el ${deadlineLabel(dueAt)}."
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
    )
}

/** Whether a proof came in time, when the challenge has a deadline. */
@Composable
private fun ProofTiming(proof: ProofFile, dueAt: Instant?) {
    if (dueAt == null || proof.sentAt == null) return
    Text(
        text = if (isLate(proof.sentAt, dueAt)) "Enviada después del plazo." else "Enviada a tiempo.",
        style = MaterialTheme.typography.bodySmall,
    )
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
 * The recipient's side: the proof sent so far, and the buttons to send one or
 * replace it while it can still be sent ([proofClosedText]).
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tu prueba del reto", style = MaterialTheme.typography.titleSmall)
        val proof = (state as? ProofState.Loaded)?.proof
        when (state) {
            ProofState.Loading -> Text("Buscando tu prueba…")
            ProofState.Error -> Text("No se pudo saber si ya enviaste una prueba.")
            is ProofState.Loaded -> if (proof == null) {
                if (closedText == null) {
                    Text(
                        "Cuando lo cumplas, envía una foto o un vídeo " +
                            "(de ${MediaLimits.PROOF_VIDEO_MAX.minutesLabel()} como máximo).",
                    )
                }
            } else {
                key(revision) { RemoteMedia(proof.media, description = "Tu prueba del reto") }
                ProofTiming(proof, dueAt)
                if (closedText == null) Text("Puedes cambiarla por otra.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (closedText != null) {
            Text(closedText, style = MaterialTheme.typography.bodySmall)
        } else {
            MediaWorkStatus(work, doneText = "¡Prueba enviada!")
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

/** The builder's side: the proof, once the recipient has sent it. */
@Composable
internal fun ProofView(calendarId: String, dayId: String, dueAt: Instant?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Prueba del reto", style = MaterialTheme.typography.titleSmall)
        when (val state = rememberProof(calendarId, dayId, revision = 0)) {
            ProofState.Loading -> Text("Buscando la prueba…")
            ProofState.Error -> Text("No se pudo cargar la prueba.")
            is ProofState.Loaded -> {
                val proof = state.proof
                if (proof == null) {
                    Text("Todavía no ha enviado la prueba.")
                } else {
                    RemoteMedia(proof.media, description = "La prueba del reto")
                    ProofTiming(proof, dueAt)
                }
            }
        }
    }
}
