# Named special days: the couple's own dates are not all anniversaries

Objective: each of the couple's own dates (today «Aniversario», up to two) carries a name the couple writes, so a special day can be «El día que nos conocimos» and not only an anniversary. Ships as 1.1.0 over 1.0.1, on live data.
Branch: `feat/special-day-names` from main `dcb543f` (contract side, worktree `D:/Project/calendario-sorpresas`); AO builds the app side on its own branch. Delivery: work-unit commits, merged into main by the parent. Test runner: the local Firestore emulator for the rules, `npm test` in `functions/`, `npm run lint`; no check:lock, because the cloud is production.

## Specs

- **S1** The user, verbatim: «Encontre un inconveniente yo puedo agregar aniversacio y agregar mas aniversarios, pero no todos los dias especiales son aniversarios».
- **S2** Product decision (the parent, under the standing delegation of product questions):
  - Each of the couple's own dates has a name the couple writes. «Aniversario» is the default, so the dates already saved keep their meaning.
  - The limit stays at two dates (answer 76). Assumption: the user asked for names, not more dates; raise it only if they ask.
  - A named date works exactly as an anniversary does today: a special day in the grid, the month rule that plans its calendar, the countdown, the type picked by hand, and the AI ideas, which now hear its name.
  - Either member edits the name, and the last write wins, like the dates.
- **S3** The contract (the parent):
  - `couples/{id}.anniversaryNames` is an optional map from "--MM-DD" to a name, added beside `anniversaries`, which stays a list of 0–2 "--MM-DD".
  - Its keys must be among the anniversaries written with it. Each name is a string of 1–30 characters with no line break.
  - A date with no entry is named «Aniversario».
  - Additive: 1.0.1 ignores the map. A 1.0.1 phone that removes or moves a named date is refused until it updates (accepted: both phones update together).
