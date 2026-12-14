package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.AppButtonSize
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.Haptics
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import com.calendariosorpresas.app.ui.outlinedButtonTextStyle
import com.calendariosorpresas.app.ui.secondaryLook
import com.calendariosorpresas.app.ui.theme.AppType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.textLinePx
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/*
 * The pencil ideas list (boards Armar-Mensaje and Armar-Ideas; motion: Video
 * Studio's otras-ideas SPEC). "El lápiz es una sugerencia; la tinta es lo que
 * la persona hace suyo": the lines are graphite, and a tapped one flies into
 * the field at its cursor, turning to ink. «Otras ideas» erases the lines in
 * one pass and the new ones write themselves, one by one, as they arrive.
 * With "Quitar animaciones" every step is a cut (section 5). No sparkle,
 * nothing that says "IA": paper and pencil.
 */

/** What leaves: `CubicBezierEasing(0.3f, 0f, 1f, 1f)` (ACC). */
private val Leave = CubicBezierEasing(0.3f, 0f, 1f, 1f)

/** What arrives: `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)` (DEC). */
private val Arrive = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** The flight: Material 3's standard curve. */
private val FlightEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** An idea's row: a 48 dp touch target (S6). */
internal val IdeaRowHeight = 48.dp

/** A slot: the row and its 1 dp rule. */
internal val IdeaRulePitch = IdeaRowHeight + 1.dp

/**
 * The gap between the heading row and the first of [slots] rows: none while no
 * row is on the paper, so a list with no ideas is its heading row alone (phone
 * pass 1, UX's answer A).
 */
internal fun ideasRowsGap(slots: Int): Dp = if (slots > 0) 6.dp else 0.dp

private val BulletWidth = 14.dp
private val BulletGap = 10.dp

/** The row's trailing «+», drawing only: the row reads as a button already. */
private val PlusSize = 20.dp

/** The tip's point sits this far right of the written text. */
private val TipDx = 2.6.dp

/** The board's line: the body style on an 18 line, in graphite. */
private val LineStyle = TextStyle(lineHeight = 18.sp)

/** An idea's text: the body style (the theme's bodyLarge) on the board's line. */
private val IdeaText = AppType.body.merge(LineStyle)

/** One line of an idea's text, in px, as Compose lays it out: the dash's slot (A15). */
internal fun Density.ideaFirstLinePx(): Float = textLinePx(IdeaText)

/** The tip's sharpened wood and its body (the boards' pencil). */
private val Wood = Color(0xFFE8CBA2)
private val Body = Color(0xFF8C6400)

/**
 * Where a chosen idea lands: the field reports its text layout and where its
 * text sits ([onTextLayout], [onTextPositioned]), and the list flies the copy
 * to the cursor's rect.
 */
@Stable
class IdeaTarget {
    private var layout: TextLayoutResult? = null
    private var coordinates: LayoutCoordinates? = null

    fun onTextLayout(layout: TextLayoutResult) {
        this.layout = layout
    }

    fun onTextPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    /** The cursor's rect at [offset], in [into]'s coordinates; null when the field is not laid out. */
    internal fun cursorIn(into: LayoutCoordinates, offset: Int): Rect? {
        val text = coordinates?.takeIf { it.isAttached && into.isAttached } ?: return null
        val layout = layout ?: return null
        val rect = layout.getCursorRect(offset.coerceIn(0, layout.layoutInput.text.length))
        return Rect(into.localPositionOf(text, rect.topLeft), Size(rect.width, rect.height))
    }
}

/** One line of the list as the pencil draws it. */
@Stable
internal class PenRow(val text: String, whole: Boolean) {
    /** How far the writing is, in ms into the line; null once the line is whole. */
    var writtenMs by mutableStateOf(if (whole) null else 0.0)
    var alpha by mutableFloatStateOf(1f)
    var layout: TextLayoutResult? = null
    var coordinates: LayoutCoordinates? = null
    val rhythm by lazy { lineRhythm(text) }

    /** Tapped while being written: it completes at once (section 2, D2). */
    var completed = false
}

/** A copy of an idea on its way to the field, in the list's coordinates. */
internal class IdeaFlight(val text: String, val from: Offset, val fromBaseline: Float, val to: Rect) {
    val progress = Animatable(0f)
}

/**
 * The pencil's state. Positions of the rows, the tip and the smudge are in the
 * rows' box ([rowsBox]); the flight is in the whole list's ([list]).
 */
