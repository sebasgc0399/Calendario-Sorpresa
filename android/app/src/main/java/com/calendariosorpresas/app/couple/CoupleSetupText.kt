package com.calendariosorpresas.app.couple

import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")

private val birthdayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)

private val monthFormat = DateTimeFormatter.ofPattern("MMMM", spanish)

// The pairing screens' texts (U3.4): answers 78-81 A (S7), word for word.

/** P1's title. */
internal const val START_TITLE = "Para empezar"

/** P1's and P4's question line over the picker (80 A). */
internal const val BIRTHDAY_QUESTION = "¿Cuál es tu cumpleaños?"

/** P1's button (engram 7817: the existing label). */
internal const val INVITE = "Invitar"

/** P2's title (78 A). */
internal const val INVITATION_TITLE = "Tu invitación"

/** P2's line under its title (78 A). */
internal const val INVITATION_LINE = "Compártela con tu pareja o muéstrale el código."

/** P2's share button: the Android sharesheet with [inviteShareMessage] (78 A). */
internal const val SHARE_LINK = "Compartir enlace"

/** P2's copy button (78 A). */
internal const val COPY_CODE = "Copiar código"

/** P2's status line while the code works (78 A). */
internal const val WAITING_STATUS = "Esperando a tu pareja…"

/** P2's button for a new code, which cancels the old one (78 A, U3.1). */
internal const val NEW_INVITATION = "Crear otra invitación"

/** The unpaired home's secondary button to P3, and the login screen's line when a link brought a code (79 A). */
internal const val HAVE_INVITATION = "Tengo una invitación"

/** P3's title and its field's name (79 A). */
internal const val TYPE_THE_CODE = "Escribe el código"

/** P3: a code that is not one, was used or revoked, or expired (79 A; the contract's call sequence 4). */
internal const val CODE_UNUSABLE = "Ese código no sirve. Pídele a tu pareja uno nuevo."

/** P3 and P4: the user's own code (79 A, U3.3). */
internal const val CODE_IS_YOURS = "Esa invitación es tuya. Compártela con tu pareja."

/** P4's button (80 A). */
internal const val JOIN = "Unirme"

/** P5, on both phones (81 A). */
internal const val TOGETHER = "¡Ya están juntos!"

/** Beside a failure, to try again (boards Entrar-*). */
internal const val RETRY = "Reintentar"

// The screens' existing texts, kept (boards Entrar-Invitar and Entrar-Invitacion).

/** Read out while P2's sheet is a skeleton: the board's busy label for «Invitar». */
internal const val INVITING = "Invitando…"

/** A write of the invitation failed (board Entrar-Invitar). */
internal const val INVITE_FAILED = "No se pudo enviar la invitación. Inténtalo de nuevo."

/** «Unirme» failed (board Entrar-Invitacion). */
internal const val JOIN_FAILED = "No se pudo aceptar la invitación. Inténtalo de nuevo."

/** Loading the user's couple failed. */
internal const val STATUS_FAILED = "No se pudo comprobar si ya tienes pareja."

/** Paired, but creating the calendars failed. */
internal const val CALENDARS_FAILED = "Ya están unidos, pero no se pudieron crear los calendarios."

/** Closes a notice (the app's dialogs and pages). */
internal const val DONE = "Listo"

// Lines no answer covers yet: placeholders, reported to the parent. Change
// them here once there is approved copy.

/** PLACEHOLDER, no approved copy: P2's status line when its code no longer works (expired, revoked or used). */
internal const val EXPIRED_INVITATION_PLACEHOLDER = "Este código ya no sirve."

/** PLACEHOLDER, no approved copy: the user is already in a couple of two (P3, P4, and a link opened once paired). */
internal const val ALREADY_PAIRED_PLACEHOLDER = "Ya tienes pareja."

/** PLACEHOLDER, no approved copy: P3 could not read the code's invitation (offline), with «Reintentar». */
internal const val CODE_CHECK_FAILED_PLACEHOLDER = "No se pudo comprobar el código."

/**
 * What «Compartir enlace» sends: answer 78 B's message, with [code]'s link and
 * the code as shown, so it still works where the link does not open the app.
 */
internal fun inviteShareMessage(code: String): String =
    "¿Armamos calendarios de sorpresas? Únete aquí: ${inviteLink(code)} (código ${displayCode(code)})"

/** What «Copiar código» puts on the clipboard: [code] as P2 shows it; P3 ignores the separator. */
internal fun copiedCode(code: String): String = displayCode(code)

/** P2's status line in [state]: the waiting line, the expired one, the failure, or none. */
internal fun invitationLine(state: InvitationState): String? = when (state) {
    InvitationState.Creating, InvitationState.Joined -> null
    is InvitationState.Ready -> WAITING_STATUS
    InvitationState.Expired -> EXPIRED_INVITATION_PLACEHOLDER
    is InvitationState.Failed -> INVITE_FAILED
}

/** P3's line in [state], under the field. */
internal fun codeEntryLine(state: CodeEntryState): String? = when (state) {
    CodeEntryState.Typing, is CodeEntryState.Checking, is CodeEntryState.Valid -> null
    CodeEntryState.Unusable -> CODE_UNUSABLE
    CodeEntryState.Own -> CODE_IS_YOURS
    CodeEntryState.AlreadyPaired -> ALREADY_PAIRED_PLACEHOLDER
    CodeEntryState.Failed -> CODE_CHECK_FAILED_PLACEHOLDER
}

/** P4's line in [state], under «Unirme». */
internal fun joinLine(state: JoinState): String? = when (state) {
    JoinState.Choosing, JoinState.Joining, JoinState.Joined -> null
    JoinState.Failed -> JOIN_FAILED
    JoinState.Own -> CODE_IS_YOURS
    JoinState.AlreadyPaired -> ALREADY_PAIRED_PLACEHOLDER
}

/** Whether P2's line offers «Reintentar»: only after a failed write. */
internal fun invitationRetries(state: InvitationState): Boolean = state is InvitationState.Failed

/** Whether P3's line offers «Reintentar»: only after a failed read. */
internal fun codeEntryRetries(state: CodeEntryState): Boolean = state == CodeEntryState.Failed

/** Whether P4's line offers «Reintentar»: only after a failed join. */
internal fun joinRetries(state: JoinState): Boolean = state == JoinState.Failed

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
