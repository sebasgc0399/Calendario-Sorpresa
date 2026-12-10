package com.calendariosorpresas.app.calendar

/**
 * The calendar page's day fill readings, kept for as long as the app process lives (L69, FAIL 3;
 * F1 across recreation). A page composed again after a configuration change starts from them
 * ([Screen.first]), so a switch to a source read before shows its states at once and reads them
 * again behind them, instead of the neutral look. Kept per signed-in user and [FillSource].
 *
 * Only complete readings (the parent's rule): a reading only partly read forgets its source's,
 * so a recreated page keeps the neutral look there, while a living page shows its reading in
 * progress ([ShownFills]); the count of «Por llenar» still waits for a complete reading. Gone
 * with the process, and [clear]ed on sign-out: keying by user does not free the old user's
 * readings.
 */
internal class FillCache {
    private val readings = HashMap<Pair<String, FillSource>, DayFillReading>()

    /** How many sign-outs cleared the cache, so a page opened before one keeps nothing after it. */
    private var signOuts = 0

    /** The cache as a page of [uid]'s, opened now, uses it: the readings kept so far, then its own. */
    @Synchronized
    fun screen(uid: String): Screen {
        val kept = readings.filterKeys { (owner, _) -> owner == uid }.mapKeys { (key, _) -> key.second }
        return Screen(uid, signOuts, ShownFills(kept))
    }

    /** Forgets every user's readings, on sign-out; a page opened before it keeps none after it. */
    @Synchronized
    fun clear() {
        readings.clear()
        signOuts++
    }

    @Synchronized
    private fun put(uid: String, openedAt: Int, source: FillSource, reading: DayFillReading) {
        if (openedAt != signOuts) return
        if (reading.complete) readings[uid to source] = reading else readings.remove(uid to source)
    }

    /** One page's use of the cache, for [uid]: the readings it starts from, and each new one it keeps. */
    inner class Screen internal constructor(
        private val uid: String,
        private val openedAt: Int,
        /** The complete readings kept when the page opened: its fills before its own first reading. */
        val first: ShownFills,
    ) {
        /** Keeps [reading] as [source]'s last if it is complete; otherwise forgets [source]'s. */
        fun keep(source: FillSource, reading: DayFillReading) = put(uid, openedAt, source, reading)
    }

    companion object {
        /** This app process's cache: what the calendar page keeps, and what signing out clears. */
        val process = FillCache()
    }
}
