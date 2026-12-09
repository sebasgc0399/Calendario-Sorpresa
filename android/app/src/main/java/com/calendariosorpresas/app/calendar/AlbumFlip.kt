package com.calendariosorpresas.app.calendar

import android.os.SystemClock
import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * The album's month flip (Video Studio, album/SPEC.md; the user: «Sí, apruébalo
 * así»). A month is a sheet hinged at the screen's top edge, the binding of a
 * wall almanac: it comes down onto the list when opened and lifts past edge-on
 * when left. The angle θ is the lift in degrees: 0 flat over the list, 90
 * edge-on, the bottom edge toward the viewer. No haptics: re-reading a past
 * month is not news.
 */

/** The leave's spring aims just past edge-on, so it is still fast when it crosses 90°. */
internal const val FLIP_LEAVE_TARGET = 96f

/** How far a predictive back lifts the sheet: enough to show the opened card, and the lift decides. */
internal const val FLIP_BACK_RANGE = 70f

/** The camera's distance from the sheet, in heights of the sheet. */
internal const val FLIP_CAMERA_FACTOR = 3.33f

/** The angle at which the sheet is gone: edge-on, it shows nothing. */
private const val EDGE_ON = 90f

private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Coming down: critically damped, so it never passes flat. */
private val OpenSpring = spring<Float>(dampingRatio = 1f, stiffness = 400f)

/** Lifting away: la ventanita's leave; its overshoot happens past edge-on, where nothing is drawn. */
private val LeaveSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 140f)

private fun radians(degrees: Float): Double = Math.toRadians(degrees.toDouble())

/**
 * Where the bottom edge of a sheet [heightPx] tall shows, in px below the hinge,
 * lifted by [theta] with the camera [cameraPx] away on the hinge's axis.
 */
internal fun flipEdgeY(theta: Float, heightPx: Float, cameraPx: Float): Float {
    val angle = radians(theta)
    return (heightPx * cos(angle) / (1 - heightPx / cameraPx * sin(angle))).toFloat()
}

/** The shadow band's ink under the bottom edge: none flat and edge-on, 12 % at 45°. */
internal fun flipShadowAlpha(theta: Float): Float = 0.12f * sin(2 * radians(theta)).toFloat()

/** The shadow band's height in dp: 8 flat, 32 edge-on. */
internal fun flipShadowHeightDp(theta: Float): Float = 8f + 24f * sin(radians(theta)).toFloat()

/**
 * The sheet's angle under a predictive back at [progress] (0 to 1), from the
 * angle it had when the gesture began ([start]): up to [FLIP_BACK_RANGE] on the
 * standard easing, which gets out of the way early. Above the range it holds.
 */
internal fun backGestureAngle(start: Float, progress: Float): Float {
    val top = max(FLIP_BACK_RANGE, start)
    return start + (top - start) * Standard.transform(progress)
}

/**
 * Which month lies over the album's list ([openId]), and its lift ([angle]). A
 * month restored open, after the process was recreated, is flat.
 */
@Stable
internal class AlbumFlip(initialId: String?, private val scope: CoroutineScope) {
    var openId by mutableStateOf(initialId)
        private set

    val angle = Animatable(if (initialId != null) 0f else EDGE_ON).apply { updateBounds(lowerBound = 0f) }

    /** Counts the flips, so a leave that was overtaken never closes a month opened after it. */
    private var flips = 0

    /** Opens [id]: the month comes down from edge-on, over the list, which stays still. */
    fun open(id: String) {
        flips++
        openId = id
        scope.launch {
            angle.snapTo(EDGE_ON)
            angle.animateTo(0f, OpenSpring)
        }
    }

    /**
     * Lifts the open month past edge-on from where it is, keeping the angle's
     * [velocity] (degrees per second). It is gone, and the list takes touches,
     * the frame it reaches edge-on; with «Quitar animaciones», at once.
     */
    fun leave(velocity: Float = angle.velocity) {
        val flip = ++flips
        scope.launch {
            try {
                angle.animateTo(FLIP_LEAVE_TARGET, LeaveSpring, initialVelocity = velocity) { closeIfGone(flip) }
            } finally {
                closeIfGone(flip)
            }
        }
    }

    private fun closeIfGone(flip: Int) {
        if (flip == flips && angle.value >= EDGE_ON) openId = null
    }

    /**
     * A predictive back: the sheet follows the finger up to [FLIP_BACK_RANGE],
     * then a commit lifts it away and a cancel brings it down flat, each with the
     * finger's speed. A back with no edge swipe (the 3-button back) is the arrow's
     * leave. With «Quitar animaciones» the sheet stays still under the finger.
     */
    suspend fun followBack(progress: Flow<BackEventCompat>) {
        if (openId == null) {
            progress.collect {}
            return
        }
        flips++
        val follow = animatorsEnabled()
        var velocity = 0f
        try {
            // Inside the try: a gesture cancelled while this waits still brings the month down.
            angle.stop()
            val start = angle.value
            var last = start
            var lastMs = 0L
            progress.collect { event ->
                if (event.swipeEdge == BackEventCompat.EDGE_NONE || !follow) return@collect
                val target = backGestureAngle(start, event.progress)
                // The event's own frame time (API 36 and up): two events collected late together keep their real spacing.
                val ms = if (event.frameTimeMillis > 0) event.frameTimeMillis else SystemClock.uptimeMillis()
                if (lastMs in 1 until ms) velocity = (target - last) * 1000f / (ms - lastMs)
                last = target
                lastMs = ms
                angle.snapTo(target)
            }
            leave(velocity)
        } catch (cancelled: CancellationException) {
            scope.launch { angle.animateTo(0f, OpenSpring, initialVelocity = velocity) }
            throw cancelled
        }
    }

    companion object {
        /** Keeps the open month's id across a recreated process; it comes back flat. */
        fun saver(scope: CoroutineScope): Saver<AlbumFlip, String> = Saver(
            save = { it.openId },
            restore = { AlbumFlip(it, scope) },
        )
    }
}

/** The month as a sheet hinged at its top edge, lifted by [theta]. */
internal fun Modifier.flipSheet(theta: () -> Float): Modifier = graphicsLayer {
    transformOrigin = TransformOrigin(0.5f, 0f)
    // Negative: the bottom edge comes toward the viewer.
    rotationX = -theta()
    // The layer's camera distance is in 72ths of its px (Skia's 3D view).
    cameraDistance = size.height * FLIP_CAMERA_FACTOR / 72f
}

/**
 * The soft band of [color] the lifted sheet casts on the list under its bottom
 * edge, the full width, so the swinging edge reads as a sheet in front and not as
 * a flat wipe. None at rest and none edge-on.
 */
@Composable
internal fun FlipShadow(theta: () -> Float, color: Color, modifier: Modifier = Modifier) {
    Spacer(
        modifier.drawBehind {
            val angle = theta()
            val alpha = flipShadowAlpha(angle)
            if (alpha <= 0f) return@drawBehind
            val top = flipEdgeY(angle, size.height, size.height * FLIP_CAMERA_FACTOR)
            val height = flipShadowHeightDp(angle).dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(color.copy(alpha = alpha), Color.Transparent), startY = top, endY = top + height),
                topLeft = Offset(0f, top),
                size = Size(size.width, height),
            )
        },
    )
}
