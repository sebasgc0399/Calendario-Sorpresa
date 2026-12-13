package com.calendariosorpresas.app.couple

import android.content.Context
import android.content.SharedPreferences

// P5's clock, its one landing and its seen flag (emparejar SPEC: J1-J7 and
// P5-A1 to A3), as data, so the timeline is checked without Compose.
// PairingTogether.kt plays it. All times are in ms from t0, the moment the
// paired state reaches the screen.

/** How P5 opens on this phone (P5-A3); both phones then show the same scene. */
internal enum class TogetherArrival {
    /** The inviter, on P2 when the partner joins: the waiting copy leaves (J1) as the fill starts. */
    INVITER,

    /** The joiner, from P4 after «Unirme»: a fade-through in, and t0 once P5 is at rest; no J1. */
    JOINER,
}

/** The emparejar SPEC's timeline, J1-J7. */
internal object TogetherTiming {
    /** J1: the waiting copy's fade out (ACC), inviter only. */
    const val WAITING_OUT_MS = 90

    /** J2: the joiner's sheet turns from the dashed outline to paper, 0.85 to 1 opaque (STD). */
    const val PAPER_MS = 300

    /** J3: the number and its caps take their ink after [INK_DELAY_MS], over [INK_MS] (STD). */
    const val INK_DELAY_MS = 100
    const val INK_MS = 200

    /** J4: the landing, where J2 and J3 end: CONFIRM, and T9's chime. */
    const val LANDING_MS = 300L

    /** J5: «¡Ya están juntos!» comes in from the landing (DEC). */
    const val WORDS_IN_MS = 210

    /** J6: from the landing to J7. Reading time, a `delay()`, so «Quitar animaciones» keeps it. */
    const val HOLD_MS = 1700L

    /** The fade-through's out (ACC): J7's, and P4's on the joiner's way in. */
    const val OUT_MS = 90

    /** The fade-through's in (DEC), from [OUT_MS]: the calendar's at J7, and P5's on the joiner's phone. */
    const val IN_MS = 210
}

/** J4, when the sheet is full and CONFIRM fires: at t0 itself with «Quitar animaciones», where everything cuts. */
internal fun landsAtMs(animate: Boolean): Long = if (animate) TogetherTiming.LANDING_MS else 0L

/** When J5's words are fully in. */
internal fun wordsInAtMs(animate: Boolean): Long =
    landsAtMs(animate) + if (animate) TogetherTiming.WORDS_IN_MS.toLong() else 0L

/** J7, when P5 leaves for the calendar: [TogetherTiming.HOLD_MS] after the landing, so t0 + 2000, or + 1700 when cut. */
internal fun leavesAtMs(animate: Boolean): Long = landsAtMs(animate) + TogetherTiming.HOLD_MS

/** J1 runs on the inviter's phone only: the joiner's phone has no waiting copy. */
internal fun waitingCopyLeaves(arrival: TogetherArrival): Boolean = arrival == TogetherArrival.INVITER

/** How long before t0 P5 takes to come in: the joiner's fade-through from P4; nothing for the inviter. */
internal fun arrivalMs(arrival: TogetherArrival, animate: Boolean): Long =
    if (arrival == TogetherArrival.JOINER && animate) (TogetherTiming.OUT_MS + TogetherTiming.IN_MS).toLong() else 0L

/**
 * P5's one landing (J4): [land] runs [onLanding] (CONFIRM, and T9's pairing
 * chime) once, and never after a back skipped it (P5-A1: "pressing back that
 * fast means skip").
 */
internal class TogetherLanding(private val onLanding: () -> Unit) {
    var landed = false
        private set

    private var skipped = false

    /** J4: fires [onLanding], unless it already fired or a back came first. */
    fun land() {
        if (landed || skipped) return
        landed = true
        onLanding()
    }

    /**
     * A back (P5-A1). Before the landing it skips it for good, and returns
     * true: the fill then cuts to its end, with no CONFIRM. In the hold it
     * returns false. Either way J7 starts at once.
     */
    fun back(): Boolean {
        if (landed) return false
        skipped = true
        return true
    }
}

/**
 * What this phone remembers of P5 (P5-A2), per couple, as the ritual's
 * flags do: whether it was seen, set at t0, so it plays once even across a
 * process death; and whether this phone waited on the couple on P2, so a
 * cold start after the partner joined plays it there, and a couple paired
 * before this build never does.
 */
internal class PairedMoments(private val preferences: SharedPreferences) {

    private fun seenKey(coupleId: String) = "seen_$coupleId"

    private fun awaitedKey(coupleId: String) = "awaited_$coupleId"

    /** Whether P5 may play for [coupleId]: only while its flag is unset. */
    fun plays(coupleId: String): Boolean = !preferences.getBoolean(seenKey(coupleId), false)

    /** t0 for [coupleId]: P5 never plays again for it. */
    fun markSeen(coupleId: String) {
        preferences.edit().putBoolean(seenKey(coupleId), true).apply()
    }

    /** This phone showed P2 for [coupleId], waiting on the partner. */
    fun markAwaited(coupleId: String) {
        if (!preferences.getBoolean(awaitedKey(coupleId), false)) {
            preferences.edit().putBoolean(awaitedKey(coupleId), true).apply()
        }
    }

    /** Whether a start that finds [coupleId] complete plays P5: the partner joined while this phone waited. */
    fun playsOnStart(coupleId: String): Boolean = preferences.getBoolean(awaitedKey(coupleId), false) && plays(coupleId)

    companion object {
        fun of(context: Context) = PairedMoments(context.getSharedPreferences("paired_moment", Context.MODE_PRIVATE))
    }
}

/**
 * Whether the calendar keeps the pairing screen up for P5 (P5-A2), even once
 * the couple's calendars show: while P5 is [due] on this start
 * ([PairedMoments.playsOnStart]) or [held] from its t0 on, until it is
 * [released], at its end ([CoupleSetup]'s onPaired) or when the pairing
 * screen can't load.
 */
internal fun holdsPairingScreen(due: Boolean, held: Boolean, released: Boolean): Boolean =
    !released && (due || held)
