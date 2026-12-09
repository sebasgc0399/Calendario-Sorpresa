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
| T1 | S1, S2, S3, S5, S7 | delegated (writer A; three parallel fronts) | open | |
| T2 | S4, S6 | delegated (writer A) | open | |
| T3 | S1 (album, X count) | pending | waiting for the partner's answer on the X amount | |

- **T1**: both calendars of the signed-in user with a switch between "El que armo" and "El que abro"; the whole-month grid (28 to 31 days, aligned to weekdays, special days marked); a countdown per occasion; `palette` read into the `Calendar` model; the seed loads the whole test month and a second calendar with swapped roles.
- **T2**: pairing the two users and creating each occasion's calendars in the app (birthday months: one calendar), with each day's `unlockAt` at local midnight in the calendar's stored time zone. Changes `firestore.rules`: independent verifier and an extended `check-lock.mjs`.

## Log

- **L1** (2026-12-08) User request, verbatim: "Siguiente: los tres frentes en paralelo, como dice el acuerdo de trabajo de CLAUDE.md: - A, calendario. B, sorpresas, con los puntos 1 y 3 de IA. C, aspecto y avisos, con el punto 2 de IA. - Un worktree y una rama por frente, y un subagente por frente. Integra en main cuando cada frente funcione y pon al día a los demás. [...] Reglas: pregúntame solo las decisiones que son mías, de a una y con tu propuesta. Las técnicas las tomas tú y me las cuentas en una línea. Tests, los mínimos: lo que hay que probar es el candado. Desplegar, sembrar o correr check:lock necesita mi OK."
- **L2** (2026-12-08) Plan approved by the user ("Si"). Parent decisions: pairing by the partner's Google email (the other joins on sign-in, no codes); midnight computed in the time zone stored on the calendar at creation; front B owns `SurpriseDialog` and front C owns the sign-out button and the palettes, so this front keeps each of them as a single call site in `CalendarScreen.kt`.