@Stable
internal class Pen(lines: List<String>) {
    val rows = mutableStateListOf<PenRow>().apply { addAll(lines.map { PenRow(it, whole = true) }) }

    /** True from a phase's start until its tip has gone. */
    var busy by mutableStateOf(false)

    /** The old lines' widths (px) under the eraser: the smudge follows them. */
    var erasedWidths by mutableStateOf(emptyList<Float>())
    var wiping by mutableStateOf(false)

    /** The eraser's front, 0 to 1 across the list. */
    var front by mutableFloatStateOf(0f)

    /** The smudge's strength, 0 to 1 (drawn at 7 %). */
    var smudge by mutableFloatStateOf(0f)

    var tipAlpha by mutableFloatStateOf(0f)
    var tip by mutableStateOf(Offset.Zero)
    var dots by mutableStateOf(emptyList<Pair<Offset, Float>>())

    var flight by mutableStateOf<IdeaFlight?>(null)

    var list: LayoutCoordinates? = null
    var rowsBox: LayoutCoordinates? = null
    val slots = mutableMapOf<Int, LayoutCoordinates>()

    /** The newest phase's number: only that phase may put the pencil down. */
    private var turn = 0

    /**
     * A phase takes the pencil, clean: what a phase it cancelled left in the
     * air (its tip, its dots, its eraser's mask) goes, since that phase's own
     * cleanup may come later and must leave this one alone. Its number, for [putDown].
     */
    fun takeUp(): Int {
        settle()
        busy = true
        return ++turn
    }

    /**
     * Phase [turn] ended or was cancelled: the pencil goes down (no tip, no
     * dots, no eraser running), unless a newer phase has taken it since. A
     * cancelled phase's cleanup can run after the next one began, and the
     * newer request's state is its own (as b4705ba keeps a late answer to its
     * own request).
     */
    fun putDown(turn: Int) {
        if (turn != this.turn) return
        settle()
        busy = false
    }

    private fun settle() {
        wiping = false
        tipAlpha = 0f
        dots = emptyList()
    }

    /** Slot [k]'s top in the rows' box. */
    fun slotTop(k: Int, density: Density): Float {
        val box = rowsBox?.takeIf { it.isAttached }
        val slot = slots[k]?.takeIf { it.isAttached }
        if (box != null && slot != null) return box.localPositionOf(slot, Offset.Zero).y
        return with(density) { k * IdeaRulePitch.toPx() }
    }

    /** Where the tip waits on slot [k]: the row's start plus 2.6 dp, hovering over the line's baseline. */
    fun slotStart(k: Int, density: Density): Offset = with(density) {
        val baseline = slotTop(k, density) + (IdeaRowHeight.toPx() - LineStyle.lineHeight.toPx()) / 2 + 14.sp.toPx()
        Offset(TipDx.toPx(), baseline - TIP_HOVER.dp.toPx())
    }
}

private suspend fun motionScale(): Float = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f

/**
 * The list: [heading] on the left ([headingSpoken] for a screen reader),
 * «Otras ideas» on the right ([onOtherIdeas]; null leaves it out), and the
 * [lines] in pencil. [writing] is true while ideas are on their way; each new
 * request bumps [phase], and [erase] says whether it erases the lines shown
 * first. A tapped finished line, or the one being written, flies to [target]
 * at the offset [insertionOffset] gives for it, and [onChosen] gets it when
 * its ink lands, with the CONFIRM haptic; [onFlying] follows the flight (the
 * field's placeholder leaves with it). Without a target, it goes in at once.
 * The copy flies over what comes after the list, so give the list a higher
 * `zIndex` than its siblings.
 *
 * The conversation's quick replies have no «Otras ideas»: [showsWriting]
 * puts «Escribiendo…» in its place while the ideas are on their way or being
 * written, and [startLines] are the lines already on the paper when the list
 * first shows (the replies a new request's eraser wipes); null starts it from
 * [lines]. The editor leaves both at their defaults.
 */
