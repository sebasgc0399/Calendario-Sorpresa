package com.calendariosorpresas.app.couple

import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")

private val birthdayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)

private val monthFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

/** A birthday under its page in the choice: "7 de abril". */
internal fun birthdayLabel(day: MonthDay): String = birthdayFormat.format(day)

/** A page's month, in capitals as the boards print it: "ABRIL". */
internal fun pageMonth(day: MonthDay): String = monthFormat.format(day).uppercase(spanish)

/**
 * The title of an invitation received (board Entrar-Invitacion, P4): answer
 * 80 A's «{Nombre} te invitó a armar calendarios juntos.», with the invite's
 * [StoredInvite.inviterName].
 */
internal fun invitationTitle(inviterName: String): String = "$inviterName te invitó a armar calendarios juntos."

/**
 * The two birthday pages over the waiting and invitation screens, as [couple]
 * stores them (U2.2): the inviter's first, then their partner's. A page is
 * null while its birthday is unknown, as the partner's is until they join.
 * Both may be the same day.
 */
internal fun pairingPages(couple: Couple): List<MonthDay?> {
    val partner = couple.memberUids.firstOrNull { it != couple.createdBy }
    return listOf(couple.dates.birthdays[couple.createdBy], partner?.let { couple.dates.birthdays[it] })
}
