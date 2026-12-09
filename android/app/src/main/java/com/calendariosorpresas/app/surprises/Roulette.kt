package com.calendariosorpresas.app.surprises

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val SEGMENT_DEGREES = 360f / SurpriseType.entries.size

// The wheel turns freely at this speed while the draw is being saved.
private const val FREE_SPIN_DEGREES_PER_MS = 0.9f
private const val LANDING_TURNS = 2

// Where the pointer stops inside the drawn segment (its half-width is 30°).
private const val LANDING_JITTER_DEGREES = 20f

// Starts as steep as the free spin (slope 0.75 / 0.25 = 3) and eases to a stop.
private val LandingEasing = CubicBezierEasing(0.25f, 0.75f, 0.5f, 1f)
private const val LANDING_EASING_START_SLOPE = 3f
private const val RESULT_PAUSE_MS = 700L

private enum class Phase { Idle, Spinning, Failed }

/**
 * Degrees to turn from [current] so the [type]'s segment stops under the
 * pointer at the top, after [LANDING_TURNS] full turns. Segment `i` sits at
 * `i * SEGMENT_DEGREES` clockwise from the top when the wheel is at 0.
 */
private fun landingDistance(current: Float, type: SurpriseType, jitter: Float): Float {
    val target = (jitter - type.ordinal * SEGMENT_DEGREES).mod(360f)
    return LANDING_TURNS * 360f + (target - current.mod(360f)).mod(360f)
}

/**
 * The roulette of an empty day. The type is drawn at random the moment the
 * wheel starts ("lo que sale es ley") and [save]d right away; the wheel turns
 * freely until the save answers, then slows down onto the type that stands
 * and reports it to [onLanded]. A failed save keeps the same draw for the retry.
 *
 * [save] returns the type that stands and throws [FirebaseFirestoreException].
 */
@Composable
internal fun Roulette(
    save: suspend (SurpriseType) -> SurpriseType,
    onLanded: (SurpriseType) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(Phase.Idle) }
    var drawn by remember { mutableStateOf<SurpriseType?>(null) }

    fun spin(type: SurpriseType) {
        phase = Phase.Spinning
        scope.launch {
            val saving = async {
                try {
                    save(type)
                } catch (e: FirebaseFirestoreException) {
                    Log.w("Roulette", "Could not save the draw", e)
                    null
                }
            }
            while (saving.isActive) {
                rotation.animateTo(
                    targetValue = rotation.value + 360f,
                    animationSpec = tween((360f / FREE_SPIN_DEGREES_PER_MS).toInt(), easing = LinearEasing),
                )
            }
            val stands = saving.await()
            if (stands == null) {
                phase = Phase.Failed
                return@launch
            }
            val jitter = Random.nextFloat() * 2 * LANDING_JITTER_DEGREES - LANDING_JITTER_DEGREES
            val distance = landingDistance(rotation.value, stands, jitter)
            rotation.animateTo(
                targetValue = rotation.value + distance,
                animationSpec = tween(
                    durationMillis = (distance * LANDING_EASING_START_SLOPE / FREE_SPIN_DEGREES_PER_MS).toInt(),
                    easing = LandingEasing,
                ),
            )
            delay(RESULT_PAUSE_MS)
            onLanded(stands)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Gira la ruleta para saber qué sorpresa va este día. Lo que sale es ley.")
        Text(
            text = "▼",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Wheel(rotation = { rotation.value })
        when (phase) {
            Phase.Idle -> Button(onClick = { spin(SurpriseType.entries.random().also { drawn = it }) }) {
                Text("¡Girar!")
            }
            Phase.Spinning -> Text(
                text = "Girando…",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Phase.Failed -> {
                Text(
                    text = "No se pudo guardar el sorteo. Revisa tu conexión.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Button(onClick = { drawn?.let(::spin) }) { Text("Reintentar") }
            }
        }
    }
}

@Composable
private fun Wheel(rotation: () -> Float) {
    val textMeasurer = rememberTextMeasurer()
    val segmentColors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
    val labelColor = MaterialTheme.colorScheme.onPrimary
    val labelStyle = MaterialTheme.typography.labelLarge
    Canvas(
        modifier = Modifier
            .size(220.dp)
            .semantics { contentDescription = "Ruleta con los seis tipos de sorpresa" },
    ) {
        val radius = size.minDimension / 2
        // rotation() is read here, in the draw phase, so each frame only redraws.
        rotate(rotation()) {
            SurpriseType.entries.forEachIndexed { index, type ->
                rotate(index * SEGMENT_DEGREES) {
                    drawArc(
                        color = segmentColors[index % segmentColors.size],
                        startAngle = -90f - SEGMENT_DEGREES / 2,
                        sweepAngle = SEGMENT_DEGREES,
                        useCenter = true,
                    )
                    val label = textMeasurer.measure(type.label, labelStyle)
                    drawText(
                        textLayoutResult = label,
                        color = labelColor,
                        topLeft = Offset(
                            x = center.x - label.size.width / 2f,
                            y = center.y - radius * 0.65f - label.size.height / 2f,
                        ),
                    )
                }
            }
        }
    }
}