@Composable
fun PencilIdeasList(
    heading: String,
    headingSpoken: String,
    lines: List<String>,
    writing: Boolean,
    phase: Int,
    erase: Boolean,
    enabled: Boolean,
    onOtherIdeas: (() -> Unit)?,
    target: IdeaTarget?,
    insertionOffset: (String) -> Int,
    onChosen: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFlying: (Boolean) -> Unit = {},
    showsWriting: Boolean = false,
    startLines: List<String>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val graphite = lerp(palette.muted, scheme.onSurface, 0.15f)
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val pen = remember { Pen(startLines ?: lines) }
    val currentLines by rememberUpdatedState(lines)
    val stillWriting by rememberUpdatedState(writing)
    val currentOnChosen by rememberUpdatedState(onChosen)
    val currentOnFlying by rememberUpdatedState(onFlying)
    val currentOffset by rememberUpdatedState(insertionOffset)
    val fieldStyle = MaterialTheme.typography.bodyLarge

    LaunchedEffect(phase) {
        if (phase > 0) pen.runPhase(erase, density, { currentLines }, { stillWriting })
    }
    // At rest the list shows the stored lines as they are (an idea that came late, a new preparation).
    LaunchedEffect(lines, writing, pen.busy) {
        if (!writing && !pen.busy && pen.rows.map { it.text } != lines) {
            pen.rows.clear()
            pen.rows.addAll(lines.map { PenRow(it, whole = true) })
        }
    }

    fun choose(row: PenRow) {
        haptics.perform(Haptic.RELEASE)
        if (pen.flight != null) return
        if (row.writtenMs != null) {
            row.completed = true
            row.writtenMs = null
        }
        scope.launch {
            val list = pen.list?.takeIf { it.isAttached }
            val text = row.coordinates?.takeIf { it.isAttached }
            val to = list?.let { target?.cursorIn(it, currentOffset(row.text)) }
            if (motionScale() == 0f || list == null || text == null || to == null) {
                currentOnChosen(row.text)
                haptics.perform(Haptic.CONFIRM)
                return@launch
            }
            val flight = IdeaFlight(row.text, list.localPositionOf(text, Offset.Zero), row.layout?.firstBaseline ?: 0f, to)
            pen.flight = flight
            currentOnFlying(true)
            try {
                flight.progress.animateTo(1f, tween(350, easing = FlightEasing))
            } finally {
                pen.flight = null
                currentOnFlying(false)
            }
            currentOnChosen(row.text)
            haptics.perform(Haptic.CONFIRM)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { pen.list = it }
            .drawWithContent {
                drawContent()
                pen.flight?.let { drawFlight(it, measurer, fieldStyle, graphite, scheme.onSurface) }
            },
    ) {
        // At least the board's 24, and as tall as its text at a larger font size. The heading takes
        // what the button leaves, and never wraps: at a larger font it tightens, never the button's
        // words (UX rule 6; window 2, item 8).
        Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            OneLineHeading(heading, headingSpoken, palette.muted, measurer, Modifier.weight(1f))
            if (onOtherIdeas != null) {
                // As wide as the widest of the button and «Escribiendo…» so far, so the heading keeps its cut.
                var trailingWidest by remember(density) { mutableIntStateOf(0) }
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier
                        .widthIn(min = with(density) { trailingWidest.toDp() })
                        .onSizeChanged { trailingWidest = max(trailingWidest, it.width) },
                ) {
                    Crossfade(targetState = writing || pen.busy, animationSpec = tween(120), label = "otrasIdeas") { busy ->
                        if (busy) {
                            // As tall as the button it stands for, so the heading's row keeps its height.
                            Box(Modifier.heightIn(min = AppButtonSize.CompactTouch), contentAlignment = Alignment.Center) {
                                WritingLabel()
                            }
                        } else {
                            OtherIdeasButton(enabled, haptics) {
                                haptics.perform(Haptic.RELEASE)
                                onOtherIdeas()
                            }
                        }
                    }
                }
            } else if (showsWriting) {
                Crossfade(targetState = writing || pen.busy, animationSpec = tween(120), label = "escribiendo") { busy ->
                    if (busy) WritingLabel()
                }
            }
        }
        val rule = palette.almanac.notebookRule
        val smudgeColor = lerp(palette.muted, scheme.onSurface, 0.3f)
        val point = lerp(palette.muted, scheme.onSurface, 0.6f)
        val slots = if (pen.busy || writing || pen.erasedWidths.isNotEmpty()) maxOf(IDEAS_PER_LIST, pen.rows.size) else pen.rows.size
        Column(
            modifier = Modifier
                .padding(top = ideasRowsGap(slots))
                .fillMaxWidth()
                .onGloballyPositioned { pen.rowsBox = it }
                .drawBehind { drawSmudge(pen, smudgeColor) }
                .graphicsLayer { compositingStrategy = if (pen.wiping) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
                .drawWithContent {
                    drawContent()
                    if (pen.wiping) {
                        // The eraser's front, soft over 14 dp: what is left of it is gone.
                        val soft = 14.dp.toPx()
                        val front = (size.width + soft) * pen.front
                        drawRect(
                            Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = front - soft, endX = front),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    drawTip(pen, point, graphite)
                },
        ) {
            for (slot in 0 until slots) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = IdeaRulePitch)
                        .onGloballyPositioned { pen.slots[slot] = it }
                        .drawBehind {
                            val width = 1.dp.toPx()
                            drawRect(rule, Offset(0f, size.height - width), Size(size.width, width))
                        },
                ) {
                    pen.rows.getOrNull(slot)?.let { row ->
                        // A line under the eraser is on its way out: a tap would send an old idea.
                        IdeaLine(row, graphite, enabled && !pen.wiping && pen.flight == null) { choose(row) }
                    }
                }
            }
        }
    }
}

