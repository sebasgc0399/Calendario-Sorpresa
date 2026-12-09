package com.calendariosorpresas.app.ui.almanac

import android.content.Context
import android.content.SharedPreferences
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

    companion object {
        fun of(context: Context) = PencilSeen(context.getSharedPreferences("pencil_seen", Context.MODE_PRIVATE))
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
