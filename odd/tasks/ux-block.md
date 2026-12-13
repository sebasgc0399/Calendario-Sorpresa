# UX block: the app side (U1–U4)

Objective: the app side of the approved UX block (U1–U4), built against the contract on `feat/ux-contract`.
Branch: `feat/ux-app`, from front D's tip c09347c.
Delivery: work-unit commits on the branch; the parent of front D's session merges; deploy is together with the contract. Test runner: JVM JUnit 4 through the Gradle lock wrapper `C:/Users/fuelc/AppData/Local/Temp/claude/s/414259280602/scratchpad/gw-locked.sh <worktree> <log> <args>`.

## Specs

Every fenced block is copied character for character from the source named above it. Text outside the fences is a pointer or an "(assembler's note)", never a requirement. Engram blocks stop before the observation's own trailer (`**Where**`, session and project lines).

### Common to U1–U3

Source: engram 7746 (topic `odd/ux-block/spec`), the text between "VERBATIM:" and the U1 section.

```text
Asistente UX y UI → approved UX spec for you to build after front D. A copy goes to «Quick-replies en pantalla de conversación».

Approval: the user, 2026-12-12: «Sí, apruebo las propuestas con tus dos ajustes» (via the parent). The approved items are proposals 1, 2 and 4, with these adjustments:
- No data backfill: the user wipes all Storage and DB data before real use.
- No web install page: the app is sideloaded.
Proposal 3 (sounds) is still waiting for the user. The source observations are in engram #7497, and the proposals in #7717.
All code facts come from worktree D:/Project/calendario-sorpresas-c (feat/almanaque), mapped read-only. Paths below are relative to android/app/src/main/java/com/calendariosorpresas/app/.
On-screen texts stay as placeholders until the partner answers questions 75–84. Each placeholder names its question.
Motion is owned by «Video Studio» (session b8ad12f5). It is updating d:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/storyboards/almanaque/abrir-dia/SPEC.md and may storyboard the picker.
Measure and test on the user's SM-S918B over adb, never on the emulator. The 2.5 s figure is from the emulator.

Suggested order: U1 depends on nothing. U2 comes before U3, because U3's screens P1 and P4 use U2's picker.
```

Source: engram 7746, its closing section.

```text
━━ PENDING ━━
- Proposal 3 (sounds) waits for the user's OK. Its spec is in my second message to the parent and in engram #7717. If approved, the build adds one SoundPool, five OGG files from Video Studio and a switch in «Avisos en este celular» (question 77).
- Questions 75–84 are with the user for the partner.
```

(assembler's note) Both PENDING items are resolved: the sounds were approved (S6, engram 7749) and questions 75–84 were answered (S7, engram 7754). The texts in S7 replace every placeholder that names a question.

### S1. U1: opening a day

Source: engram 7746, the U1 section.

```text
━━ U1. OPENING A DAY: faster, with a skeleton (Risk: none) ━━
Today:
- RecipientDay.kt:90-115 reads fetchSurprise, then readEmptyMark when needed, then markSeen, one after another, and the conversation waits for markSeen (:144-152).
- BuilderDay.kt:110-131 makes 3 sequential reads.
- The waiting sheet reads the whole surprise (notifications/WaitingSurprise.kt:131-143), but SurpriseDialog.kt:81-98 doesn't hand it to DayScreen, so the day reads it again.
- A static «Abriendo…» shows at RecipientDay.kt:121, BuilderDay.kt:158 and calendar/AlbumDay.kt:62.

Requirements:
- U1.1 Hand the surprise the waiting sheet already read to DayScreen: no new read on that path.
- U1.2 Start the day's read at touch-down on the day cell (O1), not when navigation starts. A cancelled press discards the result.
- U1.3 Revisits show the cached surprise first, then refresh from the server.
- U1.4 BuilderDay runs its three reads in parallel.
- U1.5 The conversation stops waiting on markSeen, unless the message rules need the opens document. Check firestore.rules: if they do, keep the order (the content already shows first).
- U1.6 The open motion never stretches:
  - the number flight is 400 ms;
  - the header, the 80 dp number, the date line and the type label enter at R+100 over 300 ms (R = the lift);
  - only the content block waits.
- U1.7 The skeleton rides the entrance:
  - Data ready by R+100: no skeleton.
  - Data ready between R+100 and R+400: the skeleton enters with the day, and the content crossfades over it in 200 ms, even mid-entrance. No minimum display time.
  - Data later: the skeleton rests, and starts breathing (alpha 0.55↔0.85 over 1.2 s) at R+1400.
- U1.8 The skeleton's shapes fill exactly the final content's box, so nothing shifts:
  - message: rule lines at the text's line height (100/100/62 %), #6A5B5E at 28 %;
  - photos: frames at the board's size;
  - video and audio: the existing CassettePlaceholder (Cassette.kt:457);
  - challenge and voucher: their card outline.
- U1.9 At R+8000, crossfade (200 ms) to the existing row «No se pudo abrir la sorpresa. Inténtalo de nuevo.» with «Reintentar». «Reintentar» brings the skeleton back and restarts the read and the timers. A fast failure shows at max(R+400, the failure).
- U1.10 On a first open, CONFIRM fires at max(R+400, t_ready+200), never over the skeleton. (The B5 reveal note joins it there if proposal 3 is approved.)
- U1.11 TalkBack: the skeleton's semantics read «Abriendo…» as a polite live region. No visible «Abriendo…» remains.
- U1.12 «Quitar animaciones»: every change is a cut and the skeleton is static. The timeout and «Reintentar» are unchanged.
- Checks: time from lift to content on the SM-S918B before and after, for a first open, a revisit and opening from the waiting sheet.
- Optional, not in scope unless photo decoding turns out to dominate: an image cache. That would be item 5, so ask first.
```

(conflict: the later one wins: abrir-dia SPEC §4) U1.2 says "A cancelled press discards the result." The abrir-dia SPEC's §4 (S17, written after 7746, per front D's L110), line 355, says: "A cancelled tap (O1c) does not cancel it; its result is kept for the next open."

Motion: build U1.6–U1.12 from `D:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/storyboards/almanaque/abrir-dia/SPEC.md`, §4 "Waiting for the content: the read, the skeleton and the reveal" (W0–W6, the skeleton's shapes, TalkBack, the sheet's path, «Quitar animaciones»), and "Finger and time", "A tap on another day while the back lands" (:426-438). The sheet's path: `D:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/storyboards/almanaque/sorpresa/SPEC.md`, H6 and the note "The day reuses the sheet's read" (§2).

Source: engram 7762, clarification 1.

```text
1. U1.7, the skeleton's breath, from «Asistente UX y UI»: 1.2 s per direction, so a 2.4 s full cycle, ease-in-out, starting from the resting alpha 0.85 and going down to 0.55. Where it differs from the abrir-dia/SPEC.md S17, the SPEC wins.
```

(conflict: the later one wins: 7762) U1.7 above says "starts breathing (alpha 0.55↔0.85 over 1.2 s)"; 7762 makes it 1.2 s per direction, a 2.4 s cycle, from 0.85 down to 0.55, and the SPEC wins where they differ.

Source: front D's feature doc `D:/Project/calendario-sorpresas-c/odd/tasks/front-d-almanaque.md`, L115 (lines 754 and 756).

```text
- **L115** (2026-12-12) Video Studio agrees with L114 and wrote it into abrir-dia/SPEC.md, "Finger and time", "A tap on another day while the back lands" (:426-438). The rule is now the spec's, not an app-side departure.
  - Addition 1: B's read starts at B's touch-down (W0), and W1-W6 count from the deferred start. This is **U1's**, because front D has no shared read; the open stays as is until U1.
```

### S2. U2.1–U2.5: birthdays and the picker

Source: engram 7746, the U2 section without U2.6 (U2.6 is in S3). The last line, "Text placeholders", follows U2.6 in the source.

```text
━━ U2. BIRTHDAYS: each person picks their own, any date (Risk: item 2) ━━
Today:
- calendar/Occasions.kt:44-63 hardcodes 3 Nov and 7 Apr in SPECIAL_DAYS.
- otherBirthday() works out the partner's birthday from those two dates.
- Only couples.inviterBirthday is stored (couple/CoupleRepository.kt:85-97). calendar/CalendarCreation.kt:22-25 derives the partner's.
- There is no date picker.

Requirements:
- U2.1 Each member stores only their own birthday as "--MM-DD" (for example a map keyed by uid). The rules let a member write only their own. Remove inviterBirthday, otherBirthday and the two hardcoded birthdays.
  - No backfill, because the data is wiped.
  - A missing birthday uses the existing path in which the birthday calendar waits (plannedCalendars with partnerBirthday == null, Occasions.kt:79-87).
- U2.2 Everything that uses a birthday reads the stored ones:
  - specialDayOn, used by the grid, sheet and day (CalendarScreen.kt:746,799,1830) and the album (AlbumGrid.kt:160, AlbumScreen.kt:556);
  - plannedCalendars and CalendarCreation;
  - the countdown;
  - the pairing pages (CoupleSetupText.kt:34-39).
- U2.3 Both members may share a birthday, so nothing may assume two different dates. 29 Feb is allowed; in other years it falls on 28 Feb or 1 Mar (question 83; placeholder: 28 Feb).
- U2.4 The picker, with no year:
  - Step 1: 12 month sheets in a 3×4 grid. Each is the album thumbnail (Album-Lista: the binding band with two rings) at ~96 dp. No torn edge and no tear in the picker.
  - Step 2: the month page, with days in 7 columns and no weekdays. FEB 1–29; APR, JUN, SEP and NOV 1–30; the rest 1–31.
  - Result: the month sheet reading «7 / ABRIL», plus «Cambiar».
  - Press: the press veil (ink 6 %, 100 ms in, 120 ms out), no scale.
  - Sheet to page: a shared element (sharedBounds), 400 ms STD. The other sheets fade in 90 ms, and the days enter at R+100 over 300 ms (alpha plus a 24 dp rise).
  - Back: as the day screen (300 ms arrow, predictive back).
  - Day tap: the pencil circle draws in 450 ms (CubicBezierEasing(0.4f,0f,0.2f,1f)) and holds 200 ms. Then the number flies 400 ms (ArcAbove) to the sheet while the page shrinks back into it. Other days fade in 90 ms, and «Cambiar» fades in at +100 over 300 ms.
  - Tapping another day before the flight moves the mark: the old circle fades in 90 ms and the hold restarts.
  - Haptics: VIRTUAL_KEY on down, VIRTUAL_KEY_RELEASE on up, CONFIRM when the circle closes (once per choice). «Cambiar» gets VIRTUAL_KEY only.
  - No sound.
  - «Quitar animaciones»: cuts, the circle shown complete, and CONFIRM at the cut.
  - Accessibility: every sheet and day is a ≥48 dp button described like «7 de abril».
- U2.5 Where the picker opens: P1 (the inviter), P4 (the person joining), and a «Tu cumpleaños» row in «Tu cuenta» (question 81). From «Tu cuenta» with a saved birthday, it starts on the result. «Cambiar» opens that month with the circle already drawn and still. A birthday calendar that already exists keeps its date; changes apply to the next one.
- Text placeholders: question 80 (the picker's prompts) and question 81 (the account row).
```

