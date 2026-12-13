package com.calendariosorpresas.app.account

import com.google.firebase.firestore.Source

/**
 * The partner's email for «Tu cuenta»'s «Tu pareja: …» line. The couple no
 * longer stores any email (answer 75 A: `inviterEmail` and `invitedEmail` go,
 * and the rules accept no other key that could carry one), so there is none to
 * read: always null, with no read. Kept with its signature so the account
 * sheet compiles until the pairing screens (T6) decide what the line shows.
 */
@Suppress("UNUSED_PARAMETER", "RedundantSuspendModifier")
internal suspend fun loadPartnerEmail(coupleId: String, myEmail: String?, source: Source = Source.DEFAULT): String? = null