/** The overline's own cut: 11 sp, tracked a quarter em ([com.calendariosorpresas.app.ui.theme.AppType.overline]). */
private val OverlineCut = HeadingCut(11f, 2.75f)

/**
 * The list's [heading] on one line in the width it is given (UX window 2,
 * item 8): the overline when it fits, else tightened, then smaller
 * ([fitHeading]), as [measurer] measures it; past the smallest cut it ends in
 * «…». A screen reader hears [headingSpoken].
 */
@Composable
private fun OneLineHeading(heading: String, headingSpoken: String, color: Color, measurer: TextMeasurer, modifier: Modifier) {
    val overline = MaterialTheme.typography.labelSmall
    fun styleOf(cut: HeadingCut) =
        if (cut == OverlineCut) overline else overline.copy(fontSize = cut.sizeSp.sp, letterSpacing = cut.letterSpacingSp.sp)
    BoxWithConstraints(modifier) {
        val available = constraints.maxWidth
        val style = remember(heading, overline, measurer, available) {
            styleOf(
                fitHeading(available.toFloat()) { size, spacing ->
                    measurer.measure(heading, styleOf(HeadingCut(size, spacing)), softWrap = false, maxLines = 1).size.width.toFloat()
                },
            )
        }
        Text(
            text = heading,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
                heading()
                contentDescription = headingSpoken
            },
        )
    }
}

/** «Escribiendo…» in the muted role, read out when it shows. */
@Composable
private fun WritingLabel() {
    Text(
        text = WRITING_LABEL,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalPalette.current.muted,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** «Otras ideas»' leading mark: a circling arrow, a 24-unit shape for `Icon`'s tint. */
private val RefreshGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "OtherIdeasRefresh",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M17.65 6.35A7.96 7.96 0 0 0 12 4a8 8 0 1 0 7.73 10h-2.08A6 6 0 1 1 12 6c1.66 0 3.14.69 4.22 1.78L13 11h7V4z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

/**
 * «Otras ideas»: a compact Secondary (S1) with its leading circling arrow, 44
 * drawn in a 48 dp touch target, on the set's line, shape and words. A finger
 * down plays the press haptic ([PressHaptic]), which is why it holds its own
 * interaction source instead of using `SecondaryButton`.
 */
@Composable
private fun OtherIdeasButton(enabled: Boolean, haptics: Haptics, onClick: () -> Unit) {
    val look = secondaryLook(MaterialTheme.colorScheme, enabled)
    val source = remember { MutableInteractionSource() }
    PressHaptic(source, haptics)
    // As the set's compact buttons: Material's 48 dp minimum stays off, so the drawn button is 44.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(start = 8.dp)
                .heightIn(min = AppButtonSize.CompactTouch),
        ) {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                border = look.line,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = look.content,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = look.content,
                ),
                contentPadding = PaddingValues(horizontal = AppButtonSize.SecondaryCompactPadding),
                interactionSource = source,
                modifier = Modifier.heightIn(min = AppButtonSize.Compact),
            ) {
                Icon(RefreshGlyph, contentDescription = null, modifier = Modifier.size(AppButtonSize.Icon))
                Spacer(Modifier.width(AppButtonSize.IconGap))
                Text("Otras ideas", style = outlinedButtonTextStyle())
            }
        }
    }
}