- **S4** The AI hears the name. The ideas of a day in an anniversary calendar name the date by its couple name, read from the couple at call time and passed as quoted data, never as instructions.
- **S5** Copy and screens: the UX session writes them (the row that adds a date, the name field, the result sheet, the remove question that was text 96, the countdown and the calendar title with a free name). The parent records the texts in CLAUDE.md as numbered answers.
- **S6** The app (AO): it reads and writes `anniversaryNames` with the dates in one write, shows the names wherever «Aniversario» shows today, and uses them in the countdown and in a new calendar's title. Tests are test-first.
- **S7** Release 1.1.0 (versionCode 10100), signed with the release key, installed over 1.0.1 on both phones without uninstalling.
- **S8** The general couple dates of Colombia and Mexico. The user, verbatim, asked whether «todas las fechas especiales asi como navidad el resto de meses? con san valentin, o fechas generales de pareja» count, and answered the choice with «Si la fecha o fechas que son para colombia y mexico».
  - Colombia's Día del Amor y la Amistad, the third Saturday of September (18 September 2027), becomes a fixed special day for every couple, like Christmas and Valentine's Day: its month gets a calendar (U2.6's month rule), its day is marked special, the type is picked by hand, and the AI hears it.
  - Mexico's Día del Amor y la Amistad is 14 February, already special as San Valentín: nothing to add.
  - Occasion id `friendship`. A day that is several special days is named in this order: the birthdays, Christmas, Valentine's Day, Amor y Amistad, the anniversaries. September's calendar is the partner's birthday in their birthday month, otherwise Amor y Amistad.
  - Copy (title, countdown, calendar title) from the UX session, recorded as numbered answers.
- **S9** Personal days. The user, verbatim: «Tambien agrega el dia del hombre y la mujer y dia del ingeniero», then «Y tambien el dia de la madre».
  - Dates, verified by web search on 2026-12-14: Día de la Mujer, 8 March in both countries; Día del Hombre, 19 March in Colombia (San José) and 19 November in Mexico; Día del Ingeniero, 17 August in Colombia (the de facto date) and 1 July in Mexico; Día de la Madre, the second Sunday of May in Colombia (Ley 28 de 1925) and 10 May in Mexico.
  - Decision (the parent, under the standing delegation): these days belong to one person, so each member marks for themselves which ones they celebrate, as with their own birthday. The app never infers gender or profession. Where the countries differ, both dates are offered: `womens-day` (03-08), `mens-day-co` (03-19), `mens-day-mx` (11-19), `engineers-day-co` (08-17), `engineers-day-mx` (07-01), `mothers-day-co` (the second Sunday of May), `mothers-day-mx` (05-10).
  - Contract: `couples/{id}.personalDays` is an optional map from uid to a list of those ids, without repeats; each member writes only their own entry.
  - A marked day is a special day of the couple, like a birthday: its day is marked special and the type is picked by hand, and the AI hears whose day it is. It makes its month get a calendar from the partner to its owner. Unlike a birthday, it never stops its owner from building that month. September-style priority for the calendar's occasion: the partner's birthday in their birthday month, then Christmas, Valentine's Day, Amor y Amistad, the earliest anniversary, then the partner's personal day.
  - Copy and the «Tu cuenta» screen from the UX session, recorded as numbered answers.

## Tasks

| ID | Specs | Route | Status | Evidence |
|---|---|---|---|---|
| T1 | S3 | inline (parent): rules + emulator rule tests | done | `4639ca4`; RED 6/21, GREEN 21/21 (`npm run test:rules`) |
| T2 | S4 | inline (parent): functions ai.js/aiModel.js + tests | done | `5684d67`; RED on the missing exports, GREEN 52/52 (`npm test`), lint 0 |
| T3 | S5 | UX session: copy and screens | done | spec accepted; texts are CLAUDE.md answers 102-108 (`f37605a`) |
| T4 | S6 | AO: the app, after T1's contract and T3's spec | done | `feat/special-day-names-app` head `0fdc62d`; JVM 1275/0, assembleRelease OK, verifier blockers fixed |
| T6 | S8 | inline (parent): functions, the AI hears Amor y Amistad; README occasions | done | `13608d7`; RED 5/56, GREEN 56/56, lint 0 |
| T7 | S8 | UX session: Amor y Amistad's copy | done | answer 109 (`d376abc`) |
| T8 | S8 | AO: the app, Occasion `friendship`, a moving special day, September's calendar | done | merged in `0fdc62d` |
| T9 | S9 | inline (parent): rules `personalDays` + emulator tests | done | `c5df2cf`; RED 2/31, GREEN 31/31 |
| T10 | S9 | inline (parent): functions, the AI hears the personal days and whose they are | done | `13608d7` (with T6) |
| T11 | S9 | UX session: the personal days' copy and «Tu cuenta» screen | done | answers 110-111 (`d376abc`) |
| T12 | S9 | AO: the app, personal days in «Tu cuenta», the grid, the month rule | done | `e7bd077` in `0fdc62d` |
| T13 | S7 | inline (parent): the first load's PERMISSION_DENIED on a calendar this phone is still creating (pre-existing, found by AO) | done | `fecee32`; RED (unresolved), GREEN `CalendarLoadTest` 6/6; emulator (AO): the error on 6 of 7 fresh first loads at `0fdc62d`, 0 of 7 at `dde5403` |
| T15 | S7 | inline (parent): the recipient's repeated denied surprise reads (pre-existing, found by AO) | done | `5a1c7ac`; RED (unresolved), GREEN `WaitingSurpriseSearchTest` 3/3, notifications package green; emulator (AO, merged build, real date): 0 surprise denials |
| T14 | S5 | AO: UX's must-ship fixes (a)-(e), (g), (i), (j), answer 112's muted line, re-shoots | done | `44fa55d` merged as `b449b27`; JVM 1302/0, assembleRelease OK; UX signed off 1.1.0 |
| T5 | S7 | parent: merge, deploy rules and functions, release build, tag | done, install on both phones pending (the couple) | fast-forward to `0fdc62d`; rules 36/36, functions 57/57, lint 0; rules and functions deployed 2026-12-14; `b449b27` merge of T14, `bfd0f5d` version 1.1.0 (10100); JVM 160 suites 1302/0, assembleRelease OK, same signing certificate as 1.0.1; tag `v1.1.0` |

## Log

- **L1** 2026-12-14, the user, verbatim: «Encontre un inconveniente yo puedo agregar aniversacio y agregar mas aniversarios, pero no todos los dias especiales son aniversarios».
- **L2** 2026-12-14, T1: there were no local emulator tests (every rule was proved by check:lock against the cloud, now production). Added `npm run test:rules`: the Auth and Firestore emulators for `demo-calendario-sorpresas` and `scripts/rules.emulator.test.mjs`, which refuses any non-demo project. RED: the six allowed cases failed on the old rules; GREEN 21/21 after `validAnniversaryNames`/`isDayName`.
- **L3** 2026-12-14, T3: the UX spec arrived and was accepted whole. Its item 6 overrides my lean: a calendar's title follows a rename until its month ends, written by each builder's app (verified: the calendars update rule lets the builder change `title`). Texts recorded as answers 102-108; 103 replaces 85, 106 replaces 96.
- **L4** 2026-12-14, T2: found that `aiModel.js` hardcoded the six special days of the old test couple (`SPECIAL_DAYS`), so the AI heard the wrong special days for the real couple. Fixed in scope of S4: the prompts read the couple's dates and names at call time (`datesOf`), birthdays first, 29 February on the 28th, as the app's `specialDayOn`. A rename changes the basis, so the day's ideas are prepared again.
- **L5** 2026-12-14, T4: AO asked how to shoot screens without production; decided (a) a debug-only switch to the local Emulator Suite, every Firebase call to 10.0.2.2 including Functions, a demo- project id, and a committed emulator seed that refuses non-demo projects.
- **L6** 2026-12-14, the user asked: «Se tiene en cuenta todas las fechas especiales asi como navidad el resto de meses? con san valentin, o fechas generales de pareja o que se comparte con pareja?». Answered: Christmas, Valentine's Day, both birthdays and up to two own dates; no general couple dates. Offered Amor y Amistad as a fixed date, or a higher limit of own dates. The user: «Si la fecha o fechas que son para colombia y mexico». Verified by web search: Colombia, the third Saturday of September since 1969; Mexico, 14 February. Added S8 and T6-T8; ships in 1.1.0.
- **L7** 2026-12-14, the user: «Tambien agrega el dia del hombre y la mujer y dia del ingeniero». Dates verified by web search (Colombia and Mexico differ for the Hombre and the Ingeniero). Decided: personal days each member marks for themselves, both countries' dates offered. Added S9 and T9-T12; ships in 1.1.0.
- **L8** 2026-12-14, the user: «Y tambien el dia de la madre». Verified: Colombia the second Sunday of May, Mexico 10 May. Added to S9 as `mothers-day-co` and `mothers-day-mx`.
- **L9** 2026-12-14: AO's T4 data layer is in (`9514969` on `feat/special-day-names-app`); confirmed a date moved onto the other merges, the moved name winning. AO uses the personal-day ids as occasion ids, plus `friendship`; naming order birthdays, Christmas, Valentine's, Amor y Amistad, anniversaries, personal days; two personal days of the partner in one month: the earlier is the occasion.
- **L10** 2026-12-14, T7/T11: UX's spec accepted whole. One design change from S9's wording, not its contract: each member picks their country once («¿De qué país son tus fechas?»), not a variant per day. Recorded as answers 109-111.
- **L11** 2026-12-14, T6/T10: deliberate change beyond the new days: a member's birthday now tells the AI whose it is («cumpleaños (the recipient's)»), as the personal days do, so the AI no longer congratulates the recipient on the builder's birthday. Independent verifier launched on the contract side (rules, items 2 and 3) before any deploy.
- **L12** 2026-12-14: the independent verifier (contract side, baseline `dcb543f`) found no blockers: S3, S4, S8's AI part and S9's contract and AI part pass; the old settings fields allow and deny exactly as at the baseline (36 probes plus create and join), and 8,768 prompts differ only as L4/L11/S8/S9 ask. Advisories fixed: Unicode line breaks and blank-looking names in `isDayName` (`046faaf`, RED 4/36, GREEN 36/36), and known occasions only plus string personal-day ids in `aiModel.js` (`dbdc945`, RED 2/57, GREEN 57/57). Not fixed, accepted: the system prompt does not name the quoted day name as data (both members write it, 30 code points, and changing the system prompt would re-prepare every day). Expected after the deploy: days whose prompt changed get their ideas prepared again (AI quota). AO told to match the name normalization and to count code points.
- **L13** 2026-12-14: AO merged T8/T12's domain (`ba5a81b` on `feat/special-day-names-app`; RED 26/69, GREEN 69/69). 1.0.1 compatibility: no crash (unknown occasions fall back to «el gran día»); a 1.0.1 phone does not mark the new days special, accepted under S3. Rulings: the partner's personal day lifts the builder's own-birthday-month skip, as the partner's birthday does (S9: it makes its month get a calendar from the partner to its owner); same-date personal days by declaration order; Amor y Amistad owns September even with an earlier anniversary. Emulator switch (`8014eb4` on `feat/sdn-emu`): the Google button gets a fake client id only in the flagged debug build, the release resource an alias of `default_web_client_id`.
- **L14** 2026-12-14: AO's T4/T8/T12 done at `0fdc62d`; fast-forwarded `feat/special-day-names`. AO reported a pre-existing bug: a fresh couple's first load shows «No se pudo cargar el calendario.». Cause: the calendars listener (MetadataChanges.INCLUDE) sends the phone's own pending calendar on a server snapshot, so its days were read from the server before the server had it, and the rules refused them. Fixed as T13 (`fecee32`): an unconfirmed calendar reads its days from the cache until the ack. AO reproduced the baseline on the emulator; the fix's emulator run is pending.
- **L15** 2026-12-14: UX reviewed AO's shots: seven must-ship fixes ((a) the date page's buttons at first view, (b) the header never cuts the year, (c) the name page's buttons in the flow, (d)+(g) rings sized from the numeral, (e) the summary breaks between names, (i) the day dialog title breaks after «·»), (j) a 24 dp gap, (f) only if small. Decided under the delegation: the cap stays 2 (S2); answer 112, a muted line «Pueden tener hasta 2 fechas especiales.» (`dde5403`). Assigned to AO as T14.
- **L16** 2026-12-14: T5's backend: rules 36/36 (alternate ports, AO holds 8085), functions 57/57, lint 0; deployed `firestore:rules,functions` to `calendario-sorpresa` (six functions updated). Both are compatible with 1.0.1. Next: T14 from AO, then the 1.1.0 build.
- **L17** 2026-12-14: T13 verified on the emulator by AO: «No se pudo cargar el calendario.» on 6 of 7 fresh first loads at `0fdc62d` (each with one `/days` PERMISSION_DENIED), 0 of 7 at `dde5403`, builder and recipient, plus the second member's first load. AO also found a pre-existing denial: the recipient's reads of `surprises/NN` for opened days with no surprise doc repeat every 1-3 s (nothing on screen). Being mapped read-only before deciding.
- **L18** 2026-12-14: mapped (read-only explorer, spot-checked at `WaitingSurprise.kt:155`): the denials come from `findWaitingSurprise`, which read up to 7 opened days including `leftEmpty` ones (before the calendar existed, or judged empty), and restarts on each new `LoadedCalendar` (6 runs while the seed's 6 months were created). Fixed as T15 (`5a1c7ac`): `waitingCandidates` drops `leftEmpty` days. Kept the restart on reload (its comment wants a fresh search). Left: one denied read per run for an opened, undrawn day in the hour before `judgeEmptyDays` marks it; the rules cannot tell it apart.
- **L19** 2026-12-14, the user asked: «Por cierto contemplan el escenario donde ella es de mexico y yo de colombia? por eso dije los 2 paises y sus fechas». Verified in AO's code (`CelebratedDays.kt`, `AccountDates.kt`): each member's country comes from their own stored ids (else the phone's region, else Colombia), and `personalDays` is keyed by uid. So a mixed couple gets each member's own country's dates, plus both Amor y Amistad dates. Answered yes.
- **L20** 2026-12-14: UX's T14 verdict: everything passes, the 112 line included, except one point of (g). In the recipient's grid, today's numeral sits about 6 dp below its row. This predates 1.1.0, and the new oval makes it more visible. Fix: reserve the same empty glyph row as the neighbouring days and re-shoot one shot; then UX signs off 1.1.0. Sent to AO as part of T14. After 1.1.0, not in this feature: oval A for the picker's and deadline field's selection rings, and balanced fs13 line breaks for two texts alongside A16.
- **L21** 2026-12-14: T14 done by AO at `44fa55d`.
  - (g): every grid cell keeps a 12 dp room under its numeral, so each row shares one baseline. Before, the builder's grid already had 12 dp, and the recipient's grid varied from 0 to 12 dp. Today's oval circles the number, not the cell.
  - UX confirmed one change: the unlock ritual U2 now fills in place, with no 6.5 dp drop.
  - T15 checked on the emulator: on the merged build, at the real date, 0 surprise denials.
  - AO's Risk line named item 3. I ruled it not high-risk:
    - `pencilPaths` gained an optional parameter whose default keeps the old shape.
    - The removed `underNumberDp` and `LOCKED_RISE_DP` were internal, with no other users.
    - The recipient grid's layout changed on request.
    - So no independent verifier ran; RDD is off globally.
  - UX signed off 1.1.0.
  - Merged as `b449b27`, version 1.1.0 (10100) in `bfd0f5d`.
  - Checks: JVM 160 suites, 1302 tests, 0 failures; assembleRelease OK.
  - `aapt` reads versionCode 10100 / versionName 1.1.0. `apksigner` shows the same certificate SHA-256 as the 1.0.1 APK, so 1.1.0 installs over it.
  - APK at `C:/Users/fuelc/Downloads/calendario-sorpresas-1.1.0.apk`.
  - Left for the couple: install it over 1.0.1 on both phones, without uninstalling, and each member picks their country in «Días que celebras».