(assembler's note) The line numbers differ between sources: U2.2 cites CalendarScreen.kt:1830, while 7760 (S3) cites CalendarScreen.kt:1829. Read the code at c09347c.

Source: engram 7817 (topic `odd/ux-block/clarifications-u3-p1`).

```text
**What**: On 2026-12-12, «Asistente UX y UI» corrected U3.4 P1 and pointed to the picker's storyboard.
1. P1's button keeps the existing label «Invitar». «Invitar a mi pareja» was never approved text, so it is dropped.
2. With answer 75 A, P1 loses the email field and the line «Invita a tu pareja con el correo de su cuenta de Google.», which is removed with no replacement.
   - P1 is now: «Para empezar», the picker under «¿Cuál es tu cumpleaños?», and «Invitar».
   - «Invitar» is disabled until a birthday is chosen.
3. Pointer: the birthday picker's storyboard is in video-studio/projects/calendario-sorpresas/storyboards/almanaque/selector-cumple/ (SPEC.md, preview.mp4, loop.mp4, contact-sheet.png).
   - Video Studio is updating it to drop the email field and re-measure, and will say directly when it lands.
   - Until then, U2.4's motion is built from that SPEC, not from the UX assistant's text.
   - Decisions recorded there:
     - 86 A: «Quitar» on the result sheet.
     - A15: leaving after «Cambiar» without a new choice keeps the saved day.
     - A1: the picker is inline on P1 and P4, not a separate step.
```

Picker motion: `D:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/storyboards/almanaque/selector-cumple/SPEC.md` (with preview.mp4, loop.mp4 and contact-sheet.png in the same folder). Per 7817 item 3, U2.4's motion is built from that SPEC.

### S3. U2.6: anniversaries, and the month rule

Source: engram 7746, U2.6 as first approved. Superseded.

```text
- U2.6 Anniversaries (4 Dec and 9 Jul, Occasions.kt:53-56) wait on question 76. If the answer is B, the same picker serves up to two anniversaries, which adds scope.
```

Source: engram 7760 (topic `odd/ux-block/u2-6-anniversaries`), from "VERBATIM:" on.

```text
Asistente UX y UI → delta to U2. Question 76 was answered B: the anniversaries (up to two) are chosen with the same picker. This replaces U2.6. A copy goes to «Quick-replies en pantalla de conversación». The answers to 75–84 are in the app CLAUDE.md, «Ticket #7 answers» (d31fc20). Two new text placeholders, 85 and 86, are with the parent.

What the code does today (worktree c):
- Occasions.kt:44-57 hardcodes the special days. Dec 4 is a special day inside the Christmas calendar, and Jul 9 has its own ANNIVERSARY calendar (plannedCalendars, :81-87).
- CalendarCreation.kt:78 builds the calendar id as "${occasion}-${year}-${uid}", so two anniversary calendars in one year would collide.
- The existence check is occasion + month (:54).
- The app CLAUDE.md, requirement 1 (answer 21): «Meses de cumpleaños solo arma el creador y no el receptor». Requirement 3: a calendar covers the whole month of its occasion.

━━ U2.6 ANNIVERSARIES ━━
Data:
- The couple doc gets `anniversaries`: a list of 0–2 "--MM-DD" strings, distinct and sorted. They are shared by the couple, unlike the per-member birthdays.
- Christmas (Dec 24) and Valentine's Day (Feb 14) stay fixed for every couple.
- No backfill: the data is wiped. After the wipe, this couple enters Dec 4 and Jul 9 themselves.

Where they are set and edited:
- Only in «Tu cuenta», under the «Tu cumpleaños» row. Each set anniversary is a row labelled «Aniversario» (the existing Occasion title) showing its date. While fewer than two exist, a row «Agregar aniversario» shows (placeholder, question 85).
- A row opens the picker on its result sheet. «Cambiar» works as in U2.4. A new «Quitar» (placeholder, question 86) deletes the date.
- They are not part of pairing, so P1 and P4 stay lean. Observation 1 was about friction.
- The alternative was an optional row at P1. It's easier to find, but it adds a step and only the inviter would see it.

Who can edit: both members of the couple, either one. The last write wins.

Rule requirements (risk item 2):
- A member may update only `anniversaries` (and their own birthday from U2.1). No other couple field changes, including the ledger fields.
- The list has at most 2 entries, each matching ^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$, with no duplicates.
- The client rejects impossible dates (02-30, 04-31). The rules only need the format.

Calendar planning (replaces the fixed list in plannedCalendars):
- Month rule:
  - Special dates are the fixed holidays, both birthdays and the anniversaries.
  - Builder X makes a calendar for partner Y in month M when M holds at least one special date and M is not X's own birthday month (answer 21).
  - If both birthdays fall in M, both build, as in any other month.
- The calendar's occasion and target date:
  - Y's birthday month: BIRTHDAY, counting down to the birthday.
  - Otherwise, first match in this order: Christmas, Valentine's, Anniversary. With two anniversaries in one month, the target is the earliest.
  - The other special dates in M are special days inside that calendar, as Dec 4 is today.
- Unique calendar id: at most one calendar per builder per month. The id must include the month (for example "${year}-${MM}-${uid}"), and the existence check becomes builder + month. This is safe because the data is wiped.
- Adding an anniversary later: the next createMissingCalendars run creates its month's calendar on the existing rule ("the current month included").
- Changing or deleting an anniversary does not move or delete a calendar already created; it keeps its targetDate (same rule as birthdays, U2.5).
- 29 Feb behaves as question 83 A: 28 Feb in other years.
- Check: this couple's year must stay exactly as today.
  - Dev (3 Nov): builds Dec, Feb, Jul and Apr.
  - Partner (7 Apr): builds Dec, Feb, Jul and Nov.
  - December is Christmas with Dec 4 inside.
  - Pin that with tests, plus the edge cases: a birthday in December, an anniversary in a birthday month, two anniversaries in one month, both birthdays in the same month.

specialDayOn:
- It reads the couple's dates (fixed holidays, both birthdays, the anniversaries) instead of SPECIAL_DAYS.
- When one date matches several, the order is Birthday, Christmas, Valentine's, Anniversary.
- It is used by the grid, sheet, day and album (CalendarScreen.kt:746,799,1829; AlbumGrid.kt:160; AlbumScreen.kt:556).
- Accepted edge: if someone edits a date, past album months show the mark on the new date. Storing the special days on each calendar would freeze history, but the rules would then have to validate them so builders can't skip the roulette on any day. Not worth it for rare edits.

Risk for this delta: item 2 (couple-doc rules). The planning change replaces the hardcoded list, so the tests above are its guard.
```

(conflict: the later one wins: 7760) 7760 replaces 7746's U2.6, as its first paragraph says.

Source: engram 7762, items 2 and 3.

```text
2. Answers from the parent: 85 A «Agregar aniversario» and 86 A «Quitar», recorded in the app's CLAUDE.md (fc91baf on main).
3. From the parent: U2.6 makes calendar ids one per builder per month. `scripts/seed.mjs` and `scripts/check-lock.mjs` use fixed ids (christmas-2026-test, christmas-2026-test-swapped), and the create rule may check the id or the occasion.
   - Keep the seed, check:lock and the rules contract in step with the new id scheme, in the same rules work unit, so that the parent's deploy, seed and check:lock still pass.
```

Source: engram 7820 (topic `odd/ux-block/contract-answers`), item 1.

```text
1. **Grace month:** no change to functions/emptyDays.js.
   - nextOccurrence still creates every planned calendar up to 12 months ahead, so only a calendar planned late gets grace: the first months after pairing, or an anniversary added less than 15 days before its month.
   - **App constraint:** the month-rule code must create calendars eagerly, 12 months ahead, never lazily. If it ever goes lazy, tell the parent, because grace would then apply to every month.
```

### S4. U3: pairing by link, QR and code

Source: engram 7746, the U3 section, split after U3.4's P1 line to quote 7817's P1 correction there.

```text
━━ U3. PAIRING: link, QR and code (Risk: items 2 and 5; the rules design is yours) ━━
Today:
- couple/CoupleRepository.kt:85-97 stores invitedEmail, and :144-155 matches invites by email.
- Sign-in is Google only (auth/GoogleSignIn.kt:43-68).
- There are no deep links (AndroidManifest.xml:38-66) and no QR library (gradle/libs.versions.toml).
- The rules: provesEmail and isInvitee (firestore.rules:48-59), create (:66-75), join (:79-83), delete (:131-133).

Requirements:
- U3.1 Invite code:
  - one document per code, ≥40 random bits, 7 characters from an unambiguous alphabet, shown grouped (K7P·4QX);
  - single use, expires in 7 days, and the inviter can revoke it («Crear otra invitación» cancels the old one);
  - `get` is allowed and `list` denied, so codes can't be enumerated.
- U3.2 Joining keeps today's constraints: the couple has exactly one member, the joiner adds only their own uid, and only memberUids changes (plus the joiner's own birthday, from U2). A joiner who is already in a couple is refused. Joining deletes the joiner's own pending invites, as joinCouple does today (:106-116).
- U3.3 The inviter's own code is refused, with a message (question 79).
- U3.4 Screens:
  - P1 «Para empezar»: the inviter's birthday (U2), then «Invitar a mi pareja».
```

Source: engram 7817, items 1 and 2 (the P1 correction).

```text
1. P1's button keeps the existing label «Invitar». «Invitar a mi pareja» was never approved text, so it is dropped.
2. With answer 75 A, P1 loses the email field and the line «Invita a tu pareja con el correo de su cuenta de Google.», which is removed with no replacement.
   - P1 is now: «Para empezar», the picker under «¿Cuál es tu cumpleaños?», and «Invitar».
   - «Invitar» is disabled until a birthday is chosen.
```

(conflict: the later one wins: 7817) P1's button is «Invitar», not «Invitar a mi pareja», and it has no email field.

Source: engram 7746, the U3 section, continued.

```text
  - P2 «Tu invitación»:
    - Content: the QR on an almanac sheet, the code printed large, «Compartir enlace» (Android sharesheet with the question 78 message), «Copiar código», a status line, and «Crear otra invitación».
    - States: creating (a skeleton of the sheet), ready, expired, error with «Reintentar», and joined, which goes to P5. Keep the snapshot listener (CoupleSetup.kt:275-278).
  - P3 code entry, from a secondary button on the unpaired home:
    - Input: auto-uppercase, accepts a paste, ignores the separator.
    - States: checking, invalid/expired/used, the code is your own, valid (go to P4).
  - P4: «{Nombre} te invitó…» with the Google display name (falling back to the email), the joiner's birthday (U2), and «Unirme».
    - States: joining, error with «Reintentar», and the existing «Ya están unidos, pero no se pudieron crear los calendarios» retry.
  - P5, on both phones: the partner's dashed sheet (board Entrar-Espera) fills in. CONFIRM fires, plus the 3-note chime if proposal 3 is approved.
- U3.5 The link:
  - https on the Firebase Hosting default domain, path /i/{code};
  - assetlinks.json lists the SHA-256 of the release and debug signing certificates; the manifest intent-filter sets autoVerify;
  - MainActivity reads the code on a cold start and in onNewIntent, and keeps it through login. The login screen shows one line about the invitation (question 79).
  - Firebase Dynamic Links has been shut down, so don't use it.
- U3.6 When the link opens in the browser instead (no app, or an App Link not verified on a sideloaded install):
  - a static one-screen page, with no Firestore read and no personal data;
  - it shows «Calendario de Sorpresas», the code from the URL printed large, a button that opens the app through a Chrome intent: URL carrying the code, and one line telling them to type the code in the app;
  - there is no download button;
  - its texts are question 84.
- U3.7 The QR encodes the same https link, generated in the app with an encode-only library (for example ZXing core; a new dependency is item 5). There is no scanner in the app: the partner uses the phone camera.
- U3.8 Email invite: question 75. A removes invitedEmail, its query and its rules. B keeps it as one more option.
- U3.9 The wrong person joining (a forwarded link) is undone with the existing «Salir» flow (board Cuenta-Salir).
- Rules and hosting are items 2 and 5: they get an independent verifier.
- Text placeholders: questions 78 (P2 and the share message), 79 (P3, the own-code error and the login line), 80 (P4) and 81 (P5).
```

(conflict: the later one wins: the contract, S5) U3.1 says "7 characters from an unambiguous alphabet, shown grouped (K7P·4QX)". The contract's S4, engram 7820 item 4 and engram 7836 make it 8 characters of Crockford base32, 40 bits, shown `K7P4·QX2M`, stored uppercase with no separator.

(conflict: the later one wins: engram 7836, S5) U3.2 says "only memberUids changes (plus the joiner's own birthday, from U2)". The join batch in 7836 also removes the couple's `inviteCode` (`FieldValue.delete()`) and deletes `invites/CODE`.

(conflict: the later one wins: ux-contract.md L2 at 14408cb) U3.5 says "assetlinks.json lists the SHA-256 of the release and debug signing certificates". The contract's L2 says: "assetlinks lists only the debug fingerprint: there is no release keystore yet."

(assembler's note) Per engram 7742 (ownership), the Hosting half of U3.5 (assetlinks.json) and all of U3.6 (the /i/{code} page) are the contract branch's, already written there. The app side builds the intent-filter, MainActivity's intake and the login line (T7). Answer 75 A (S7) settles U3.8: `invitedEmail` goes.

### S5. The contract

Source: `git -C D:/Project/calendario-sorpresas show feat/ux-contract:odd/tasks/ux-contract.md`, at 14408cb, its `## Specs` section.

```text
## Specs

- **S1** The user, verbatim: «Vale, no te veo haciendo nada, tu tambien trabaja para que terminemos rapido el desarrollo». The parent takes the contract side; AO takes the app side (AO, verbatim: "Agreed on option (a). You take the contract on feat/ux-contract; I take the app side after front D, built against odd/tasks/ux-contract.md; we deploy together.").
- **S2** Birthdays (U2.1, verbatim): "Each member stores only their own birthday as "--MM-DD" (for example a map keyed by uid). The rules let a member write only their own. Remove inviterBirthday, otherBirthday and the two hardcoded birthdays." "No backfill, because the data is wiped."
- **S3** Anniversaries (U2.6, verbatim): "The couple doc gets `anniversaries`: a list of 0–2 "--MM-DD" strings, distinct and sorted." "Who can edit: both members of the couple, either one. The last write wins." "A member may update only `anniversaries` (and their own birthday from U2.1). No other couple field changes, including the ledger fields." "The list has at most 2 entries, each matching ^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$, with no duplicates."
- **S4** Invite code (U3.1, verbatim): "one document per code, ≥40 random bits, 7 characters from an unambiguous alphabet, shown grouped (K7P·4QX)"; "single use, expires in 7 days, and the inviter can revoke it («Crear otra invitación» cancels the old one)"; "`get` is allowed and `list` denied, so codes can't be enumerated." Decision (the parent): 7 characters of a 32-letter alphabet hold only 35 bits, so the code has **8** characters of Crockford's base32 (`0123456789ABCDEFGHJKMNPQRSTVWXYZ`), 40 bits, shown `K7P4·QX2M`.
- **S5** Joining (U3.2, verbatim): "Joining keeps today's constraints: the couple has exactly one member, the joiner adds only their own uid, and only memberUids changes (plus the joiner's own birthday, from U2). A joiner who is already in a couple is refused. Joining deletes the joiner's own pending invites, as joinCouple does today". U3.3: "The inviter's own code is refused, with a message (question 79)."
- **S6** Answer 75 A: "It goes: only the link, the QR and the code." `invitedEmail`, `inviterEmail`, their query and their rules go.
- **S7** The link (U3.5, verbatim): "https on the Firebase Hosting default domain, path /i/{code}"; "assetlinks.json lists the SHA-256 of the release and debug signing certificates". AO, verbatim: "The APK the user has is debug-signed: 22:7D:27:E0:59:4D:86:2E:DB:FC:1D:09:4C:4C:6B:E7:15:E9:07:3C:60:F0:F1:50:47:A7:EC:87:3F:62:36:AE."
- **S8** The page (U3.6, verbatim): "a static one-screen page, with no Firestore read and no personal data"; "it shows «Calendario de Sorpresas», the code from the URL printed large, a button that opens the app through a Chrome intent: URL carrying the code, and one line telling them to type the code in the app"; "there is no download button". Answer 84 B: «Abrir invitación» and «Si no se abre, escribe este código en la app.»
- **S9** check:lock and the seed follow the new contract, and the deploy (rules, then Hosting) passes `npm run seed` and `npm run check:lock` with 0 FAIL.
```

(assembler's note) Not copied: the same file's `## The contract (for the app side)` (the `couples/{coupleId}` and `invites/{code}` tables, the six call sequences and "Other answers for the app side"), lines 18-68 at 14408cb. The app's writes are built against it; read it there.

Source: engram 7836 (topic `odd/ux-block/contract-rules`).

```text
**What**: On 2026-12-12 the parent landed the ux-contract rules: 1474bf0 on feat/ux-contract (not deployed, not merged), proved on the local emulator, 58/0. The source of truth is odd/tasks/ux-contract.md and firestore.rules on that branch. The app's writes must match:
- **Couple create:**
  - keys are only memberUids, createdBy, createdAt, birthdays and inviteCode;
  - createdAt = serverTimestamp();
  - birthdays holds only your own key;
  - inviteCode is optional, but if present its invite is created in the same batch.
- **invites/{code} create:**
  - the id matches ^[0-9A-HJKMNP-TV-Z]{8}$ (uppercase, no separator; the · is display only);
  - the keys are exactly coupleId, inviterUid, inviterName and createdAt;
  - inviterName equals the ID token's `name` claim, or the token's email when there is no name. Use FirebaseUser.displayName ?: email, and refresh the token first if displayName changed locally after sign-in.
- **New code or revoke:**
  - the old invite is deleted in the same batch as the couple's inviteCode change, and only while the couple has one member;
  - deleting a missing invite is denied, so never delete a code you didn't read.
- **Join:**
  - one batch, exactly: update couples/{id} { memberUids: arrayUnion(me), "birthdays.<me>": "--MM-DD", inviteCode: FieldValue.delete() }, plus delete invites/CODE;
  - nothing else changes in that update (no anniversaries);
  - the invite is expired when now >= createdAt + 7 days, the same instant the app checks.
- **Settings:**
  - one update may change any mix of payAccounts.<me>, birthdays.<me> and anniversaries;
  - anniversaries is a list of 0–2 "--MM-DD", strictly ascending (a[0] < a[1]);
  - [] and FieldValue.delete() both clear it.
- **The app must refuse** a join when the joiner is already in another couple, before writing. The rules can't see it.
- **Coming next:** Hosting (T2: the /i/{code} page, plus assetlinks with the debug SHA-256), in its own commit. An independent verifier is checking the rules.
```

(assembler's note) "Coming next" has landed: the Hosting commit is 14408cb on `feat/ux-contract`.

Source: engram 7820, items 2–5.

```text
2. **No new index.** The rules don't read a calendar's id or occasion. Existence is a get on the deterministic id, and the listing stays the memberUids array-contains query.
3. **assetlinks.json** gets the debug fingerprint 22:7D:…:36:AE for com.calendariosorpresas.app.
4. **The code document, invites/{CODE}:**
   - 8 characters of Crockford base32 (40 bits), shown as K7P4·QX2M.
   - Fields: coupleId, inviterUid, inviterName (the token name, or the email), createdAt.
   - It expires at createdAt + 7 days, with no stored expiry field.
   - Any signed-in user can get it; nobody can list it.
   - The join is one batch: update the couple (memberUids arrayUnion me, birthdays.me, inviteCode delete) and delete invites/CODE. The rules tie the join to the couple's current inviteCode.
   - The inviter keeps its snapshot listener on the couple, which is what drives P5 on both phones.
5. **U1.5:** sending a message needs opens/{dayId} (isOpened); reading the conversation does not.
```

### S6. U4: sounds

Source: engram 7749 (topic `odd/ux-block/sounds`).

```text
**What**: On 2026-12-12 «Asistente UX y UI» sent the approved U4 sound spec. It is recorded verbatim below.
- The user's words: «Sí, apruebo los sonidos». After listening on the SM-S918B they chose «Tic de madera seca, papel lento, notas aprobadas». Video Studio's design is engram #7717, item 3. Risk: none (new raw files, a new preference, calls at existing callbacks).

FILES
- They are in D:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/sonidos/candidatos/: mono Vorbis OGG at 48 kHz, about 30 KB for the set.
- They are studio renders (earshot, MIT, plus numpy), with no third-party licenses and no credits. sonidos/make_candidates.py rebuilds them, and sonidos/README.md has the levels table.
- Names in res/raw:

  | Source file | res/raw name |
  |---|---|
  | 1-roulette-tick-60ms.ogg | sound_roulette_tick.ogg (the single click; the *-spin.ogg files are demos) |
  | 2-tear-b.ogg | sound_tear.ogg |
  | 3-reveal-b5.ogg | sound_reveal.ogg |
  | 4-result-done.ogg | sound_result.ogg |
  | 5-pairing-e5-b5-e6.ogg | sound_pairing.ogg |

- The gains are baked in: the tear is the reference at −12 dBFS RMS, the tick −8 dB, the reveal −6, the result −4 and the pairing −2. Play everything at SoundPool volume 1.0. A later level change edits the file or adds a per-sound constant.

U4.1 Engine:
- One SoundPool, maxStreams 4.
- AudioAttributes USAGE_ASSISTANCE_SONIFICATION and CONTENT_TYPE_SONIFICATION.
- Load all five at app start. A sound that is not loaded yet is skipped, never waited for.

U4.2 Gate: a sound plays only when all three hold:
- the switch is on;
- AudioManager.getRingerMode() == RINGER_MODE_NORMAL (silent and vibrate keep only the haptics);
- none of the surprise's own media is playing in ExoPlayer.

U4.3 Switch:
- A SharedPreferences boolean, on by default (answer 77 A), next to midnightSound (notifications/NoticeSettings.kt:9-27).
- A row in «Avisos en este celular» (account/AccountAction.kt:50,170; ui/NoticeSoundAction.kt:43-52) with the label «Sonidos de la app» (answer 81 A).

U4.4 Events, each at the same instant as the existing haptic:
1. Roulette tick:
   - on the haptic ticker's callback, once per peg crossing, during the drag, the kick and the landing (surprises/Roulette.kt, RouletteMotion.kt);
   - it shares the haptic's ≥50 ms gate from ruleta/SPEC.md: a crossing skipped for touch is skipped for sound;
   - SoundPool rate by peg index mod 6: 1.00, 0.97, 1.02, 0.99, 1.03, 0.98. Deterministic, the same every turn.
2. Tear:
   - starts at the end of the 200 ms lift (ritual T2; ui/almanac/RitualMotion.kt:11-32);
   - ends by ~245 ms, before the sheet's fade at 252 ms into the fall.
3. Reveal:
   - only on the first open of each day;
   - with CONFIRM at max(R+400, t_ready+200) (U1.10), never over the skeleton;
   - depends on U1.
4. Result: at the stop (R4) with its CONFIRM. The shape's flight to «Por llenar» is silent.
5. Pairing: with the success screen's CONFIRM (U3.4 P5), on both phones. Depends on U3.

U4.5 Silent:
- press and release, tabs, back, fades, typing, errors;
- the waiting sheet's rise and the unlock;
- today's pencil circle, the special-day circle (answer 82 A), the X;
- the ideas ink, the album flip, the skeleton, the date picker.

U4.6 «Quitar animaciones» does not mute sounds:
- the tear plays at the cut to the new number;
- the reveal plays at the cut to the day;
- the result plays at the stop;
- the ticks drop out on their own, because the wheel jumps.

CHECKS
- Unit tests:
  - the gate: switch off, silent, vibrate, media playing;
  - the peg-to-rate mapping;
  - the reveal only on a first open;
  - a hard fling keeps the 50 ms gate shared with the haptic.
- On the SM-S918B:
  - each sound at its event;
  - silent and vibrate mute;
  - the switch mutes;
  - nothing over a surprise video;
  - «Quitar animaciones» keeps the sounds at their cuts.

ORDER
- The engine, the switch, the tick, the tear and the result depend on nothing.
- The reveal goes with U1's CONFIRM timing.
- The pairing goes with U3's P5.
```

(assembler's note) On the sheet's path, U1's `CONFIRM` is at max(R+462, t_ready+200) (`sorpresa/SPEC.md` H6, T2), so the reveal sound goes there too on that path.

### S7. The texts

Source: `git -C D:/Project/calendario-sorpresas show main:CLAUDE.md`, at fc91baf, the whole section «### Ticket #7 answers (2026-12-12)» (lines 206-268). Engram 7754 (topic `odd/ux-block/answers`) points here.

```text
### Ticket #7 answers (2026-12-12)

The partner did not answer these. The user handed them to Claude, verbatim:
"Sabes que mi pareja esta saturada de preguntas, ayudame con las
recomendaciones y decisiones de todas las preguntas, que cofia en tu criterio
que en el peor de los cambios si ella nota algo que no le gusta lo dira y se
cambia". Each answer below is Claude's decision, with each question in
brackets. She can change any of them later.

- **66** [the texts of the AI ideas when building a day: «Otras ideas»,
  «Escribiendo…», «Escribe aquí, o toca una idea.», «No llegaron ideas nuevas.
  Revisa tu conexión.», «Solo llegaron 2 ideas nuevas. Revisa tu conexión.» /
  «Solo llegó 1 idea nueva…», «Por hoy no hay más ideas nuevas. Mañana
  vuelven.»]: A. They stay as they are.
- **67** [the night reminder for a day still to fill, with an idea, hidden
  from the lock screen: «El día 5 se abre a medianoche y aún está por llenar.
  Una idea: "…"»]: A. It stays as it is.
- **68** was a note, not a question. The user: "Sobre la pregunta 68 si va
  haber respuestas rapidas con la IA, si, eso no cambia, entendido".
- **69** [the grace month on the debt card: «Si el calendario se crea a menos
  de 15 días de su mes, o con el mes ya empezado, ese primer mes es de gracia:
  sus días vacíos no suman X.»]: A. It stays as it is.
- **70** [the debt sentence: «Mientras tanto, cada día que quede vacío te suma
  otra X (salvo en un mes de gracia), y cada tres X la deuda crece.»]: A.
- **71** [an empty day in a grace month: «Este día quedó vacío. Era el mes de
  gracia: no costó X.»]: A.
- **72** [the builder's own empty day: «Te costó una X.», and the partner's
  «A tu pareja le costó una X.»]: A.
- **73** [a special day in the album: «Día 7 · Navidad» or only «Día 7»]: A.
  With the name.
- **74** (TalkBack labels of the players) was decided by the parent before:
  they stay as they are.
- **75** [the invite by email]: A. It goes: only the link, the QR and the code.
- **76** [the couple's own dates]: B. The anniversaries (up to two) are chosen
  with the same picker as the birthdays, so another couple can use the app.
  The user's own reason for the birthdays applies: "si esta app la usa alguien
  mas deberiamos de una vez permitir escoger cualquier fecha".
- **77** [the app's sounds]: A. On by default, with a switch.
- **78** [the invite's texts]: A on screen: «Tu invitación»; «Compártela con tu
  pareja o muéstrale el código.»; «Compartir enlace» and «Copiar código»;
  «Esperando a tu pareja…»; «Crear otra invitación». The shared message takes
  B's, because it carries the code when the link does not open the app:
  «¿Armamos calendarios de sorpresas? Únete aquí: {enlace} (código {código})».
- **79** [the code's texts]: A: «Tengo una invitación»; «Escribe el código»;
  «Ese código no sirve. Pídele a tu pareja uno nuevo.»; «Esa invitación es
  tuya. Compártela con tu pareja.»
- **80** [joining and the date picker]: A: «{Nombre} te invitó a armar
  calendarios juntos.»; «¿Cuál es tu cumpleaños?»; «¿En qué mes?» / «¿Qué
  día?» / «Cambiar»; «Unirme».
- **81** [the joined couple, the switch and the account row]: A: «¡Ya están
  juntos!»; «Sonidos de la app» (it tells it apart from the midnight sound);
  «Tu cumpleaños», like «Tu cuenta».
- **82** [the special days' circle]: A. No sound; the reward is the note when
  that day opens.
- **83** [a 29 February birthday in other years]: A. On 28 February, inside
  the same month.
- **84** [the link's page when the phone does not open the app]: B: «Abrir
  invitación» and «Si no se abre, escribe este código en la app.», because the
  page shows exactly when the app did not open.
- **85** [the row that adds an anniversary in «Tu cuenta»]: A: «Agregar
  aniversario», like the «Aniversario» label the app already uses.
- **86** [the button that deletes an anniversary, on the picker's result
  sheet]: A: «Quitar», short, next to «Cambiar».
```

### S8. Cross-cutting rules (the parent's)

- Test on the SM-S918B in one batched pass, never per feature. The user's words, from memory `screen-tests-on-users-phone`: «recuerda cualquier cosa deje conectado mi celular si necesitan probar hacen las pruebas y lo controlan, pero no hagan una feature y pruebas, en mi cel porque demoran mucho, sino cuando hayan avanzado bastante ahi si prueban todo lo que necesiten para que valga la pena», and «No lo vayas a probar en el emulador lo pruebas en mi celular».
- `.kt` files are written only with Edit or Write.
- Gradle runs only through the lock wrapper (see the header).
- Do not touch `firestore.rules`, `storage.rules`, `firebase.json`, the hosting folder, `scripts/` or `functions/`: the contract branch owns them (engram 7742).
- No push and no deploy.
- Conventional commits with no AI attribution; files are added by explicit path.

## Tasks

| ID | S# | Unit | Route | Status | Commit |
|---|---|---|---|---|---|
| T1 | S1 | U1 data: U1.1–U1.5 and L115's addition 1 (the shared read: the sheet hands over its read; the read starts at the touch-down, including the deferred tap; the cache for revisits; BuilderDay's parallel reads; the conversation doesn't wait on markSeen except the send gate) | writer A (feat/ux-open) | done (L21) | fc1809c, 548efbb, merged f113c73 |
| T2 | S1 | U1 motion: U1.6–U1.12 per abrir-dia §4 W0–W6 (skeleton, breath, the 8 s timeout and «Reintentar», CONFIRM and `opened` at "content in", the sheet path max(R+462, t_ready+200), TalkBack, «Quitar animaciones») | writer A after T1 (feat/ux-open) | done (L21) | 7dfb9cf, 548efbb, 1bbf691, merged f113c73 |
| T3 | S2, S3, S5 | U2 data: birthdays per member, U2.6 anniversaries, the month rule (one calendar per builder per month, deterministic id, existence by get, eager creation 12 months ahead), specialDayOn and the countdown read the stored dates, 29 Feb on 28 Feb | writer B | done (L12) | 273fecb, ca97928 (feat/ux-data), merged 0cc10a4 |
| T4 | S2, S3 | U2 picker: selector-cumple SPEC; the «Tu cumpleaños» and anniversary rows in «Tu cuenta» | writer C | done (L9) | 208469f..d02b392 (feat/ux-picker), merged 31483cb |
| T4b | S2, S3 | U2.5/U2.6 in «Tu cuenta»: the date rows before «Avisos» (A19, the T40 icon), the «Tu cumpleaños» and «Aniversario» pages with the picker, «Agregar aniversario», «Quitar» | writer E (feat/ux-account) | done (L14) | c47794f, merged 634a101 |
| T5 | S4, S5 | U3 data: invites/{CODE}, the couple create batch, a new code and revoke, the join batch, refusing a joiner who is already in a couple, refusing your own code, removing invitedEmail (75 A) | writer B after T3 | done (L12) | 7f460f2, 73c15e6 (feat/ux-data), merged 0cc10a4 |
| T6 | S4, S7 | U3 screens: P1–P5 (with P1 corrected), the ZXing core QR (a new dependency, item 5), the share link, P5 on both phones | writer F (feat/ux-pair) | done (L23), end verifier | 17c1d2c, b4754da, 5b7e329, 8cc489c, merged 40cf5bf |
| T7 | S4 | U3 link intake: the App Links intent-filter with autoVerify, MainActivity reading the code on a cold start and in onNewIntent and keeping it through login, and the login line | writer F with T6 | done (L23), end verifier | b8f24a6, 8cc489c, merged 40cf5bf |
| T8 | S6 | U4 engine: SoundPool, the switch, the tick, the tear, the result (the five OGGs into res/raw) | writer D | done (L5) | d0a5290, 42ddbed, 28c2422 (feat/ux-sounds) |
| T9 | S6 | U4 tail: the reveal with T2's CONFIRM, the pairing chime with T6's P5 | inline (parent), after T2 and T6 | done (L23), end verifier | 94ed88d, 7231b6e |
| T10 | S2, S3 | The picker's result pages (L24): A, «Cambiar» as an outlined PlainButton on every result page; B, the account result page with the hero sheet (×1.38) and a bottom action block («Quitar» destructive outline, «Cambiar»), with its motion | writer H (feat/ux-picker-result), delegated on the context backstop | done (L27) | 0a50f27, f65f01a, merge f07c556 |

## Log

- **L1** (2026-12-12) The request, verbatim:
  - «Sí, apruebo las propuestas con tus dos ajustes» (2026-12-12; the user's approval of proposals 1, 2 and 4, relayed by the parent, «Quick-replies en pantalla de conversación», in «Asistente UX y UI»'s spec, engram 7746).
  - «Sí, apruebo los sonidos» (2026-12-12; through «Asistente UX y UI», engram 7749).
  - «Tic de madera seca, papel lento, notas aprobadas» (2026-12-12; the user's choice after listening on the SM-S918B, through «Asistente UX y UI», engram 7749).
  - «tu tambien trabaja para que terminemos rapido el desarrollo» (2026-12-12; the plan change, said to the parent, «Quick-replies en pantalla de conversación», engram 7742). (assembler's note) The contract's S1 quotes the whole sentence: «Vale, no te veo haciendo nada, tu tambien trabaja para que terminemos rapido el desarrollo».
- **L2** (2026-12-12) Doc created from engram 7742, 7746, 7749, 7754, 7760, 7762, 7817, 7820, 7836, ux-contract.md at feat/ux-contract (14408cb), and main:CLAUDE.md (fc91baf). Routes are planned, with worktrees to be set when the writers launch.
  - (assembler's note) Conflicts marked in the specs, the later source winning: U1.2's cancelled press (abrir-dia SPEC §4); U1.7's breath (7762); U2.6 (7760); U3.4's P1 (7817); U3.1's code length (the contract, 7820, 7836); U3.2's join fields (7836); U3.5's release fingerprint (ux-contract.md L2).
- **L3** (2026-12-12) Updates after the doc was assembled.
  - **Contract refinement, 30432b6** on `feat/ux-contract` (after the rules verifier found no blockers). From the parent, verbatim: "For "New invitation" and "Revoke", delete invites/OLD in the batch only if you read it AND its coupleId == your couple's id. If the old code's invite now belongs to another couple, someone deleted it and made the same code again. Leave that invite alone: the delete would be denied as not yours, and the rules now accept the inviteCode change without it." Engram `odd/ux-block/contract-rules` holds the updated list. The contract branch is now at 30432b6.
  - **The picker storyboard update landed** (Video Studio, S18, T37). It covers selector-cumple/SPEC.md and the kit's `AK.entrarInvitar { layout: "p1" }` and `AK.birthdayPicker { quitar: true }`. It holds:
    - P1 re-measured: the region is 209.4–674.2 dp with the grid and 209.4–335.4 dp with the result. «Invitar» rides 700.2 ↔ 361.4 dp over 400 ms STD.
    - «Invitar» enables as a cut at D1's end (A10) and stays enabled through «Cambiar» (A15).
    - «Quitar» appears only on an anniversary's result. Its motion follows A17, which is an assumption.
    - P4 has «Unirme», as a SPEC note.

    Saved in engram `odd/ux-block/picker-storyboard`.
  - **The two open points the author left; the parent decides** (under the user's delegation, memory `partner-questions-delegated`):
    1. 80 A's «¿En qué mes?» and «¿Qué día?» are not placed by any board, so they stay out.
    2. «Quitar» ships with no undo or confirmation, because no copy exists for either.

    Video Studio was told both and may place the lines.
  - **Conflicts** the assembler marked, all resolved in favour of the later source: U1.2 (the SPEC keeps a cancelled read for the next open), U1.7's breath, U2.6, P1, the 8-character code, the join batch, and the debug-only fingerprint.
  - **Routes, planned:**
    - Four writers launch together once front D's phone pass closes, each in its own git worktree from this branch, because some units touch shared files such as `CalendarScreen.kt`:
      - writer A: T1, then T2 (the day files);
      - writer B: T3, then T5 (the couple and calendar data);
      - writer C: T4 (the picker, new files plus «Tu cuenta»);
      - writer D: T8 (sounds).
    - T6, T7 and T9 follow on the merged result.
    - Each unit gets an independent verifier when its Risk line names an item: T3 and T5 item 1 (stored format), T6 item 5 (ZXing), T7 item 5 (manifest), and T1/T2 item 4.
- **L4** (2026-12-12) Three writers launched together while front D's phone pass runs.
  - Each has its own worktree and branch from e67fca2, with google-services.json copied in.
  - The common rules are in `scratchpad/ux-common.md`. Each writer also has its own brief.
  - Writer A (T1, T2) waits for the phone pass, because it shares the day files with front D.

  | Writer | Tasks | Worktree | Branch | Brief | Surfaces |
  |---|---|---|---|---|---|
  | B | T3, then T5 | `D:/Project/calendario-sorpresas-ux-data` | `feat/ux-data` | `scratchpad/ux-b-brief.md` | Occasions, CalendarCreation, CalendarScreen (special-day, countdown and planning reads only), AlbumGrid, AlbumScreen, `couple/*`, Partner, and their tests |
  | C | T4 | `D:/Project/calendario-sorpresas-ux-picker` | `feat/ux-picker` | `scratchpad/ux-c-brief.md` | the new `ui/picker/*` and its tests, as a self-contained component |
  | D | T8 | `D:/Project/calendario-sorpresas-ux-sounds` | `feat/ux-sounds` | `scratchpad/ux-d-brief.md` | the new `sound/*`, five res/raw OGGs, NoticeSettings, NoticeSoundAction, AccountAction, AccountText, Roulette, RouletteMotion, MediaViews, Ritual, RitualMotion, MainActivity, and their tests |

  - **New task T4b:** wire the picker into «Tu cuenta» («Tu cumpleaños» row, plus the anniversary rows using B's settings functions). It runs on the merged result, with T6.
- **L5** (2026-12-12) Writer D's T8 is done, on `feat/ux-sounds`.
  - **The commits:**
    - d0a5290 `feat(sound): add the app's sound engine behind its switch and gate`. S6 U4.1–U4.3; S7 77 A and 81 A. One SoundPool (4 streams, sonification) with all five loaded at start and an unloaded sound skipped; the gate `soundPlays`; the app-wide `MediaPlaying` set by `MediaViews`' players; `appSounds` on by default; `AppSoundsRow`.
    - 42ddbed `feat(sound): play the roulette's tick and result and the ritual's tear`. U4.4 events 1, 2 and 4, plus U4.5 and U4.6.
    - 28c2422 `feat(account): show the app sounds switch in this phone's notices`, by the parent, inline. `NoticesPage` (`account/AccountPages.kt`) was outside D's surfaces. The row sits under the midnight choices and above the footnote «Solo cambia en este celular: tu pareja elige en el suyo.», which covers both. compileDebugKotlin OK.
  - **Tests:** RED with 49 unresolved references. GREEN: `SoundGateTest` 9, `MediaPlayingTest` 5, `NoticeSettingsTest` 5, `TickSoundTest` 4, `RouletteMotionTest` 20, `HapticsTest` 6. Full run: 659 tests, 0 failures, `assembleDebug` OK.
  - **The OGGs' sha256 match:** fc2d63f8, e082001b, 86d7c653, 76515e70, c3f00c4d.
  - **Departures:**
    1. The sound ticks always use the haptic's below-34 rule of 50 ms (`SegmentTicker(sdk = O)`). On API 34 and up the haptic never skips a crossing; it turns into a "frequent tick" instead.
    2. The ritual has no haptic, so the tear plays at the lift's end, and a touch that already ended the ritual stops it.
    3. "Peg index" is read as the boundary crossed (`crossedPeg`).
    4. The reveal and the pairing are loaded but don't play anywhere yet. They are T9.
  - **Risk:** item 6 (audio timing; the phone checks). No unit verifier: it joins the UX block's feature-end verifier.
- **L6** (2026-12-12) Two spec updates for the picker and «Tu cuenta».
  - **Video Studio's picker update S18 T38** (selector-cumple/SPEC.md; engram `odd/ux-block/picker-storyboard`). It supersedes L3's two open points.
    1. «Quitar» (A17, decided):
       - it deletes the anniversary and closes the anniversary screen back to «Tu cuenta» with abrir-dia's arrow-return fade-through (out 90 ms ACC; in 210 ms DEC from R+90);
       - VIRTUAL_KEY only, no CONFIRM, and no undo or confirmation;
       - the empty grid after «Quitar» is gone.
    2. The step caption (80 A):
       - «¿En qué mes?» on the grid, «¿Qué día?» on the month page, empty on the result (A20);
       - Roboto 14 sp, #6A5B5E, under the question line;
       - a 150 ms crossfade at each step's trigger;
       - a polite live region;
       - it holds during a predictive back (A21).
    3. Re-measured: P1's region starts at 233.4 dp; «Invitar» sits at 724.2–776.2 and 385.4–437.4 dp.
    4. A18: the anniversary screen is titled «Aniversario».
    5. A19: the «Agregar aniversario» row in «Tu cuenta».

    Writer C was told mid-build: the caption is the component's, and so is «Quitar» calling removed(). The question line, the title and the close belong to the screens (T4b and T6).
  - **«Asistente UX y UI», on where the date rows sit (U2.5/U2.6), verbatim:**

    > "Decided: the date rows go at the top of the home list, under the «Tu cuenta y ajustes» heading and before «Avisos». There is no section heading, so no new text. In order:
    > 1. «Tu cumpleaños», with the saved date as secondary text («7 de abril»).
    > 2. One «Aniversario» row per saved anniversary, sorted by month and day, each with its date as secondary text.
    > 3. «Agregar aniversario» (85 A), only while there are fewer than two.
    > Each row opens its page in place, like the other AccountEntry pages. «Quitar» deletes the anniversary and returns to this list (Video Studio's A17, in selector-cumple/SPEC.md)."

    This goes into T4b. According to the assistant, the UX block has no other open points.
- **L7** (2026-12-12) Writer B's T3 and T5 are written, on `feat/ux-data`.
  - **The commits:**
    - 273fecb `feat(calendar): plan calendars from the couple's stored dates, one per month`. Covers S2 and S3:
      - one calendar per builder per month, with the id `<yyyy-MM>-<uid>` (for example "2026-12-<uid>");
      - existence: skip when the id is already in the list, else a `get` from the server;
      - eager creation 12 months ahead;
      - a missing birthday skips no month;
      - 29 February falls on 28 February;
      - specialDayOn and the countdown read the stored dates.
    - 7f460f2 `feat(couple): pair by invite code instead of email`. Covers S4 (U3.1–U3.3, U3.8) and S5 (invites/{CODE}, call sequences 1–5):
      - 8 Crockford base32 characters from SecureRandom, shown K7P4·QX2M; a taken code is redrawn; expired when now >= createdAt + 7 days;
      - the contract's batches, including 30432b6's conditional delete;
      - inviterName = displayName ?: email, with the ID token refreshed when it differs;
      - the join refuses the joiner's own code and a joiner already paired before any write, then withdraws the joiner's pending invitations;
      - `lookUpInvite` returns invalid, missing, expired, own, already paired, or valid;
      - answer 75 A removes invitedEmail, inviterEmail and the email query.
  - **Tests:** MonthRuleTest, CoupleDataTest and InvitesTest are new; CoupleSetupTextTest and AccountTextTest are updated. Full run: 698 tests, 0 failures, BUILD SUCCESSFUL. One test name had a ':' that broke dex; the writer renamed it.
  - **Departures and open points:**
    1. Two phones cannot pair between T5 and T6. P1 is a stopgap that uses `STOPGAP_BIRTHDAY_CHOICES` in CoupleSetup.kt. P2 shows answer 78 A's texts. T6 replaces both.
    2. «Tu pareja: …» in «Tu cuenta» is gone, since 75 A leaves no email to show. `account/Partner.kt` keeps a stub, `loadPartnerEmail(...) = null`, because AccountAction.kt still calls it. The decision is pending.
    3. The seed ids no longer match. The app looks a calendar up by `<yyyy-MM>-<uid>`, but `scripts/cloud.mjs` on the contract branch seeds `christmas-2026-test` and `christmas-2026-test-swapped`. A seeded builder would therefore get a second December calendar. The parent was told so the seed and check:lock can follow.
  - **Assess** (base e67fca2, committed-only, escalated item 1): high, review_due, 17 paths, 1958 lines. RDD is off, so an independent verifier stands in.
  - **Risk:** items 1 (stored shapes), 2 (the invite and join writes under the rules), 3 (shapes the rules, the seed and functions/ read) and 6 (no JVM test reaches the real batches).
  - **Next:** an independent verifier on e67fca2..7f460f2, with the brief at `C:/Users/fuelc/AppData/Local/Temp/claude/s/414259280602/scratchpad/ux-b-verify-brief.md`.
- **L8** (2026-12-12) L7's open point 2 is decided: «Tu pareja: …» stays, backed by a new `memberEmails` map.
  - **«Asistente UX y UI», verbatim in part:** "U3.9 relies on it. With a link that can be forwarded, the inviter's only way to notice that the wrong person joined is to see who their partner is, and after 75 A nothing else shows the inviter who joined (P5 shows only the sheet filling in)." The assistant asked for no new text; the line stays as it is today.
  - **The shape:**
    - the create batch adds `memberEmails: { <me>: token email }`;
    - the join adds `"memberEmails.<me>": token email`;
    - settings updates never touch the map;
    - the rule checks `memberEmails[auth.uid] == auth.token.email` and changes no other entry.
  - **Who does what:**
    - The parent owns the rule and the seed, and was asked. If the parent objects, the line is removed instead.
    - On the app side, «Tu cuenta» reads `memberEmails[partnerUid]` from the couple listener it already has, and the line stays hidden until the partner joins. This goes in a follow-up commit on `feat/ux-data` after the verifier.
- **L9** (2026-12-12) Writer C's T4 is done, writer A is launched, and two branches are merged.
  - **T4, the picker,** is on `feat/ux-picker`, in `ui/picker/`, not wired:
    - 208469f `feat(picker): add the month-day picker's dates, texts and states`
    - 060b4c8 `feat(picker): add the picker's timing table, layout and frames`
    - 66cc164 `feat(picker): follow the storyboard's T38 caption and «Quitar»`
    - 82d6b1a `feat(picker): add the picker's state and its choice sequence`
    - d02b392 `feat(picker): add the month-day picker composable` (`MonthDayPicker`)

    RED and GREEN logs are in `scratchpad/ux-c/`. Final run: 697 tests, 0 failures (636 + 61).
  - **T4's departures:**
    1. **No SharedTransitionLayout.** One moving sheet comes from a pure frame-per-time function with the SPEC's rows, so every row is testable.
    2. **Its own sheet drawing.** The album thumbnail's `MonthSheet` is private to AlbumScreen.kt and tied to a `Calendar`, so the picker draws its own sheet, band and rings at the thumbnail's geometry × 1.6. AlbumScreen is unchanged.
    3. **One placeholder label.** The page's back arrow has no approved copy, so its TalkBack label is the constant `MONTH_PAGE_BACK_LABEL = "Volver a los meses"`. A month sheet reads just the month («abril»).
    4. **Choices the SPEC leaves open:**
       - a back during a page's opening waits for it to land;
       - a back during the circle cancels with no CONFIRM;
       - «Cambiar» during the flight waits;
       - after «Quitar», nothing takes touches.
    5. **The first value is read once.** The picker reads `value` when it first shows, so a screen that loads the saved date later must show the picker after loading (T4b).
    6. **Narrow phones and large fonts.** On a 360 dp phone the day columns are 44 dp, so the touch-target extension has to cover them. At large fonts the caption can overflow its 20 dp line.
  - **Risk:** item 6 (motion, haptics, layout, TalkBack) and item 4 (the choice and back sequencing, covered by `PickerStateTest`). The feature-end verifier covers it.
  - **Merged into `feat/ux-app`:** dfa5196 (`feat/ux-sounds`, T8) and 31483cb (`feat/ux-picker`, T4). The seam run is in progress (`scratchpad/ux-seam1/full.log`).
  - **Writer A, T1 then T2 (U1),** is launched on `feat/ux-open` from 573ace3, worktree `D:/Project/calendario-sorpresas-ux-open`. Brief: `scratchpad/ux-a-brief.md`.
  - **Front D's phone pass** didn't run, because the user was using the phone (front D L120). Its checks join this block's single batched pass, which runs only once the user hands the phone over.
- **L10** (2026-12-12) The parent's three updates.
  1. **memberEmails is approved and is in 3ca0f7a on `feat/ux-contract`** (77 tests, 0 failures, on the emulator). The entry is REQUIRED:
     - The create's keys are exactly memberUids, createdBy, createdAt and memberEmails, plus optional birthdays and inviteCode. memberEmails must be `{ <me>: token email }` and nothing else.
     - The join must add `"memberEmails.<me>": token email`. A join without it is denied (U3.9).
     - Nobody may change or remove another member's entry, or remove their own.
     - A settings update may add or rewrite your own entry with the token email. That fills couples stored earlier; the app doesn't need it.
     - Use FirebaseUser.email.

     Because of this, 7f460f2's create and join would be denied, so the follow-up commit is now required. The verifier was told the contract moved to 3ca0f7a and that this is known and pending.
  2. **Seed ids.**
     - `cloud.mjs` now uses `TEST_MONTH = '2026-12'` and `testCalendarId(builderUid) = ${TEST_MONTH}-${builderUid}`. The Storage paths follow through `testPhotoPath`.
     - The seed writes memberEmails for both members, birthdays --11-03 and --04-07, and anniversaries --07-09 and --12-04.
     - Checked against the app: `calendarId(month, builderUid) = "$month-$builderUid"` (Occasions.kt:126), and `YearMonth.toString()` gives "2026-12". They match.
     - The old christmas-2026-test* calendars stay in the cloud as extras until the user's wipe.
  3. **Front D is merged to main** as a415bea. android/ and functions/ are byte-identical to `feat/almanaque` 723a45c. The 26 phone checks stay in this block's batched pass. Main's worktree is `D:/Project/calendario-sorpresas-main`.
- **L11** (2026-12-12) The seam run, writer B's verifier, and the correction.
  - **The seam run on `feat/ux-app` after the sound and picker merges:** 720 tests, 0 failures, `assembleDebug` OK. That is 636 + 23 + 61.
  - **The verifier on e67fca2..7f460f2, against 3ca0f7a:**
    - S2 MET. S3 NOT MET. S4 and S5 PARTLY MET (pairing waits for T6, and memberEmails was known and pending).
    - Its probes: 14 in scratch; 712 tests, 0 failures.
  - **Blocker 1: no calendar was ever created.**
    - `calendarExists(id)` was a `get(Source.SERVER)` on a calendar that doesn't exist yet. The rule `request.auth.uid in resource.data.memberUids` (rules:246) errors on a null resource, so the get is denied. Every month failed, the failure was swallowed (CalendarRepository.kt:315-321), and both builders were left on «Ya están unidos, pero no se pudieron crear los calendarios.».
    - The contract's own guidance, "check existence with a get", is denied by its own rules.
    - Spot check: rules:246 read at 3ca0f7a.
  - **Advisories, with what was done:**
    1. Offline with an expired token, `getIdToken` could crash «Invitar». Fixed.
    2. inviterName came from the local displayName. It now comes from the token's claims. Fixed.
    3. The withdraw runs before the join. That follows the contract; kept.
    4. Existence was by id only, while S3 says builder + month. Fixed with blocker 1.
    5. Moving a birthday after its calendar exists gives a second birthday calendar within 12 months. Product nuance; kept.
    6. The code input refuses `-`, `.` and Crockford's aliases. Not asked for; kept.
    7. The Partner.kt stub. Replaced.
    8. Special-day marks show late, until the ledger's first snapshot. Kept.
    9. The stopgaps write only shapes the rules accept. OK.
  - **The correction, by the parent, inline:**
    - ca97928 `fix(calendar): decide a month's calendar from the server's list, not a get`. `calendarExists` is gone. `plansToCreate` skips any month the builder's calendars already hold, under any id (S3). The listing is the server's complete list (`verdict.mayWrite`), as at e67fca2.
    - 73c15e6 `feat(couple): store each member's own email and show the partner's`:
      - `memberEmails` on the create and the join (3ca0f7a);
      - `Couple.memberEmails`;
      - «Tu pareja: …» reads `partnerEmailOf(memberEmails, myUid)`;
      - inviterName comes from the token's claims;
      - inviting catches `FirebaseException`.
  - **Tests:**
    - RED: unresolved references and wrong arity (`scratchpad/ux-b-fix/red.log`).
    - GREEN: InvitesTest 27, MonthRuleTest 21, CoupleDataTest 15, AccountTextTest 11.
    - Full run: 700 tests, 0 failures, `assembleDebug` OK.
  - **Next:** one recheck limited to blocker 1, memberEmails and advisories 1 and 2. It is the same verifier.
- **L12** (2026-12-12) The recheck passes, `feat/ux-data` is merged, and writers E and F are launched.
  - **The scoped recheck of ca97928 and 73c15e6** passes all four items, and the diff has no new defect.
    1. Blocker 1 is gone. Nothing in the create path issues a `get`, and creation runs only on the server's complete list (CalendarScreen.kt:276-278).
    2. memberEmails matches 3ca0f7a on the create (Invites.kt:224) and the join (:265), and no other write names it.
    3. Advisories 1 and 2 are fixed.
    4. Its probes: 78 tests in a narrow run, 0 failures.

    Notes for T6:
    - `joinCouple` isn't wired yet, so its screen must catch `FirebaseException`.
    - `ownEmail` throws for an account with no email; a Google account always has one.
  - **The parent fixed the contract doc in 2328808.** ux-contract.md:70 now says that existence comes from the server's complete listing, by builder and month, and to never `get` a calendar that may not exist.
  - **0cc10a4 merges `feat/ux-data`.** The seam run gives 784 tests, 0 failures, and `assembleDebug` OK. That is 720 + 64.
  - **T4b's icon (Video Studio T40, decided by «Asistente UX y UI»):**
    - 24 dp, stroke 1.8, round caps and joins, no fill;
    - in a 24 viewBox: the sheet is a rect at 3.5,3.5, 17 × 17.5, rx 1.5; the band's edge is a line at y 8.5; the rings are bars at y 6, x 7.5–9 and 15–16.5;
    - «Agregar aniversario» adds a «+», 5.5 dp, centred at (12, 14.75).

    This supersedes Video Studio's earlier empty icon slot.
  - **Writer E, T4b:** `feat/ux-account` from 0cc10a4, worktree `D:/Project/calendario-sorpresas-ux-account`, brief `scratchpad/ux-e-brief.md`. It was told the T40 geometry.
  - **Writer F, T6 and T7:** `feat/ux-pair` from 0cc10a4, worktree `D:/Project/calendario-sorpresas-ux-pair`, brief `scratchpad/ux-f-brief.md`. The link host is `calendario-sorpresa.web.app` (contract L3). ZXing core is item 5.
  - **Route:** three writers (A, E, F) run in parallel on disjoint surfaces: surprises/calendar, account, and couple/auth/manifest. That is the Writer trigger's parallelism reason, plus the parent's context backstop.
- **L13** (2026-12-12) Writer A's T1 and T2 are written, on `feat/ux-open`.
  - **Commits:**
    - fc1809c `feat(day): share one read per day from the touch-down` covers U1.1–U1.5 and L115 addition 1.
      - RED: 92 unresolved references.
      - GREEN: DayReadTest 18, DayReadStatesTest 4, AlbumDayReadTest 2, DayOpenTest 11.
    - 7dfb9cf `feat(day): wait for the day's read in a content slot with a skeleton` covers U1.6–U1.12.
      - RED: 57 unresolved references.
      - GREEN: DaySkeletonTimingTest 20, DayArrivalTest 5.
    - Full run: 687 tests, 0 failures. Logs are in `scratchpad/ux-a/`.
  - **CONFIRM and `opened`** now fire at "content in": the later of the landing and the content being in. That moment is one named point, `dayContentIn` in CalendarScreen.kt, where T9 adds the reveal sound. A back before then writes nothing.
  - **Departures:**
    1. CalendarScreen.kt has about 25 more lines than planned: the landing tracker and the new DayScreen arguments.
    2. Builder and album errors now offer «Reintentar», with their existing text.
    3. The challenge proof upload no longer waits for the seen mark.
    4. The read costs one extra document, read in parallel.
    5. The send gate is a wait inside the send.
    6. R is the slot's first composition.
    7. A kept result never expires.
    8. After «Reintentar», a fast failure shows no earlier than the tap + 200 ms.
    9. The skeleton's shapes:
       - CassettePlaceholder with empty text;
       - cards at a fixed 168 dp;
       - photo sizes copied from MediaViews;
       - the album uses message lines.
    10. `StateTile.OPENING` is removed and `StateLine` is now internal.
  - **Finding:** on a first open from the grid, the type isn't known before the read. The type label arrives with the content and moves the slot down, against U1.8 ("nothing shifts"). Proposed fix: reserve the label's line while the type is unknown. It waits for the verifier.
  - **Risk:** items 4, 3 and 6. The independent verifier runs with brief `scratchpad/ux-a-verify-brief.md`.
  - **Front D on main** (front D L121): the phone confirmed that grid taps are dropped during the back's tail. Writer G is fixing it on `fix/back-tail-taps` from a415bea. Its verifier and a phone probe run before the parent merges it. The rest of front D's checks move into this block's post-deploy pass.
  - **Planning the post-deploy pass** (the parent):
    - `npm run seed` writes fresh `2026-12-<uid>` calendars;
    - the rules give no surprise to a day whose midnight has passed, so only the days still ahead get surprises, and one more filled day unlocks per midnight;
    - to have several unopened filled days, seed just before a midnight and run the pass after it, or spread the checks over several days;
    - the phone must be truly idle, with no active call.
- **L14** (2026-12-12) Writer E's T4b is done and merged.
  - **The commit:** c47794f `feat(account): set the birthday and anniversaries from «Tu cuenta»`. It covers S2 U2.5 and S3 ("Where they are set and edited", "Who can edit"), with 80 A, 81 A, 85 A and 86 A.
    - `account/AccountDates.kt` holds the pure part: the rows, their order and texts, which page each opens and how its picker starts, the edits, and the T40 icon geometry as data.
    - `account/AccountDatePages.kt` holds the icon, the rows, the two pages and `DateSaves` (through `saveCoupleSettings`).
    - `AccountRow` gained an icon slot and an optional secondary line, and the existing rows look the same.
    - A choice saves at once (SPEC A14). A failed save shows the existing `SaveFailed(SAVE_FAILED)` line.
    - The dates come from the ledger's existing couple listener.
    - Tests: RED with 252 compile errors; GREEN with AccountDatesTest 26. Full run: 810 tests, 0 failures (784 + 26). The doc's 722 baseline in the brief was stale.
  - **Merged into `feat/ux-app`** as 634a101. The seam run waits for the next merges.
  - **Departures, all accepted as advisories:**
    1. «Quitar»'s close is a fade on the sheet's content, with the SPEC's timings (out 90 ms ACC, in 210 ms DEC from R+90, touches blocked until R+300).
    2. The icons are drawn in code.
    3. A user who isn't paired, including a waiting inviter, sees no date rows. The dates are set in P1 and P4 instead.
    4. A missing birthday shows no secondary text.
    5. Changing an anniversary to the other one's date merges them.
    6. If the partner adds a second anniversary while «Agregar aniversario» is open, the save is refused with the generic connection line. This is rare.
    7. After a failed save, the picker keeps showing the unsaved choice. The page's own date goes back to the stored one.
    8. `DateSaves` lives in AccountAction, under the day's host, not above it. A rejection that arrives after a day opened goes unreported, but the listener restores the row.
  - **Risk:**
    - item 1: the anniversaries are written as a whole list, so the last write wins (accepted by S3), and a phone with a stale list can drop the partner's newer date;
    - item 4: the order of the writes;
    - item 6: the phone checks.

    Verification joins the feature-end verifier (the same rule as T8), because the write path (`saveCoupleSettings`) was already verified in L12. The phone checks are listed in the writer's report: the rows and icons, the pages, the sheet layout, the back paths, «Quitar»'s fade-through, TalkBack, a rejected save, and two phones.
- **L15** (2026-12-12) The verifier on fc1809c..7dfb9cf found one blocker. Writer A has the correction batch.
  - **Verdicts:**
    - MET: U1.1, U1.2, U1.4, U1.5, U1.7, U1.9, U1.10, U1.11, U1.12.
    - PARTLY MET: U1.3 (B1, and the builder's editable days, which aren't cached across dispose), U1.6 (the type label arrives late on a first open from the grid, as it already did at the baseline), U1.8 (the approximate shapes).
    - Front D's L119 guarantees hold. The deferred tap's touch-down read is reachable only once `fix/back-tail-taps` lands.
    - Run: 694 tests, 0 failures (687 plus 7 probes). Evidence is in `scratchpad/ux-a-verify/`.
  - **B1:** a cancelled tap's unclaimed result is served stale on the next open, however old it is, because `prefetch`/`open` start no read (DayRead.kt:134-145). At 573ace3 every open read fresh.
    - **Decision:** keep an unclaimed result for 30 s from the end of its read. After that, read fresh behind the skeleton, never show the old value and then refresh it.
  - **Advisories in the same batch:**
    - Reserve the type label's line while the type is unknown, and fade the label in with the content's crossfade. This closes the writer's finding and keeps U1.8.
    - Offline, the album day stays readable when only a mark read fails (P5 regression).
    - Hold CONFIRM during an uncommitted predictive back, and fire it on cancel if the content is in. If that isn't a small change, writer A reports instead.
    - Fix the whitespace nit at CalendarScreen.kt:1964.
  - **Accepted:**
    - the builder's editable days are not cached;
    - the builder refused by the rules shows the error row in the album (P4), which the rules never cause;
    - the reads start in `remember`;
    - the cache has no size bound.
  - **Next:** a recheck limited to B1 and the batch, by a fresh verifier. Then the merge into `feat/ux-app`.
- **L16** (2026-12-12) Writer F's T6 and T7 are written on `feat/ux-pair`.
  - **Commits:**
    - 17c1d2c `feat(couple): build and read invite links, and encode the invite's QR`. InviteLinkTest 11, InviteQrTest 5.
    - b4754da `feat(couple): add the pairing screens' states and texts`. PairingStatesTest 18, PairingTextTest 8.
    - 5b7e329 `feat(couple): pair by link, QR and code on screens P1-P5`. Compiles; no JVM test.
    - b8f24a6 `feat(app): open invite links and keep their code through sign-in`. LoginPageTest 4/4. Its two new cases weren't seen failing first.
    - Full run: 828 tests, 0 failures (784 + 44). The QR uses ZXing core 3.5.4, EC M, with a 4-module quiet zone.
  - **Departures:**
    - three placeholder texts, and the login line «Tengo una invitación»;
    - reused strings: «Invitando…», «Listo», STATUS_FAILED;
    - P5 on front D's `PairingPages`, with the writer's own 300/400/2000 ms timing;
    - P3 checks the code by itself at 8 characters and accepts a pasted link;
    - no visible back arrows;
    - `launchMode="singleTop"`;
    - the link's code reaches CoupleSetup through a CompositionLocal from MainActivity;
    - paired users get a dialog from `PairedInviteLink`.
  - **Risk:** item 5 (ZXing, the manifest), item 2 (the writes go only through writer B's functions), item 6, and possibly item 3 (`PairingPages.partnerFill`, `BirthdayChoice` removed). The independent verifier is running (`scratchpad/ux-f-verify-brief.md`).
  - **Texts 87–90 go to the parent, who decides new text** («Asistente UX y UI»). They stay placeholders until then. The assistant recommends:
    - 87: «Esta invitación ya no sirve.»
    - 88: «Ya tienes pareja en la app.»
    - 89: «No se pudo comprobar el código. Revisa tu conexión e inténtalo de nuevo.»
    - 90 (the login line): «Entra para aceptar la invitación.»
  - **P5's motion** was asked of Video Studio. The design intent: on both phones the partner's dashed sheet fills in, then CONFIRM plus the 3-note chime when the fill completes, then on to the calendar. Copy «Asistente UX y UI» on the answer.
  - **Front D's fix:** writer G committed 8b193ba `fix(app): let the grid take taps while a day goes home` on `fix/back-tail-taps`.
    - A pure `stageTouch(stage, to)` decides the routing: a day going home passes touches through a non-consuming shield.
    - The host is now two AnimatedContents on one transition, so the days' layer can share touches with the page's layer. Reason: Compose 1.13.1 reads `sharePointerInputWithSiblings` only on the hit child layout's own chain.
    - Tests: StageTouchTest 7. Full run: 643 tests, 0 failures.
    - An independent verifier is running (`scratchpad/tailtaps-verify-brief.md`). The phone probe comes after it.
- **L17** (2026-12-12) The parent decided answers 87–90 on the user's delegation, taking UX's recommendation on each. They are recorded in main's CLAUDE.md, fcb8f7f. Verbatim:
  - 87 (P2, the code no longer works): «Esta invitación ya no sirve.»
  - 88 (already in a couple, closed with «Listo»): «Ya tienes pareja en la app.»
  - 89 (P3 offline, with «Reintentar»): «No se pudo comprobar el código. Revisa tu conexión e inténtalo de nuevo.»
  - 90 (the login line when a link brought a code): «Entra para aceptar la invitación.»

  These texts extend S7. They replace F's three `*_PLACEHOLDER` constants and the login line «Tengo una invitación». «Tengo una invitación» stays as P3's button on the unpaired home (79 A). The change goes into F's correction batch, after its verifier.
- **L18** (2026-12-12) Video Studio wrote P5's spec: `D:/Project/hyperframes-lab/video-studio/projects/calendario-sorpresas/storyboards/almanaque/emparejar/SPEC.md`. The board is copied to `.../almanaque/_ref/Entrar-Espera.dc.html`. «Asistente UX y UI» was copied.
  - **Timeline.** t0 is the moment the paired state reaches the screen. All steps use STD, DEC and ACC.
    - J1 (inviter only): the waiting copy fades out, 90 ms ACC.
    - J2: the partner's sheet fills in over 300 ms STD, its outline goes from dashed to solid, its opacity from 0.85 to 1, and it stays tilted +2°.
    - J3 (t0+100): the number fills in #B3123A and the caps turn #6A5B5E, over 200 ms STD.
    - J4 (t0+300): CONFIRM fires, together with the chime's first note. This is T9's point. The chime's B5 comes at +385 and its E6 at +470.
    - J5 (t0+300): «¡Ya están juntos!» fades in over 210 ms DEC, in the place of the board's heading (Alfa Slab 24, left-aligned), as a polite live region.
    - J6: hold.
    - J7 (t0+2000): a fade-through to the calendar, out 90 ms ACC, in 210 ms DEC from +90.
    - «Quitar animaciones»: everything cuts at t0, CONFIRM and the chime fire then, and the calendar comes at t0+1700.
  - **Compared with writer F's build:**
    - kept: the 300 ms fill, CONFIRM at the fill's end, and the 2 s total;
    - changed: the words, from a 400 ms fade to 210 ms DEC at the landing;
    - new: J1 and the cut when animation is off.
  - **Assumptions, for «Asistente UX y UI» to confirm:**
    - A1: a back during the hold starts J7 at once.
    - A2: when the app is in the background, t0 is the next resume, and P5 plays once.
    - A3: the joiner's phone shows the same pair with the sides swapped. It enters from P4 through the fade-through, with no J1.
  - **Where this goes:** F's correction batch builds the motion; T9 adds the chime at J4.
- **L19** (2026-12-12) Writer A's correction batch is committed as 548efbb on `feat/ux-open`. It covers B1 and advisories 1, 2b, 6 and 7. The full run gives 699 tests and 0 failures, and assembleDebug succeeds. The scoped recheck is with the same verifier.
  - **B1.** An unclaimed result is kept for 30 s from the end of its read, timed with `SystemClock.elapsedRealtime`. After that, the next touch-down or open reads fresh behind the skeleton.
  - **Advisory 1.** The type label's line is reserved while it is unknown, and the label fades in over 200 ms with the content.
  - **Advisory 2b.** The album shows the day with its mark unknown when only the mark read fails.
  - **Advisory 6.** CONFIRM is held during an uncommitted predictive back. It fires on cancel and stays silent on commit.
  - **Advisory 7.** Fixed.
  - **Beyond the batch:**
    - «Reintentar» reads from nothing.
    - A refresh without its mark never replaces content that has one.
  - **Phone checks added to the batched pass:**
    - reopening after more than 30 s, including with the screen off;
    - the reserved type line;
    - predictive back, both cancel and commit;
    - the album offline.
- **L20** (2026-12-12) «Asistente UX y UI» decided P5-A1 to A3, and Video Studio updated the emparejar SPEC with them. The timing J1–J7 is unchanged, and UX has closed P5.
  - **A1, accepted.** A back during the hold starts J7 at once. A back in the 300 ms before the landing cuts the fill to its end and starts J7, with no CONFIRM and no chime. UX's reasoning: "Pressing back that fast means "skip", so it shouldn't play the celebration."
  - **A2, accepted with a persistence rule.** A local seen flag is kept per couple id.
    - P5 plays only while the flag is unset. It sets the flag at t0 and never plays again, even after process death.
    - If the pairing completes while the inviter's app is in the background, t0 is the next resume or cold start.
    - The J4 chime still goes through U4's play gate (RINGER_MODE_NORMAL and the app switch).
  - **A3, changed.** Both phones show the same scene: the inviter's «7 / ABRIL» solid on the left, the joiner's «3 / NOVIEMBRE» on the right, filling in.
    - On the joiner's phone, the sheet that fills is their own, with the date they just picked on P4.
    - The joiner enters P5 from P4 after «Unirme» through the fade-through (out 90 ACC, in 210 DEC from +90).
    - On that phone, t0 is P5 at rest with their sheet dashed, and there is no J1.
  - **Where this goes:** writer F's correction batch, with L17's texts and L18's timeline.
- **L21** (2026-12-12) Writer A's scoped recheck on 548efbb. T1 and T2 are done and merged into `feat/ux-app` as f113c73. The seam run there gives 873 tests and 0 failures.
  - **Fixed:** B1 and advisories 1, 2b, 6 and 7. CONFIRM can't fire twice, because `markOpened` holds it to one per first open. Neither of the writer's two extra changes alters existing behaviour.
  - **New blocker B2, caused by advisory 1's fix.** On a first open from the grid of a day with no type, the held line went `Pending` → `None` when the read landed. The row collapsed and the caps line dropped about 24 dp.
    - The correction bounds give a new finding no second batch. The jump is cosmetic and contradicts U1.8, so I fixed it inline: 1bbf691 `fix(day): keep the held type row when the read finds no type`.
    - Once held, the row stays for the rest of the open. A day the grid already shows as left empty (`knownEmpty`) never holds it. The feature-end verifier covers it.
  - **New advisories, accepted.** Both matter mostly offline.
    1. A cancelled tap's read that came back without its mark is kept for 30 s and served to the next open as the error row.
    2. A revisit of a day last read without its mark can start on that error row while the refresh is in flight.
  - **T9, reveal half:** 94ed88d `feat(sound): play the reveal note with the first open's CONFIRM`. `cueFirstOpen` in DayDestination.kt runs CONFIRM and then `AppSound.REVEAL` on the open that `landingConfirms`. A later open and the builder's day are silent. The run gives 875 tests and 0 failures. RED and GREEN are in `scratchpad/t9/`.
  - **Front D:** writer G's verifier found no blockers on 8b193ba (643/0). The parent merged it to main as b0705dd. Its four advisories and phone checks 1–10 join the batched pass.
- **L22** (2026-12-12) Writer F's verifier on 0cc10a4..b8f24a6 found one blocker; every other item is MET.
  - **B1.** P3 refuses the app's own share message: `codeFieldText` returns `¿ARMAMOS`.
  - **The correction batch sent to writer F:**
    - B1, also accepting `-` as a separator;
    - L17's texts 87–90;
    - P5's motion per L18 and L20, with one named J4 point for T9's chime;
    - holding back and new-link intake while «Unirme» is in flight (advisory 1);
    - restoring P2 from the cache when offline (advisory 7, a changed behaviour);
    - saving the page and code across a rotation if it stays small (advisory 6).
  - **Kept for the phone pass:**
    - the strict `java.net.URI` query parsing;
    - no visual cue while P3 checks or P4 joins;
    - `singleTop` with a sender that starts without NEW_TASK;
    - QR legibility;
    - departures 4 and 7 against the boards.
- **L23** (2026-12-13) Writer F's correction batch is committed as 8cc489c: B1, texts 87–90, P5 J1–J7 with A1–A3, and advisories 1, 6 and 7. The writer's run gives 852 tests and 0 failures.
  - **Departure.** It added `readCachedInvite` to CoupleRepository.kt, a cache-only read, for advisory 7. I accept it.
  - **Scoped recheck, 859/0 with 7 probes:** B1, advisory 7 and advisory 1 are FIXED. There are no blockers and no regressions in U3.1–U3.9 or S5.
  - **New advisories, for the phone pass:**
    - N1: offline, «Unirme» holds back until the connection returns, because a batch commit waits for the server, and nothing on screen says why.
    - N2: a rotation during the join can show «Ya tienes pareja en la app.» until the calendars arrive.
    - N3: the «código» match takes the next 8 letters of ordinary words and misses «código:».
    - N4: CoupleRepository.kt gained a read.
  - **Merged** into `feat/ux-app` as 40cf5bf.
  - **The writer reported two points back:**
    - CalendarScreen swapped CoupleSetup out once the partner's calendars showed, which cut P5 and dropped the cold-start P5.
    - J7's calendar fade-in is CalendarScreen's switch, which is a cut.
  - **7231b6e, written inline:**
    - P5's landing (J4) now gives CONFIRM and then `AppSound.PAIRING` (`togetherLanded(confirm, chime)`). This completes T9.
    - CalendarScreen keeps the pairing screen up while `holdsPairingScreen(due, held, released)` holds:
      - `due` is `PairedMoments.playsOnStart` for the ledger's couple;
      - `held` is set at P5's t0 through CoupleSetup's new `onMoment`;
      - `released` is set at onPaired, or when CoupleSetup can't load over calendars that already show (`onUnavailable`).
    - Under the hold, the page's ritual and the waiting sheet wait, and the page doesn't scroll.
    - The run gives 952 tests and 0 failures. RED and GREEN are in `scratchpad/t9/red-chime.log` and `green-chime.log`.
  - **J7's calendar fade-in stays a cut, as a departure.** onPaired has to reload so the calendars get created, so «Cargando…» comes between P5's fade-out and the calendar. This goes to the phone pass and to UX.
  - **The parent's contract note (b929971):** the rules compare `memberEmails[uid]` with the token's email case-sensitively. `ownEmail` writes `FirebaseUser.email` exactly, so nothing changes.
  - **The feature-end verifier** is launched on 7231b6e. Its brief is `scratchpad/ux-end-verify-brief.md`, and it covers T4, T4b, T8, 8cc489c's P5 and texts, 1bbf691, 94ed88d, 7231b6e and the seams.
- **L24** (2026-12-13) The user's feedback on the picker's result pages, relayed by the parent. Verbatim: «no me gusta esos botones asi de simples que ni parecen botones sino texto con hipervinculo, y ademas hay demasiado espacio en la pantalla … deberia quedar impecable toda la pp».
  - **The spec.** «Asistente UX y UI» sent it the same day. It is kept verbatim in writer H's brief (`scratchpad/ux-h-brief.md`).
    - **A: every result page (P1, P4, account).** «Cambiar» becomes an outlined PlainButton (a 1 dp muted border at 55 %, radius 6, ink text in Roboto 500 15 sp, 48 dp tall), with a bounded ripple and the VIRTUAL_KEY haptic kept.
    - **B: the account result pages only.**
      - A hero sheet at ×1.38 (246×163, band 19, number 80 sp, ring 127×108), centred between the title and the action block.
      - A bottom action block: 20 dp margins, 24 dp above the nav inset.
      - The birthday page has «Cambiar».
      - The anniversary page has «Quitar» as a destructive outline with the armar_remove icon, then a 12 dp gap, then «Cambiar».
      - Motion: M2 from the hero bounds, with the block fading out in 90 ms. At D3 the block fades in at +100 over 300 ms. Scale 0 cuts.
  - **Route.** Writer H, on a new branch `feat/ux-picker-result` from 758426e, in worktree `D:/Project/calendario-sorpresas-ux-result`.
    - It is delegated on the context backstop: this parent session is long, and B needs the whole picker read.
    - It lands in the phone pass's APK if it returns before the deploy.
    - UX's full-app audit follows the pass as one correction batch.
- **L25** (2026-12-13) The feature-end verifier on 7231b6e found two blockers. The full suite there gives 952 tests and 0 failures.
  - **Verdicts:** S1, S2, S3, S5, S7 and S8 MET. S4 is PARTLY MET (P5's J7 cut, the join gap, B1), and S6 U4.6 is NOT MET (B2). All seven merges are tree-identical to a clean `git merge-tree` of their parents.
  - **B1, caused by 7231b6e.** While P5 held the pairing screen over existing calendars, the page's motion started unseen and recorded today's ritual. The calendar then showed at rest after P5.
  - **B2, caused by T8.** With «Quitar animaciones» the tear never sounded, because the ritual doesn't run.
  - **The correction batch, inline: 7027e0b.**
    - `motionReady(pairingHeld)`.
    - The motion reads the ritual as of t = 0 (`currentRitual`).
    - `tearsAtCut` in RitualMotion.kt sounds the tear at the cut when animations are off.
    - Under the hold, the header is pairing's (advisory 3).
    - The stale sound comments are fixed (advisory 9).
    - RED and GREEN are in `scratchpad/t9/red-end.log` and `green-end.log`. The run gives 954 tests and 0 failures.
  - **Scoped recheck:** with the same verifier.
  - **Advisories accepted for the phone pass or for UX's audit:**
    1. P1's day columns fall under 48 dp below about 396 dp of width, and P1 and P5 have 24 dp margins against the board's 20.
    2. Re-tapping the saved day after «Cambiar» redraws its circle and gives CONFIRM again.
    3. `momentReleased` isn't reset within a session.
    4. Joiner's P5 has a blank gap on a slow couple read.
    5. A CoupleSetup load error before any calendar exists needs one «Reintentar» once calendars arrive.
    6. With animations off, the roulette's jump may give one tick at the stop.
    7. A rotation during P5 cuts it.
    8. No unit test covers the tear's timing.
  - **The verifier's 13 phone checks** join the batched pass. Its report is the source for the pass brief.
- **L26** (2026-12-13) The scoped recheck of 7027e0b found B1 and B2 FIXED, the header under the hold and the comments FIXED, and nothing changed when P5 holds nothing. It caused no new blocker. Its narrow run gives 48 tests and 0 failures.
  - **New advisory, accepted:** the cut tear and the animated ritual check animations at different moments (ritual build vs t = 0). Switching «Quitar animaciones» in that gap of up to about 1.5 s can give two tears or none. It is rare and only cosmetic, so it stays as it is.
  - **Phone checks added to the pass:** with «Quitar animaciones» on, a first open of the day sounds one tear at the cut; after P5 on a resume or cold start, today's ritual tears on the calendar.
  - **Plan change from the parent, verbatim:** "Change of plan: build the K1–K12 batch BEFORE the phone pass, not after it." … "So "ready for the phone pass" means: the recheck is clean; T10 is merged; the K1–K12 batch with texts 91–100 is merged; one scoped verifier has run over the batch." The batch is tracked in `odd/tasks/ux-audit.md`.
- **L27** (2026-12-13) Writer H finished T10 in two commits, 0a50f27 (A) and f65f01a (B). Its full run gives 971 tests and 0 failures, and assembleDebug builds. It is merged as f07c556.
  - **Contrast correction:** borders are at 100 %. Through `PlainButton` this also reaches the three «Cancelar» buttons: sign-out, the ledger page and «Sí, ya me pagó».
  - **Departures accepted:**
    1. The hero page has a fixed height inside «Tu cuenta»'s scrolling column.
    2. On phones under about 730 dp, the buttons may need a scroll.
    3. The picker imports PlainButton's look tokens from `account/`. The audit's A1 folds them into the button set.
    4. The sheet's corners and rings aren't scaled, and the 80 number is in dp.
    5. The anniversary's inline variant goes unused.
  - **Departure handed on:** the save-failure line under the action block goes to the audit's A2, under F5: the status sits above the pinned block.
  - **Main merged:** main 033be0a (the contract, deployed) is merged as 22efdff. Nothing in `android/` changed.
