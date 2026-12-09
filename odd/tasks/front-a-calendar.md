# Front A: calendar

Objective: front A of the working agreement in `CLAUDE.md`: the calendar screen, both calendars of each user, the occasions and their special days.
Branch: `feat/calendar` (worktree `../calendario-sorpresas-a`). Delivery: the parent merges each task into `main` once it works and brings the other fronts up to date.
Test runner: Gradle from `android/` (`./gradlew :app:assembleDebug`, `:app:testDebugUnitTest`); the lock is proven with `npm run check:lock` against the cloud, only with the user's OK.

## Specs

- **S1** Front A, verbatim from the working agreement: "A, calendar: a month grid of 28 to 31 days, the lock until midnight of each day, a countdown per occasion, both calendars of each user, the special days."
- **S2** Requirement 3, verbatim: "es todo el mes" (14): "si es diciembre 31 días, si es febrero 28 o 29 días, si es noviembre 30 días" (4).
- **S3** Requirement 5: locked until its date; each day opens "a las 12 de la noche" (13). The lock stays in `firestore.rules` with the server clock; the check in the UI is cosmetic ("never move the lock to the client").
- **S4** Requirement 1: "Ambos se preparan uno al otro" (1), except "Meses de cumpleaños solo arma el creador y no el receptor, en las otras fechas deben ser ambos (receptor y creador)" (21). Interpretation (`CLAUDE.md`): a birthday month has one calendar, built for the person whose birthday it is; every other occasion month has two.
- **S5** The special days (20), verbatim: "3 noviembre su cumpleaños", "7 abril mi cumpleaños", "14 febrero san valentin", "24 diciembre navidad", "4 diciembre aniversario", "9 julio aniversario". Interpretation (`CLAUDE.md`): "su" is the developer and "mi" is the partner; December holds two special days (the 4th and the 24th) in one calendar.
- **S6** Two users only: "solo para nosotros dos por ahora". Do not design for many users, but do not close that door.
- **S7** Seam for front C: requirement 8, "quien arma es quien elige el color" (18). The calendar model carries the builder's colors as an optional `palette` field (a palette id string); front C owns the palettes and the picker.

Later, not in T1-T2: requirement 11, "Queda como álbum de recuerdos" (25), and the X count of requirement 10 (the amount is still open with the partner).

## Tasks