/** A finger down plays the press haptic; the click plays the release itself, so a cancelled press plays nothing more. */
@Composable
private fun PressHaptic(source: MutableInteractionSource, haptics: Haptics) {
    LaunchedEffect(source, haptics) {
        source.interactions.collect { if (it is PressInteraction.Press) haptics.perform(Haptic.PRESS) }
    }
}

/**
 * One idea: the pencil bullet and the text in graphite, shown as far as the
 * pencil has written it, and at the row's end a «+» once the line is whole.
 */
@Composable
private fun IdeaLine(row: PenRow, graphite: Color, enabled: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember(row) { MutableInteractionSource() }
    PressHaptic(source, haptics)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BulletGap),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = IdeaRowHeight)
            // The press veil: the row's own box, corner 4 (otras-ideas 9a).
            .clickable(
                interactionSource = source,
                indication = rememberPressVeil(RoundedCornerShape(4.dp)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 6.dp)
            .graphicsLayer { alpha = row.alpha },
    ) {
        // The dash and the text, top-aligned: the dash centres in a slot one line tall, so on a
        // reply of several lines it sits on the first, like a bullet; the «+» stays centred (A15).
        Row(horizontalArrangement = Arrangement.spacedBy(BulletGap), modifier = Modifier.weight(1f)) {
            val slot = with(LocalDensity.current) { ideaFirstLinePx().toDp() }
            Box(Modifier.height(slot), contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.armar_dash),
                    contentDescription = null,
                    tint = graphite,
                    modifier = Modifier
                        .size(width = BulletWidth, height = 10.dp)
                        .drawWithContent {
                            val ms = row.writtenMs
                            val shown = if (ms == null) 1f else row.rhythm.at(ms).let { if (it.word < 0) it.progress.toFloat() else 1f }
                            if (shown > 0f) clipRect(right = size.width * shown) { this@drawWithContent.drawContent() }
                        },
                )
            }
            // The rest of the row holds the text at its own width (the eraser's smudge follows it).
            Box(Modifier.weight(1f)) {
                Text(
                    text = row.text,
                    style = IdeaText,
                    color = graphite,
                    onTextLayout = { row.layout = it },
                    modifier = Modifier
                        .onGloballyPositioned { row.coordinates = it }
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            val ms = row.writtenMs
                            val layout = row.layout
                            if (ms == null || layout == null) {
                                drawContent()
                                return@drawWithContent
                            }
                            val edge = edgeOf(row, layout, ms) ?: return@drawWithContent
                            revealUpTo(layout, edge) { this@drawWithContent.drawContent() }
                        },
                )
            }
        }
        // The «+»: drawing only, in graphite, once the pencil has finished the line.
        Canvas(Modifier.size(PlusSize)) {
            if (row.writtenMs != null) return@Canvas
            val stroke = 1.5.dp.toPx()
            val arm = 6.dp.toPx()
            val middle = center
            drawLine(graphite, Offset(middle.x - arm, middle.y), Offset(middle.x + arm, middle.y), stroke, StrokeCap.Round)
            drawLine(graphite, Offset(middle.x, middle.y - arm), Offset(middle.x, middle.y + arm), stroke, StrokeCap.Round)
        }
    }
}

/** Where the writing's leading edge is: on text line [line], at [x] in the text's own coordinates. */
private data class Edge(val line: Int, val x: Float)

/**
 * The leading edge of [row] [ms] into its writing, or null while the bullet
 * is still being drawn. Within a word it moves linearly between the x of its
 * first and last character, measured from the [layout]; past the last word it
 * carries on at that word's speed (the catch-up of the edge's gradient).
 */
private fun edgeOf(row: PenRow, layout: TextLayoutResult, ms: Double): Edge? {
    val rhythm = row.rhythm
    val point = rhythm.at(ms)
    if (point.word < 0 || rhythm.words.isEmpty()) return null
    val word = rhythm.words[point.word]
    val line = layout.getLineForOffset(word.from)
    val x0 = layout.getHorizontalPosition(word.from, usePrimaryDirection = true)
    val x1 = if (word.to < layout.getLineEnd(line)) layout.getHorizontalPosition(word.to, usePrimaryDirection = true) else layout.getLineRight(line)
    val past = ms - rhythm.totalMs
    if (past > 0 && point.word == rhythm.words.lastIndex) {
        val speed = (x1 - x0) / (word.t1 - word.t0)
        return Edge(line, (x1 + past * speed).toFloat())
    }
    return Edge(line, x0 + (x1 - x0) * point.progress.toFloat())
}

