package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDate

/**
 * The pencil marks each person has already seen drawn, on this device ("guardado
 * en el dispositivo por persona", x-lapiz). A mark draws itself only while it
 * is news, the first time for the person seeing it; after that it stays still.
 * A screen reads one [snapshot] when its data first arrives and decides from
 * it, so writing "seen" as a mark starts drawing never stops it.
 */
class PencilSeen(private val preferences: SharedPreferences) {

    private fun key(person: String) = "pencil_seen_$person"

    /** The marks [person] has seen, as they are now; later writes do not change it. */
    fun snapshot(person: String): Set<String> = preferences.getStringSet(key(person), null)?.toSet().orEmpty()

    /** Records that [person] saw [markId] drawn. */
    fun markSeen(person: String, markId: String) {
        val seen = snapshot(person)
        if (markId in seen) return
        // A new set: Android forbids changing the one getStringSet hands out.
        preferences.edit().putStringSet(key(person), seen + markId).apply()
    }

    /** Forgets [person]'s marks that [keep] rejects, for example the X erased after «Ya me pagó». */
    fun prune(person: String, keep: (String) -> Boolean) {
        val seen = snapshot(person)
        val kept = seen.filter(keep).toSet()
        if (kept.size != seen.size) preferences.edit().putStringSet(key(person), kept).apply()
    }

    private fun debtKey(person: String) = "pencil_seen_debt_$person"

    /**
     * Keeps [person]'s debt card X only while they are on the [card] ([keepsSeenMark]: those erased
     * after «Ya me pagó» go), and records that every debt X still stored is of the debt opened at
     * [debt]; null when the person owes nothing or the debt's opening is unknown.
     */
    fun keepDebtCard(person: String, card: Set<String>, debt: Instant?) {
        val kept = snapshot(person).filter { keepsSeenMark(it, card) }.toSet()
        val edit = preferences.edit().putStringSet(key(person), kept)
        if (debt == null) edit.remove(debtKey(person)) else edit.putString(debtKey(person), debt.toString())
        edit.apply()
    }

    /**
     * The debt whose card [person]'s stored debt X were last kept to ([keepDebtCard]): only then are
     * they provably that debt's. Null when unknown.
     */
    fun debtOfSeenX(person: String): Instant? =
        preferences.getString(debtKey(person), null)?.let { runCatching { Instant.parse(it) }.getOrNull() }

    companion object {
        fun of(context: Context) = PencilSeen(context.getSharedPreferences("pencil_seen", Context.MODE_PRIVATE))
    }
}

/**
 * Keeps [person]'s seen debt X to the debt card a page shows ([PencilSeen.keepDebtCard]), from its
 * motion's t = 0: each card the page comes to know, once. A card whose dates come after the motion
 * started (a slow load, or a month that failed and then loaded) is recorded too, so the next opening
 * shows its X seen whole from the first frame (T4b2's recheck); and a debt paid or opened while the
 * page is open is kept to its new card.
 */
class DebtCardKeeper(private val seen: PencilSeen, private val person: String) {
    private var kept: Pair<Set<String>, Instant?>? = null

    /** The debt card the page knows now ([card]: null while unknown), of the debt opened at [debt]. */
    fun keep(card: Set<String>?, debt: Instant?) {
        if (card == null || (card to debt) == kept) return
        seen.keepDebtCard(person, card, debt)
        kept = card to debt
    }
}

/**
 * Whether a seen mark stays when the calendar loads (x-lapiz: "Prune ids whose
 * X no longer exist (erased after «Ya me pagó»)"): an X of the debt card stays
 * only while it is on the card, the [debtCard]'s ids (empty when the person
 * owes nothing; null while the card is not known, which keeps everything).
 * The grid's X never go away, and the account boxes' are not the card's.
 */
fun keepsSeenMark(id: String, debtCard: Set<String>?): Boolean =
    debtCard == null || !MarkIds.isDebt(id) || id in debtCard

/** The pencil marks' ids (x-lapiz, "Conventions"): each surface is its own mark. */
object MarkIds {
    /** An empty day's X in a calendar's grid. */
    fun grid(calendarId: String, date: LocalDate) = "cuadricula/$calendarId/$date"

    /** An X on the debt card, by the day it was earned. */
    fun debt(date: LocalDate) = "deuda/$date"

    /** Whether [id] is an X of the debt card. */
    fun isDebt(id: String) = id.startsWith("deuda/")

    /** An X in [who]'s account box, by the day it was earned. */
    fun box(who: String, date: LocalDate) = "casilla/$who/$date"
}
