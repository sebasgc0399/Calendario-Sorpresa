package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.auth.signOutLabel
import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.couple.xTally
import com.calendariosorpresas.app.ui.theme.Palette
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")
private val monthName = DateTimeFormatter.ofPattern("MMMM", spanish)

/** The sheet's title, and the header button's spoken name (board Cuenta-Hoja). */
internal const val ACCOUNT_TITLE = "Tu cuenta y ajustes"

/** The back button of the sheet's own pages. */
internal const val BACK_TO_ACCOUNT = "Volver a tu cuenta y ajustes"

/** The entries' names, as on board Cuenta-Hoja. */
internal const val NOTICES_ENTRY = "Avisos en este celular"
internal const val COLORS_ENTRY = "Colores del calendario"
internal const val ALBUM_ENTRY = "Álbum de recuerdos"
internal const val SIGN_OUT_ENTRY = "Salir de la cuenta"

/**
 * The sign-out button's words (UX window 2, item 3): [SIGN_OUT_ENTRY], or the
 * sign-out's own «Saliendo…» while it runs. Leaving is reversible, so nothing
 * asks first.
 */
internal fun signOutEntryLabel(signingOut: Boolean): String =
    if (signingOut) signOutLabel(signingOut = true) else SIGN_OUT_ENTRY

/**
 * The question before one of the couple's dates leaves (answer 106, which
 * replaces text 96: not every special date is an anniversary). The dates are
 * shared.
 */
internal const val REMOVE_ANNIVERSARY_TITLE = "¿Quitar esta fecha especial?"
internal const val REMOVE_ANNIVERSARY_TEXT = "Tu pareja también deja de verla."
internal const val REMOVE_ANNIVERSARY_CONFIRM = "Quitar"

/** The album's line when no calendar month is shown: the album's own words (board Album-Lista). */
private const val ALBUM_KEPT = "Los calendarios cuyo mes ya terminó, con lo que guardó cada día."

/** The letter in the account's avatar: the email's first one, in capitals; null without an email. */
internal fun accountInitial(email: String?): String? =
    email?.trim()?.firstOrNull()?.toString()?.uppercase(spanish)

/** The line under the person's email. */
internal fun partnerLine(partnerEmail: String): String = "Tu pareja: $partnerEmail"

/** What the colors entry says: the palette of the calendar the person builds. */
internal fun colorsSummary(palette: Palette): String = "El que armas: ${palette.label}"

/**
 * The colors page's line above its title: which calendar it colors. Its
 * spaces before «·» and inside «Tú lo armas» don't break (U+00A0), so a long
 * line wraps only after «·» (UX window 2, item 13).
 */
internal fun colorsContext(calendarTitle: String): String = "$calendarTitle · Tú lo armas"

/** What the album entry says: which [month] goes into the album next, or what it keeps. */
internal fun albumSummary(month: YearMonth?): String =
    month?.let { "${monthName.format(it).replaceFirstChar { c -> c.titlecase(spanish) }} se guarda aquí cuando termine." }
        ?: ALBUM_KEPT

/** An entry of the account sheet, in the board's order. */
internal enum class AccountEntry { NOTICES, COLORS, LEDGER, ALBUM }

/**
 * The sheet's entries: this phone's notices always; the colors when the person
 * [builds] a calendar (only its builder chooses them, requirement 8); the X,
 * the account and the amount once [paired]; the album once a calendar month is
 * shown ([albumMonth]) or a month is kept ([albumOpens]). Signing out sits
 * apart, under them.
 */
internal fun accountEntries(builds: Boolean, paired: Boolean, albumMonth: YearMonth?, albumOpens: Boolean): List<AccountEntry> =
    buildList {
        add(AccountEntry.NOTICES)
        if (builds) add(AccountEntry.COLORS)
        if (paired) add(AccountEntry.LEDGER)
        if (albumMonth != null || albumOpens) add(AccountEntry.ALBUM)
    }

/** The ledger's entry and page (boards Cuenta-Hoja and Cuenta-Monto). */
internal const val LEDGER_ENTRY = "Cuenta y monto"

/** What the ledger's entry says: both X counts, [uid]'s first; null without a partner, when it does not show. */
internal fun ledgerSummary(ledger: Ledger?, uid: String): String? =
    ledger?.partnerOf(uid)?.let { partner -> xTally(mine = ledger.xCount(uid), theirs = ledger.xCount(partner)) }
