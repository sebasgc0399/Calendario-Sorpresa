package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/**
 * The batch's press veil (abrir-dia, "Conventions", O1 and A0-A0v; album O0
 * and L0; otras-ideas 2a, 2v and 9a), for the drawn almanac objects only:
 * the picker's sheets and days, the idea rows and the like. Buttons, and the
 * Material rows and cards, keep the theme's ripple bounded to their shape
 * (UX batch F3). Ink at [ALPHA] in over [rise] from the
 * touch-down, held while the finger stays, out over [fall] from the release
 * or a cancel, from wherever it was. It answers the finger with no haptic.
 */
object PressVeilMotion {
    const val ALPHA = 0.06f

    val rise = Timing(100, 0, StandardEasing)

    val fall = Timing(120, 0, AccelerateEasing)

    /** The 48 dp disc of the cell and the back arrow (abrir-dia SPEC.md:58, :302-303). */
    val DISC = DpSize(48.dp, 48.dp)
}

/**
 * The press veil as an indication, for
 * `Modifier.clickable(interactionSource, indication = veil, …)`, which keeps
 * the click's semantics and its role. It draws [shape] in [ink] under the
 * target's content, centred in it, [size] big; a dimension left unspecified
 * takes the target's (the arrow's whole 48 dp target, an idea's row). Build it
 * with [rememberPressVeil], which takes the ink from the palette.
 */
class PressVeil(
    private val shape: Shape,
    private val ink: Color,
    private val size: DpSize = DpSize.Unspecified,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressVeilNode(interactionSource, shape, ink, size)

    override fun equals(other: Any?) =
        other is PressVeil && other.shape == shape && other.ink == ink && other.size == size

    override fun hashCode() = (shape.hashCode() * 31 + ink.hashCode()) * 31 + size.hashCode()
}

/**
 * A press veil in the palette's ink: the ink is `onSurface`, every palette's
 * ink, so the 6 % shows on the dark palettes too (a fixed dark ink would not).
 * The cell takes `rememberPressVeil(CircleShape, PressVeilMotion.DISC)`, the
 * back arrow `rememberPressVeil(CircleShape)` on its 48 dp target.
 */
@Composable
fun rememberPressVeil(shape: Shape, size: DpSize = DpSize.Unspecified): PressVeil {
    val ink = MaterialTheme.colorScheme.onSurface
    return remember(shape, size, ink) { PressVeil(shape, ink, size) }
}

/**
 * Where the veil sits in a [target]: centred, [width] by [height] (px), each
 * the target's own when null.
 */
internal fun pressVeilRect(target: Size, width: Float?, height: Float?): Rect {
    val w = width ?: target.width
    val h = height ?: target.height
    val left = (target.width - w) / 2f
    val top = (target.height - h) / 2f
    return Rect(left, top, left + w, top + h)
}

/**
 * Moves [alpha] as the presses among [interactions] come and go: in while any
 * finger is down, out once the last one lifts or cancels; a change cuts the
 * running tween short, so the veil leaves from wherever it was. Without
 * [animate] (no animations, "Quitar animaciones") it cuts in and out at once.
 * [redraw] runs on every frame it moves.
 */
internal suspend fun followPresses(
    interactions: Flow<Interaction>,
    alpha: Animatable<Float, AnimationVector1D>,
    animate: () -> Boolean,
    redraw: () -> Unit,
) {
    val down = mutableSetOf<PressInteraction.Press>()
    interactions
        .mapNotNull { interaction ->
            when (interaction) {
                is PressInteraction.Press -> down.add(interaction)
                is PressInteraction.Release -> down.remove(interaction.press)
                is PressInteraction.Cancel -> down.remove(interaction.press)
                else -> return@mapNotNull null
            }
            down.isNotEmpty()
        }
        .distinctUntilChanged()
        .collectLatest { pressed ->
            val target = if (pressed) PressVeilMotion.ALPHA else 0f
            if (animate()) {
                val timing = if (pressed) PressVeilMotion.rise else PressVeilMotion.fall
                alpha.animateTo(target, timing.tween()) { redraw() }
            } else {
                alpha.snapTo(target)
                redraw()
            }
        }
}

private class PressVeilNode(
    private val source: InteractionSource,
    private val shape: Shape,
    private val ink: Color,
    private val veilSize: DpSize,
) : Modifier.Node(), DrawModifierNode {
    private val alpha = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            alpha.snapTo(0f)
            // animatorsEnabled() cuts the veil even if this scope did not carry the MotionDurationScale
            // (abrir-dia and otras-ideas, "Not verified").
            followPresses(source.interactions, alpha, ::animatorsEnabled) { invalidateDraw() }
        }
    }

    override fun ContentDrawScope.draw() {
        val shown = alpha.value
        if (shown > 0f) {
            val width = veilSize.width.takeIf { it.isSpecified }?.toPx()
            val height = veilSize.height.takeIf { it.isSpecified }?.toPx()
            val veil = pressVeilRect(size, width, height)
            translate(veil.left, veil.top) {
                drawOutline(shape.createOutline(veil.size, layoutDirection, this), ink, alpha = shown)
            }
        }
        drawContent()
    }
}