/**
 * Draws [content] up to [edge]: the text lines above it whole, its own line up
 * to the edge with the last 2.5 characters fading from 100 % to 50 %, nothing
 * below it.
 */
private fun DrawScope.revealUpTo(layout: TextLayoutResult, edge: Edge, content: DrawScope.() -> Unit) {
    val lineTop = layout.getLineTop(edge.line)
    val lineBottom = layout.getLineBottom(edge.line)
    val clip = Path().apply {
        if (edge.line > 0) addRect(Rect(0f, 0f, size.width, lineTop))
        addRect(Rect(0f, lineTop, edge.x.coerceAtLeast(0f), lineBottom))
    }
    clipPath(clip) { content() }
    val chars = (layout.getLineEnd(edge.line) - layout.getLineStart(edge.line)).coerceAtLeast(1)
    val band = EDGE_CHARS.toFloat() * (layout.getLineRight(edge.line) - layout.getLineLeft(edge.line)) / chars
    if (band > 0f && edge.x > 0f) {
        drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black.copy(alpha = 0.5f), startX = edge.x - band, endX = edge.x),
            topLeft = Offset(edge.x - band, lineTop),
            size = Size(band, lineBottom - lineTop),
            blendMode = BlendMode.DstIn,
        )
    }
}

/** The eraser's smudge at 7 %, behind each erased line, only where the eraser has passed. */
private fun DrawScope.drawSmudge(pen: Pen, color: Color) {
    val alpha = 0.07f * pen.smudge
    if (alpha <= 0f || pen.erasedWidths.isEmpty()) return
    val front = if (pen.wiping) (size.width + 14.dp.toPx()) * pen.front else size.width
    clipRect(right = front) {
        pen.erasedWidths.forEachIndexed { slot, width ->
            val y = pen.slotTop(slot, this) + IdeaRowHeight.toPx() / 2
            val end = (width + (BulletWidth + BulletGap).toPx()).coerceIn(24.dp.toPx(), size.width - 4.dp.toPx())
            val band = Path().apply {
                moveTo(4.dp.toPx(), y)
                cubicTo(end * 0.3f, y - 3.dp.toPx(), end * 0.6f, y + 3.dp.toPx(), end, y - 1.dp.toPx())
            }
            // No blur below API 31: three soft strokes stand in for the board's blurred band.
            listOf(16.dp to 0.3f, 12.dp to 0.35f, 8.dp to 0.35f).forEach { (stroke, share) ->
                drawPath(band, color, alpha = alpha * share * 3, style = Stroke(stroke.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

/** The pencil's tip at [Pen.tip], at −52°, and its waiting dots. */
private fun DrawScope.drawTip(pen: Pen, point: Color, graphite: Color) {
    pen.dots.forEach { (at, alpha) -> if (alpha > 0f) drawCircle(graphite, radius = 1.2.dp.toPx(), center = at, alpha = alpha) }
    val alpha = pen.tipAlpha
    if (alpha <= 0f) return
    val unit = 1.2.dp.toPx()
    translate(pen.tip.x, pen.tip.y) {
        rotate(-52f, pivot = Offset.Zero) {
            scale(unit, unit, pivot = Offset.Zero) {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(5f, -1.7f); lineTo(5f, 1.7f); close() }, point, alpha)
                drawPath(Path().apply { moveTo(5f, -1.7f); lineTo(16f, -5f); lineTo(16f, 5f); lineTo(5f, 1.7f); close() }, Wood, alpha)
                drawRect(
                    Brush.horizontalGradient(0f to Body, 1f to Body.copy(alpha = 0f), startX = 16.4f, endX = 27f),
                    topLeft = Offset(16.4f, -5f),
                    size = Size(10.6f, 10f),
                    alpha = alpha,
                )
            }
        }
    }
}

/** The copy in flight: from the list line, 15 sp in graphite, to the cursor, 16 sp in ink. */
private fun DrawScope.drawFlight(flight: IdeaFlight, measurer: TextMeasurer, style: TextStyle, graphite: Color, ink: Color) {
    val p = flight.progress.value
    val layout = measurer.measure(flight.text, style, maxLines = 1, softWrap = false)
    val startScale = 15f / (style.fontSize.value.takeIf { it > 0f } ?: 16f)
    val s = startScale + (1f - startScale) * p
    // Start: the copy's baseline on the line's; end: its line box on the cursor's.
    val fromTop = flight.from.y + flight.fromBaseline - startScale * layout.firstBaseline
    val x = flight.from.x + (flight.to.left - flight.from.x) * p
    val y = fromTop + (flight.to.top - fromTop) * p
    translate(x, y) {
        scale(s, s, pivot = Offset.Zero) { drawText(layout, color = lerp(graphite, ink, p)) }
    }
}

/** What the pencil does next on a row: write [line], wait for it, or stop. */
internal sealed interface PencilStep {
    data class Write(val line: String) : PencilStep

    data object Wait : PencilStep

    data object Stop : PencilStep
}

/**
 * The pencil's next step on row [k] of a phase that erased the lines
 * [erased], with [lines] shown and [writing] true while ideas are on their
 * way. Once they stop, lines that begin with the erased ones are those old
 * lines back, not new ideas (the editor shows its stored lines again; the
 * conversation, the replies it wiped): nothing is written, and the phase
 * undoes its eraser instead ([undoesEraser]).
 */
internal fun pencilStep(k: Int, lines: List<String>, writing: Boolean, erased: List<String>): PencilStep = when {
    !writing && erased.isNotEmpty() && lines.take(erased.size) == erased -> PencilStep.Stop
    lines.size > k -> PencilStep.Write(lines[k])
    writing -> PencilStep.Wait
    else -> PencilStep.Stop
}

/**
 * Whether a phase that erased [erased] and then wrote [written] lines undoes
 * its eraser, verbatim "if (written < 5) showError(undoEraser = written ==
 * 0) // E3 only when nothing was written; P3 otherwise" (SPEC.md:348).
 */
internal fun undoesEraser(erased: List<String>, written: Int): Boolean = erased.isNotEmpty() && written == 0

/**
 * One writing phase (otras-ideas SPEC, section 1): the eraser if [erase], the
 * tip, then for each idea in turn the waiting taps until it arrives, its
 * writing and the arc to the next row; the tip goes when the ideas stop
 * ([writing] false and none left). With nothing written after an erase, the
 * old lines fade back as the tip goes (E2, E3); with some, they stay and the
 * empty rows keep the smudge (P3). At scale 0, cuts only (section 5).
 * Cancelled (a newer phase, or the list leaving), it still puts the pencil
 * down, unless a newer phase has taken it ([Pen.putDown]).
 */
internal suspend fun Pen.runPhase(erase: Boolean, density: Density, lines: () -> List<String>, writing: () -> Boolean) {
    val turn = takeUp()
    try {
        writePhase(turn, erase, density, lines, writing)
    } finally {
        putDown(turn)
    }
}

/** [runPhase]'s steps, for the phase numbered [turn]. */
private suspend fun Pen.writePhase(turn: Int, erase: Boolean, density: Density, lines: () -> List<String>, writing: () -> Boolean) {
    val scale = motionScale()
    val cuts = scale == 0f
    val erased = if (erase) rows.map { it.text } else emptyList()
    if (erase && rows.isNotEmpty()) {
        erasedWidths = rows.map { it.layout?.size?.width?.toFloat() ?: 0f }
        if (cuts) {
            smudge = 0f
        } else {
            front = 0f
            smudge = 1f
            wiping = true
            Animatable(0f).animateTo(1f, tween(300, easing = FastOutSlowInEasing)) { front = value }
            wiping = false
        }
        rows.clear()
    }
    if (!cuts) {
        tip = slotStart(0, density)
        Animatable(0f).animateTo(1f, tween(100, easing = Arrive)) { tipAlpha = value }
    }
    var k = 0
    while (k < IDEAS_PER_LIST) {
        val line = if (cuts) awaitLine(k, erased, lines, writing) else waitForLine(k, erased, density, scale, lines, writing)
        line ?: break
        val row = PenRow(line, whole = cuts)
        rows.add(row)
        if (!cuts) {
            writeLine(row, density, scale)
            // The tip holds while a chosen idea flies (D4).
            while (flight != null) withFrameMillis { }
        }
        k++
        if (!cuts && k < IDEAS_PER_LIST && (writing() || lines().size > k)) arcTo(k, density)
    }
    dots = emptyList()
    coroutineScope {
        if (!cuts && tipAlpha > 0f) launch { Animatable(tipAlpha).animateTo(0f, tween(150, easing = Leave)) { tipAlpha = value } }
        if (undoesEraser(erased, written = k)) restoreLines(lines(), cuts)
    }
    putDown(turn)
}

/** Nothing new came: the eraser is undone and the old [lines] come back with the smudge gone (E3). */
private suspend fun Pen.restoreLines(lines: List<String>, cuts: Boolean) {
    val back = lines.map { PenRow(it, whole = true).also { row -> row.alpha = if (cuts) 1f else 0f } }
    rows.addAll(back)
    if (!cuts) {
        val from = smudge
        coroutineScope {
            launch {
                Animatable(0f).animateTo(1f, tween(200, easing = FastOutSlowInEasing)) {
                    back.forEach { it.alpha = value }
                    smudge = from * (1f - value)
                }
            }
        }
    }
    smudge = 0f
    erasedWidths = emptyList()
}

/** At scale 0: waits until line [k] is there (it) or the ideas stopped (null); [pencilStep] decides. */
private suspend fun awaitLine(k: Int, erased: List<String>, lines: () -> List<String>, writing: () -> Boolean): String? {
    val step = snapshotFlow { pencilStep(k, lines(), writing(), erased) }.first { it != PencilStep.Wait }
    return (step as? PencilStep.Write)?.line
}

/** The tip taps and leaves its dots on slot [k] until line [k] arrives (it) or the ideas stop (null); [pencilStep] decides. */
private suspend fun Pen.waitForLine(
    k: Int,
    erased: List<String>,
    density: Density,
    scale: Float,
    lines: () -> List<String>,
    writing: () -> Boolean,
): String? {
    val start = withFrameMillis { it }
    while (true) {
        when (val step = pencilStep(k, lines(), writing(), erased)) {
            is PencilStep.Write -> {
                dots = emptyList()
                return step.line
            }
            PencilStep.Stop -> {
                dots = emptyList()
                return null
            }
            PencilStep.Wait -> Unit
        }
        val now = withFrameMillis { it }
        val pose = waitCycle(((now - start) / scale.toDouble()) % WAIT_PERIOD_MS)
        val origin = slotStart(k, density)
        with(density) {
            val baseline = origin.y + TIP_HOVER.dp.toPx()
            tip = Offset(origin.x + pose.dx.toFloat().dp.toPx(), baseline - pose.lift.toFloat().dp.toPx())
            dots = pose.dots.mapIndexed { i, alpha -> Offset(origin.x + (i * 5).dp.toPx(), baseline) to alpha.toFloat() }
        }
    }
}

/** Writes [row] at its rhythm, the tip leading the edge; a tap completes it at once. */
private suspend fun Pen.writeLine(row: PenRow, density: Density, scale: Float) {
    val total = row.rhythm.totalMs + row.rhythm.catchUpMs
    val start = withFrameMillis { it }
    while (!row.completed) {
        val ms = (withFrameMillis { it } - start) / scale.toDouble()
        if (ms >= total) break
        row.writtenMs = ms
        tipAtEdge(row, ms, density)?.let { tip = it }
    }
    row.writtenMs = null
}

/** The tip's point at [row]'s leading edge, in the rows' box; null before the row is laid out. */
private fun Pen.tipAtEdge(row: PenRow, ms: Double, density: Density): Offset? = with(density) {
    val layout = row.layout ?: return null
    val text = row.coordinates?.takeIf { it.isAttached } ?: return null
    val box = rowsBox?.takeIf { it.isAttached } ?: return null
    val origin = box.localPositionOf(text, Offset.Zero)
    val edge = edgeOf(row, layout, ms)
        ?: return Offset(
            // Still on the bullet, left of the text.
            origin.x - (BulletWidth + BulletGap).toPx() + BulletWidth.toPx() * row.rhythm.at(ms).progress.toFloat() + TipDx.toPx(),
            origin.y + layout.getLineBaseline(0),
        )
    val x = edge.x.coerceAtMost(layout.getLineRight(edge.line))
    Offset(origin.x + x + TipDx.toPx(), origin.y + layout.getLineBaseline(edge.line))
}

/** The arc from where the tip is to the start of slot [to]: 140 ms, lifted 8 dp at its middle. */
private suspend fun Pen.arcTo(to: Int, density: Density) {
    val start = tip
    val end = slotStart(to, density)
    val lift = with(density) { 8.dp.toPx() }
    Animatable(0f).animateTo(1f, tween(140, easing = LinearOutSlowInEasing)) {
        val u = value
        tip = Offset(start.x + (end.x - start.x) * u, start.y + (end.y - start.y) * u - lift * sin(PI * u).toFloat())
    }
}
