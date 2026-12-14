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
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * The calendars [uid] builds for their partner in [couple] (see
 * [plannedCalendars]), each under its id ([calendarId]), from the couple's
 * stored birthdays and anniversaries, less the months [building] already
 * holds a calendar for, under any id: one calendar per builder per month,
 * whatever its occasion (S3: the existence check is builder + month). Empty
 * while the couple has no partner.
 */
internal fun plansToCreate(
    uid: String,
    couple: Couple,
    building: List<Calendar>,
    today: LocalDate,
): List<Pair<String, PlannedCalendar>> {
    val partnerUid = couple.partnerOf(uid) ?: return emptyList()
    return plannedCalendars(
        ownBirthday = couple.dates.birthdays[uid],
        partnerBirthday = couple.dates.birthdays[partnerUid],
        anniversaries = couple.dates.anniversaries,
        today = today,
        partnerPersonalDays = couple.dates.personalDays[partnerUid].orEmpty(),
    )
        .filter { plan -> building.none { it.month() == YearMonth.from(plan.date) } }
        .map { plan -> calendarId(YearMonth.from(plan.date), uid) to plan }
}

/**
 * Creates the calendars [uid] builds for their partner in [couple] that do not
 * exist yet ([plansToCreate]), each with all its day documents, and returns
 * them. [building] must be the server's complete list of the calendars [uid]
 * builds: it alone decides which months exist, because the rules deny a get on
 * a calendar that does not exist yet (its read rule needs the stored
 * memberUids). A calendar keeps its target date when a birthday or an
 * anniversary changes later (U2.5, U2.6).
 *
 * A new calendar takes [zone], the builder's zone at creation; its target date
 * and each day's `unlockAt` are local midnights there. The rules accept it only
 * when the recipient is the builder's partner in [couple].
 *
 * One month that fails does not stop the others: every planned calendar is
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
    val plans = plansToCreate(uid, couple, building, now.atZone(zone).toLocalDate())
    val created = mutableListOf<Calendar>()
    var failure: FirebaseFirestoreException? = null
    for ((id, plan) in plans) {
        try {
            created += createCalendar(id, uid, partnerUid, couple.id, plan, zone)
        } catch (e: FirebaseFirestoreException) {
            val first = failure
            if (first == null) failure = e else first.addSuppressed(e)
        }
    }
    failure?.let { throw it }
    return created
}

private suspend fun createCalendar(
    id: String,
    uid: String,
    partnerUid: String,
    coupleId: String,
    plan: PlannedCalendar,
    zone: ZoneId,
): Calendar {
    val calendar = Calendar(
        id = id,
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
