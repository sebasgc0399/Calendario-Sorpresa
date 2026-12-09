package com.calendariosorpresas.app.surprises.ideas

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/*
 * The pencil's hand in «Otras ideas» (otras-ideas SPEC, section 1, "The
 * rhythm" and "The waiting taps"), ported from the storyboard's anim.js as it
 * is: FNV-1a and mulberry32 on UTF-16 code units with Kotlin's wrapping Int.
 * Pure, so the JVM tests check them against the SPEC's table.
 */

/** Characters per second at f = 1. */
private const val CPS = 40.0

/** Each word's speed is 40 car/s × f, f in [0.9, 1.1]. */
private const val JITTER = 0.1

/** A line never takes longer than this; a longer one speeds every segment up by the same factor. */
private const val CAP_MS = 1100.0

/** The bullet takes two characters' time at f = 1. */
private const val BULLET_CHARS = 2.0

/** The leading edge's gradient: about 2.5 characters. */
const val EDGE_CHARS = 2.5

/** FNV-1a 32 over [text]'s UTF-16 code units. */
fun fnv1a(text: String): Int {
    var h = 0x811c9dc5.toInt()
    for (c in text) h = (h xor c.code) * 0x01000193
    return h
}

/** The mulberry32 generator seeded with [seed]: each call gives the next number in [0, 1). */
fun mulberry32(seed: Int): () -> Double {
    var a = seed
    return {
        a += 0x6D2B79F5
        var t = a
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
    }
}

/** One word of a line, [from] to [to] (its trailing space included), written from [t0] to [t1] ms at speed factor [f]. */
data class WordPace(val from: Int, val to: Int, val f: Double, val t0: Double, val t1: Double)

/** Where the writing is: in word [word] (-1 for the bullet), [progress] of the way through it. */
data class RhythmPoint(val word: Int, val progress: Double)

/**
 * How one line writes itself: the bullet for [bulletMs], then each word at its
 * own speed. [naturalMs] is the time at those speeds; [totalMs] the time the
 * line takes, capped at 1.1 s. [catchUpMs] is how long the leading edge's
 * gradient takes to clear the last letter, at the last word's speed.
 */
class LineRhythm(
    val bulletMs: Double,
    val words: List<WordPace>,
    val naturalMs: Double,
    val totalMs: Double,
    val catchUpMs: Double,
) {
    /** The point of the writing [ms] into the line; past its end, the end of the last word. */
    fun at(ms: Double): RhythmPoint {
        if (ms < bulletMs) return RhythmPoint(-1, (ms / bulletMs).coerceIn(0.0, 1.0))
        val index = words.indexOfFirst { ms < it.t1 }
        if (index < 0) return RhythmPoint(if (words.isEmpty()) -1 else words.lastIndex, 1.0)
        val word = words[index]
        return RhythmPoint(index, ((ms - word.t0) / (word.t1 - word.t0)).coerceIn(0.0, 1.0))
    }
}

/** [text]'s rhythm: words split after their trailing spaces, each word's f from the text's own seed. */
fun lineRhythm(text: String): LineRhythm {
    val spans = mutableListOf<Pair<Int, Int>>()
    var i = 0
    while (i < text.length) {
        var j = i
        while (j < text.length && text[j] != ' ') j++
        while (j < text.length && text[j] == ' ') j++
        spans += i to j
        i = j
    }
    val rnd = mulberry32(fnv1a(text))
    val factors = spans.map { 1 + JITTER * (2 * rnd() - 1) }
    fun naturalOf(chars: Int, f: Double) = chars / (CPS * f) * 1000
    val bulletNatural = BULLET_CHARS / CPS * 1000
    val natural = bulletNatural + spans.indices.sumOf { naturalOf(spans[it].second - spans[it].first, factors[it]) }
    val k = if (natural > CAP_MS) CAP_MS / natural else 1.0
    var t = bulletNatural * k
    val words = spans.mapIndexed { index, (from, to) ->
        val duration = naturalOf(to - from, factors[index]) * k
        WordPace(from, to, factors[index], t, t + duration).also { t += duration }
    }
    val lastCps = (CPS * (factors.lastOrNull() ?: 1.0)) / k
    return LineRhythm(bulletNatural * k, words, natural, t, EDGE_CHARS / lastCps * 1000)
}

/** The tip's waiting pose: [dx] right of the row's start, [lift] above the baseline, and its three dots' alpha. */
data class WaitPose(val dx: Double, val lift: Double, val dots: List<Double>)

/** One waiting cycle, in ms: three taps, then the dots fade and the tip slides back. */
const val WAIT_PERIOD_MS = 720.0

/** The tip hovers this far above the baseline when it is not touching the paper (dp). */
const val TIP_HOVER = 1.6

private const val TAP_FIRST = 80.0
private const val TAP_EVERY = 160.0
private const val TAP_TOUCH = 40.0
private const val TAP_DX = 5.0
private const val DOTS_FADE_AT = 560.0
private const val DOTS_FADE = 150.0

/** Smoothstep on [u] clamped to [0, 1]. */
fun smooth(u: Double): Double {
    val x = u.coerceIn(0.0, 1.0)
    return x * x * (3 - 2 * x)
}

/**
 * The pose [v] ms into a waiting cycle ("The waiting cycle (4b)"): the tip
 * touches the paper at +80, +240 and +400, leaving a dot each, moves 5 dp
 * between taps, and from +560 the dots fade over 150 ms while it slides back.
 */
fun waitCycle(v: Double): WaitPose {
    val taps = listOf(TAP_FIRST, TAP_FIRST + TAP_EVERY, TAP_FIRST + 2 * TAP_EVERY)
    val between = TAP_EVERY - 2 * TAP_TOUCH
    val step = when {
        v < taps[0] + TAP_TOUCH -> 0.0
        v < taps[1] - TAP_TOUCH -> smooth((v - taps[0] - TAP_TOUCH) / between)
        v < taps[1] + TAP_TOUCH -> 1.0
        v < taps[2] - TAP_TOUCH -> 1 + smooth((v - taps[1] - TAP_TOUCH) / between)
        v < DOTS_FADE_AT -> 2.0
        else -> 2 * (1 - smooth((v - DOTS_FADE_AT) / DOTS_FADE))
    }
    val touch = taps.maxOf { tap ->
        val d = abs(v - tap)
        if (d < TAP_TOUCH) 0.5 + 0.5 * cos(PI * d / TAP_TOUCH) else 0.0
    }
    val fade = if (v < DOTS_FADE_AT) 1.0 else maxOf(0.0, 1 - (v - DOTS_FADE_AT) / DOTS_FADE)
    return WaitPose(step * TAP_DX, TIP_HOVER * (1 - touch), taps.map { if (v >= it) fade else 0.0 })
}
