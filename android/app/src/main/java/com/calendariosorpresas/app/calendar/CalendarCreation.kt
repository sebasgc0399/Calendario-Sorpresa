package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.couple.Couple
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId

/**
 * The partner's birthday: the creator of the couple picked theirs, and the one
 * who joined has the other one. Null when the couple has no birthday stored.
 */
fun partnerBirthday(couple: Couple, partnerUid: String): MonthDay? {
    val inviter = couple.inviterBirthday ?: return null
    return if (partnerUid == couple.createdBy) inviter else otherBirthday(inviter)
}

/**
 * Creates the calendars [uid] builds for their partner in [couple] that do not
 * exist yet (see [plannedCalendars]), each with all its day documents, and
 * returns them. A planned calendar already exists when [building] holds one for
 * the same occasion and month, whatever its id.
 *
 * A new calendar takes [zone], the builder's zone at creation; its target date
 * and each day's `unlockAt` are local midnights there. The rules accept it only
 * when the recipient is the builder's partner in [couple].
 *
 * One occasion that fails does not stop the others: every planned calendar is
 * tried, and only then the first failure is thrown, with the later ones
 * attached as suppressed exceptions.
 *
 * Throws [FirebaseFirestoreException] when Firestore fails or the rules reject
 * a write.
 */
suspend fun createMissingCalendars(
    uid: String,
    couple: Couple,
    building: List<Calendar>,
    now: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): List<Calendar> {
    val partnerUid = couple.partnerOf(uid) ?: return emptyList()
    val plans = plannedCalendars(partnerBirthday(couple, partnerUid), now.atZone(zone).toLocalDate())
        .filter { plan ->
            building.none { it.occasion == plan.occasion.id && it.month() == YearMonth.from(plan.date) }
        }
    val created = mutableListOf<Calendar>()
    var failure: FirebaseFirestoreException? = null
    for (plan in plans) {
        try {
            created += createCalendar(uid, partnerUid, couple.id, plan, zone)
        } catch (e: FirebaseFirestoreException) {
            val first = failure
            if (first == null) failure = e else first.addSuppressed(e)
        }
    }
    failure?.let { throw it }
    return created
}

private suspend fun createCalendar(
    uid: String,
    partnerUid: String,
    coupleId: String,
    plan: PlannedCalendar,
    zone: ZoneId,
): Calendar {
    val calendar = Calendar(
        id = "${plan.occasion.id}-${plan.date.year}-$uid",
        title = "${plan.occasion.title} ${plan.date.year}",
        occasion = plan.occasion.id,
        builderUid = uid,
        recipientUid = partnerUid,
        targetDate = opensAt(plan.date, zone),
        timeZone = zone,
        palette = null,
    )
    // The calendar goes first: the rules for its days read it. Merging keeps a
    // palette the builder may have picked if this ever runs twice.
    FirebaseFirestore.getInstance().collection("calendars").document(calendar.id).set(
        mapOf(
            "occasion" to calendar.occasion,
            "title" to calendar.title,
            "targetDate" to Timestamp(calendar.targetDate),
            "timeZone" to zone.id,
            "builderUid" to uid,
            "recipientUid" to partnerUid,
            "memberUids" to listOf(uid, partnerUid),
            "coupleId" to coupleId,
            "createdAt" to FieldValue.serverTimestamp(),
        ),
        SetOptions.merge(),
    ).await()
    writeDays(calendar.id, monthOpenings(calendar.month(), zone).map { (date, opens) -> date.dayOfMonth to opens })
    return calendar
}

/**
 * Writes the day documents of [calendarId]: each day number with the moment it
 * opens. Only the builder may write them.
 *
 * Throws [com.google.firebase.firestore.FirebaseFirestoreException] when
 * Firestore fails or the rules reject a write.
 */
suspend fun writeDays(calendarId: String, days: List<Pair<Int, Instant>>) {
    val daysRef = FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId).collection("days")
    coroutineScope {
        days.map { (number, opens) ->
            async {
                daysRef.document(dayId(number))
                    .set(mapOf("number" to number, "unlockAt" to Timestamp(opens)), SetOptions.merge())
                    .await()
            }
        }.awaitAll()
    }
}