| ID | Specs | Route | Status | Commit / evidence |
|---|---|---|---|---|
| T1 | S1, S2, S3, S5, S7 | delegated (writer A; three parallel fronts) | done | `0b551f6` feat(calendar), `bf0ecae` feat(seed); `:app:assembleDebug` BUILD SUCCESSFUL, `node --check` OK on the 3 scripts; seed and `check:lock` not run (need the user's OK); see L3 |
| T2 | S4, S6 | delegated (writer A) | done | `d98d6a6` feat(rules) (rules + check-lock + seed), `d4e8a62` feat(calendar) (midnight + unit test), `1a3db85` feat(calendar) (pairing + creation); `:app:assembleDebug` and `:app:testDebugUnitTest` BUILD SUCCESSFUL (4/4 tests), `node --check` OK on the 3 scripts; rules not deployed, seed and `check:lock` not run (need the user's OK); see L5 |
| T3 | S1 (album, X count) | pending | waiting for the partner's answer on the X amount | |

- **T1**: both calendars of the signed-in user with a switch between "El que armo" and "El que abro"; the whole-month grid (28 to 31 days, aligned to weekdays, special days marked); a countdown per occasion; `palette` read into the `Calendar` model; the seed loads the whole test month and a second calendar with swapped roles.
- **T2**: pairing the two users and creating each occasion's calendars in the app (birthday months: one calendar), with each day's `unlockAt` at local midnight in the calendar's stored time zone. Changes `firestore.rules`: independent verifier and an extended `check-lock.mjs`.

## Log

- **L1** (2026-12-08) User request, verbatim: "Siguiente: los tres frentes en paralelo, como dice el acuerdo de trabajo de CLAUDE.md: - A, calendario. B, sorpresas, con los puntos 1 y 3 de IA. C, aspecto y avisos, con el punto 2 de IA. - Un worktree y una rama por frente, y un subagente por frente. Integra en main cuando cada frente funcione y pon al día a los demás. [...] Reglas: pregúntame solo las decisiones que son mías, de a una y con tu propuesta. Las técnicas las tomas tú y me las cuentas en una línea. Tests, los mínimos: lo que hay que probar es el candado. Desplegar, sembrar o correr check:lock necesita mi OK."
- **L2** (2026-12-08) Plan approved by the user ("Si"). Parent decisions: pairing by the partner's Google email (the other joins on sign-in, no codes); midnight computed in the time zone stored on the calendar at creation; front B owns `SurpriseDialog` and front C owns the sign-out button and the palettes, so this front keeps each of them as a single call site in `CalendarScreen.kt`.
- **L3** (2026-12-08) T1 done by writer A. Decisions, one line each:
  - `CalendarRepository.kt`: `loadUserCalendars` keeps `whereArrayContains("memberUids", uid)` and splits by `builderUid` into `building`/`opening`; `loadShownCalendars` picks one calendar per role and loads both months in parallel; errors still surface as `FirebaseFirestoreException`.
  - `Calendar` gains `targetDate` (a calendar without it is skipped with a log line: no month to draw), `timeZone: ZoneId` (stored IANA id; missing or unknown falls back to the phone's zone) and `palette: String?` (read only, front C).
  - Per role, the calendar shown is the earliest whose month has not ended in its zone, else the latest; browsing older ones is the album (T3).
  - `CalendarMonth.kt`: `monthDays` builds every day of the month of `targetDate` in the calendar's zone; a day without a day document gets local midnight of its date there as a cosmetic `unlockAt`; day ids via `dayId(n)` ("01".."31").
  - Grid: `LazyVerticalGrid(GridCells.Fixed(7))` with the weekday header (L M X J V S D, full names for screen readers), leading blanks and the days as items of the same grid, so alignment is exact.
  - Switch: Material3 `SingleChoiceSegmentedButtonRow` (API checked with Context7), shown only when the user has both roles; "El que abro" is the default.
  - Countdown (`Occasions.kt`): whole calendar days between today and `targetDate` in the calendar's zone: "Faltan N días para X", "Falta 1 día para X", "¡Hoy es X!", nothing after the date; unknown occasion reads "el gran día".
  - Occasion ids: `christmas`, `valentines`, `anniversary`, `birthday`; the six special days are keyed by month and day, so the December calendar marks both the 4th and the 24th.
  - Special-day tiles: a star, a 2 dp border in `colorScheme.tertiary`, and the occasion name in the content description ("Día 24, Navidad, cerrado").
  - A per-minute clock (`produceState`) replaces the once-per-visit `now`, so the countdown and the cosmetic lock follow midnight with the screen open.
  - Colors: the tiles use `colorScheme.surfaceVariant`/`onSurfaceVariant` instead of the `Locked`/`Muted` constants, so front C's palette reaches them; no new hardcoded colors.
  - Seams: one `SurpriseDialog` call site, fed from `OpenDay(calendarId, day, isBuilder)`, so `day.unlockAt` and `isBuilder` are at hand; the sign-out stays one `TextButton("Salir")` in `Header`.
  - Seed: both calendars cover December 2026 with 31 day docs and store the seeding machine's zone (`Intl` resolved zone, the same one `new Date(y, m, d)` uses); `TEST_CALENDAR_ID` has surprises on days 1-24 and empty days 25-31; `TEST_SWAPPED_CALENDAR_ID` (`christmas-2026-test-swapped`) is built by the test recipient for the test builder, with surprises on days 1, 4, 8, 15 and 24; each calendar is written signed in as its builder.
  - `check-lock.mjs`: picks its open and locked days only among days 1 to `TEST_LAST_SURPRISE_DAY` (24); otherwise, from Dec 25 on, it could pick an empty day and pass because the surprise document is missing, not because of the lock.
  - No unit test: the only Kotlin unlock logic is the cosmetic midnight of a day without a document (one `java.time` call); the app has no test dependency, and adding JUnit means editing `android/app/build.gradle.kts`, outside this task's surface.
  - Checks: `./gradlew :app:assembleDebug` BUILD SUCCESSFUL (only the known `PasswordVisualTransformation` deprecation warning); `node --check` OK on `seed.mjs`, `cloud.mjs`, `check-lock.mjs`. Not run (need the user's OK): `npm run seed`, `npm run check:lock`, the app on a phone.
  - Seams left for front B: a recipient tapping an open day without a surprise gets "Todavía no..." (the rules deny a missing document), and the builder tapping an empty day gets the dialog's error; front B's filling flow replaces both.
  - Next: with the user's OK, `npm run seed` then `npm run check:lock`; open product questions are in the writer's report (Christmas date 24 vs 25 for the countdown; a countdown to the 4 December anniversary inside the December calendar).
- **L4** (2026-12-08) The user's answer on the Christmas countdown date, verbatim: "El 24". Christmas `targetDate` is the 24th (`CHRISTMAS_DATE` in `Occasions.kt`, `CHRISTMAS_DAY` in `scripts/cloud.mjs`), no longer an assumption.
- **L5** (2026-12-08) T2 done by writer A. Decisions, one line each:
  - Pairing model: `couples/{coupleId}` with `memberUids`, `createdBy`, `inviterEmail`, `invitedEmail` (lowercase), `inviterBirthday`, `createdAt`; one couple per user is kept by the app, two members at most by the rules.
  - The invitee confirms with one tap ("Unirme") after seeing the inviter's email, instead of joining silently on sign-in: any signed-in account that knows the partner's email can create an invitation, and a silent join would accept it.
  - An invitation to the user comes before their own pending one, so two people who invited each other end up in one couple; joining withdraws the user's own pending invitations.
  - The inviter's screen listens to the couple document (`addSnapshotListener`) and moves on when the partner joins; "Cambiar el correo" deletes the pending invitation.
  - Birthday mapping: the inviter picks their own birthday of the two ("3 de noviembre" / "7 de abril", no default) on the invite form; it is stored as `inviterBirthday` (`MonthDay` text, `--11-03`), and the one who joins has the other. The seed's test builder is the inviter with `--11-03`.
  - Rules: the invitee proves the address with `email_verified`; the Email/Password test accounts (unverifiable `@example.com`, RFC 2606) are the one exception and can only claim an invitation to their own address. A couple's creator must write their token email as `inviterEmail`.
  - Rules: calendar create also needs `coupleId` naming a complete couple of exactly the builder and the recipient (`isCoupleOf`, one `get`). Update, delete, days and surprises are untouched; the couples block sits before the calendars block to stay clear of front B's edits.
  - Creation: on each load, a paired user's app creates the missing calendars they build for the next time each occasion month comes (Christmas, Valentine's Day, the July anniversary, and the partner's birthday); "missing" means no calendar of the same occasion and month, whatever its id, so the seeded test calendars count. New ids are `<occasion>-<year>-<builderUid>`; writes use merge so a palette survives a rerun.
  - Each new calendar stores the builder's zone at creation (`ZoneId.systemDefault()`), `targetDate` at local midnight of the occasion date, and every day document with `unlockAt` from `monthOpenings` (local midnight there).
  - The calendar is written first and awaited, then its days (individual writes, one rules `get` each): the days rule reads the calendar, which a batch with it could not see. A creation cut short is repaired when the builder's calendar is shown: missing day documents are written then.
  - Creation and repair never block the load: a Firestore failure is logged and the existing calendars still show; a paired user left without calendars sees "Ya están unidos, pero no se pudieron crear los calendarios." with "Reintentar".
  - `CalendarScreen.kt`: the pairing call site plus a `reloads` key on the load effect (two lines outside the call site: a reload after pairing needs it).
  - Test: `MonthOpeningsTest` (JUnit 4.13.2, `testImplementation`) covers month lengths (31, 30, 28), leap February 2028, Madrid and Lima midnights, and the switch to summer time. Written after `monthOpenings`; its power was checked by making `opensAt` use UTC: 3 of 4 tests failed, then the code was restored.
  - Checks: `./gradlew :app:assembleDebug :app:testDebugUnitTest` BUILD SUCCESSFUL, 4 tests, 0 failures (only the known `PasswordVisualTransformation` warning); `node --check` OK on `seed.mjs`, `cloud.mjs`, `check-lock.mjs`. Not run (need the user's OK): `firebase deploy --only firestore:rules`, `npm run seed`, `npm run check:lock`, the app on a phone. The rules syntax is only validated by the deploy.
  - Order for the cloud: deploy the rules first (the app and the seed need the `couples` block), then the seed, then `check:lock`, then the app.
  - Risk: items 2 and 3 (the security rules, and the calendar create contract: a calendar now needs `coupleId`). Independent verifier per the T2 plan.
- L6 (2026-12-08, merge of main `762467d`, front B T1, into `feat/calendar`): the coordinator asked "merge main (762467d) into feat/calendar and reconcile the conflicts, so the verifier can review the merged rules."
  - Textual conflicts: `scripts/check-lock.mjs` and `README.md`. `firestore.rules` and `CalendarScreen.kt` merged on their own and were checked by hand: front B's surprises block (read lock, `hasKnownType`, the update that keeps a stored type) and its `opens/{dayId}` block are unchanged; the couples block and the calendar create rule are front A's; the screen keeps front B's `SurpriseDialog` call (`unlockAt`, `isBuilder`, `isSpecialDay`) next to the pairing call site and the `reloads` key.
  - `check-lock.mjs`: one sign-in pass (signed out, recipient, builder, recipient, builder for cleanup) through `signInAs`. Front B's checks keep their meaning (`withSurprise` filter, seen mark, reactions with the ñ, 100-emoji and family-emoji probes and the 200 maximum, builder identity, type change); the pairing and creation checks use front B's `expectWrite`, so an unexpected error counts as a failure; the temporary documents are still deleted at the end.
  - `README.md`: one `check:lock` list (lock, seen mark and reactions, type, pairing, creation) and one data model table with `couples` and `opens`.
  - The data model comment at the top of `firestore.rules` now names `couples`, `coupleId`, `timeZone`, `palette` and `opens` (comment only).
  - Checks: `./gradlew :app:assembleDebug :app:testDebugUnitTest` BUILD SUCCESSFUL (4 tests, 0 failures); `node --check` OK on `seed.mjs`, `cloud.mjs`, `check-lock.mjs`. Not run (need the user's OK): the rules deploy, `npm run seed`, `npm run check:lock`.
- L7 (2026-12-08, merge of main `2a71adb`, front C T2-T3, into `feat/calendar`): the coordinator asked to "run `git merge -Xignore-space-change main` once more and resolve whatever remains", keeping in `CalendarScreen.kt` "C's theme wrap, its `chosenPalettes` state and its `PaletteAction`, plus your `reloads` key and your pairing call site".
  - No textual conflicts. The screen has all five, checked by hand. Its body keeps main's indentation (the lines inside the new `CalendarioTheme`/`Surface` wrap are not re-indented there either).
  - Front C's notices (`notifications/NoticeRepository.kt`) call `loadMonth(calendar)`, which T2 had replaced with `loadStoredDays` plus `monthDays`. `loadMonth` is back with main's signature as a wrapper over those two, so `notifications/` is unchanged; `loadUserCalendars` and `Calendar.month()` kept their signatures.
  - Checks: `./gradlew :app:assembleDebug :app:testDebugUnitTest` BUILD SUCCESSFUL (4 tests, 0 failures); `node --check` OK on the three scripts. Merge commit `fe9ac1c`.
