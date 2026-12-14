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

## Tasks

| ID | Specs | Route | Status | Evidence |
|---|---|---|---|---|
| T1 | S3 | inline (parent): rules + emulator rule tests | done | `4639ca4`; RED 6/21, GREEN 21/21 (`npm run test:rules`) |
| T2 | S4 | inline (parent): functions ai.js/aiModel.js + tests | done | `5684d67`; RED on the missing exports, GREEN 52/52 (`npm test`), lint 0 |
| T3 | S5 | UX session: copy and screens | done | spec accepted; texts are CLAUDE.md answers 102-108 (`f37605a`) |
| T4 | S6 | AO: the app, after T1's contract and T3's spec | in progress | branch `feat/special-day-names-app` |
| T5 | S7 | parent: merge, deploy rules and functions, release build, tag | open | |

## Log

- **L1** 2026-12-14, the user, verbatim: «Encontre un inconveniente yo puedo agregar aniversacio y agregar mas aniversarios, pero no todos los dias especiales son aniversarios».
- **L2** 2026-12-14, T1: there were no local emulator tests (every rule was proved by check:lock against the cloud, now production). Added `npm run test:rules`: the Auth and Firestore emulators for `demo-calendario-sorpresas` and `scripts/rules.emulator.test.mjs`, which refuses any non-demo project. RED: the six allowed cases failed on the old rules; GREEN 21/21 after `validAnniversaryNames`/`isDayName`.
- **L3** 2026-12-14, T3: the UX spec arrived and was accepted whole. Its item 6 overrides my lean: a calendar's title follows a rename until its month ends, written by each builder's app (verified: the calendars update rule lets the builder change `title`). Texts recorded as answers 102-108; 103 replaces 85, 106 replaces 96.
- **L4** 2026-12-14, T2: found that `aiModel.js` hardcoded the six special days of the old test couple (`SPECIAL_DAYS`), so the AI heard the wrong special days for the real couple. Fixed in scope of S4: the prompts read the couple's dates and names at call time (`datesOf`), birthdays first, 29 February on the 28th, as the app's `specialDayOn`. A rename changes the basis, so the day's ideas are prepared again.
- **L5** 2026-12-14, T4: AO asked how to shoot screens without production; decided (a) a debug-only switch to the local Emulator Suite, every Firebase call to 10.0.2.2 including Functions, a demo- project id, and a committed emulator seed that refuses non-demo projects.
