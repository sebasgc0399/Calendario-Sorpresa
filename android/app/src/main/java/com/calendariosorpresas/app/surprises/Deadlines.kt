package com.calendariosorpresas.app.surprises

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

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

/**
 * The end of a day's month (answer 61: the month closes everything): the local
 * midnight after the month's last day, from the day's [unlockAt], itself a local
 * midnight. The same instant as `monthEndOf` in `firestore.rules` and
 * `storage.rules`: twelve hours later is the same date in UTC for any zone within
 * ±12 h, so the days left in the month are counted in UTC.
 */
fun monthEndOf(unlockAt: Instant): Instant {
    val date = unlockAt.plus(Duration.ofHours(12)).atZone(ZoneOffset.UTC).toLocalDate()
    return unlockAt.plus(Duration.ofDays((date.lengthOfMonth() - date.dayOfMonth + 1).toLong()))
}

/**
 * Whether the recipient can still send a challenge's proof at [now]: before its
 * deadline [dueAt] (answer 51: after it, the proof is no longer accepted) and
 * before the month of its day ([unlockAt]) ends (answer 61). The phone's clock
 * only hides the buttons; `storage.rules` decide on the server clock.
 */
fun canSendProof(unlockAt: Instant, dueAt: Instant?, now: Instant): Boolean =
    !hasPassed(dueAt, now) && now.isBefore(monthEndOf(unlockAt))

/**
 * Whether the builder can still redeem a voucher at [now]: before it expires
 * ([expiresAt]) and before the month of its day ([unlockAt]) ends (answer 61).
 * The phone's clock only hides the button; `firestore.rules` decide.
 */
fun canRedeem(unlockAt: Instant, expiresAt: Instant?, now: Instant): Boolean =
    !hasPassed(expiresAt, now) && now.isBefore(monthEndOf(unlockAt))
