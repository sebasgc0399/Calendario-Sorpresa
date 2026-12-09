package com.calendariosorpresas.app.surprises

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// A voucher's expiry ("Tiene fecha de vencimiento, depende del creador", 35)
// and a challenge's deadline ("El plazo lo pone el creador", 51). The builder
// picks a date; the surprise stores the moment it ends, so the date picked is
// the last valid one. Pure logic, unit-tested.

/** The Firestore field of a type's deadline: `expiresAt` for a voucher, `dueAt` for a challenge. */
val SurpriseType.deadlineField: String?
    get() = when (this) {
        SurpriseType.VOUCHER -> "expiresAt"
        SurpriseType.CHALLENGE -> "dueAt"
        else -> null
    }

/** The moment a deadline whose last day is [lastDay] ends: the start of the next day in [zone]. */
fun deadlineFor(lastDay: LocalDate, zone: ZoneId): Instant = lastDay.plusDays(1).atStartOfDay(zone).toInstant()

/** The last day [deadline] still holds in [zone]: the date the builder picked. */
fun lastDayOf(deadline: Instant, zone: ZoneId): LocalDate = deadline.minusMillis(1).atZone(zone).toLocalDate()

/** Whether [deadline] has passed at [now]; never for a surprise without one. */
fun hasPassed(deadline: Instant?, now: Instant): Boolean = deadline != null && !now.isBefore(deadline)

/** Whether a proof sent at [sentAt] came after [deadline]. */
fun isLate(sentAt: Instant?, deadline: Instant?): Boolean =
    sentAt != null && deadline != null && !sentAt.isBefore(deadline)
