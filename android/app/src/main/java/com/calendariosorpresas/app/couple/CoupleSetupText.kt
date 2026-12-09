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

/** The title while the partner has not joined (board Entrar-Espera). */
internal fun waitingTitle(invitedEmail: String): String = "Invitaste a $invitedEmail."

/** The line under [waitingTitle]: what happens when the partner accepts. */
internal const val WAITING_NEXT =
    "Cuando entre en la app con esa cuenta de Google y acepte, se crearán los calendarios de los dos."

/** The title of an invitation received (board Entrar-Invitacion). */
internal fun invitationTitle(inviterEmail: String): String = "$inviterEmail te invitó a armar calendarios juntos."

/**
 * The two birthday pages over the waiting and invitation screens: the
 * inviter's first, then the other one. A couple saved without the inviter's
 * birthday, or with one that is not among [birthdays], keeps their order.
 */
internal fun pairingPages(inviterBirthday: MonthDay?, birthdays: List<MonthDay>): List<MonthDay> =
    if (inviterBirthday == null || inviterBirthday !in birthdays) {
        birthdays
    } else {
        listOf(inviterBirthday) + birthdays.filter { it != inviterBirthday }
    }
