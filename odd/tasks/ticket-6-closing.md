# Ticket #6: what closes, and when (answers 51, 59 and 61)

Objective: a challenge's proof closes at its deadline, and everything of a month (redeeming, proof) closes when the month ends; a day opened late stays unanswerable. Branch `feat/ticket-6-app` from main `2e68ad3`, worktree `calendario-sorpresas-b`. Delivery: `single-pr` (forecast about 300 authored lines). Runners: `./gradlew :app:testDebugUnitTest` from `android/` (JUnit 4); the rules on the local emulators (the verifier's probes) and `npm run check:lock` against the cloud once the user deploys the rules.

## Specs

- **S1** (answer 59) The partner, in Ticket #6, with the question in brackets: [a day opened late, for example because of a debt: can its conversation still be answered?]: "B". No: a day opened late can no longer be answered.
  - Already true: the day's messages need `inDayWindow()`, the surprise's `unlockAt` plus 24 hours (`firestore.rules`, `/messages/{messageId}`), and the app hides the box after it ("La conversación de este día ya se cerró."). This feature adds the probe for the recipient: a first reply in a past day, already seen, is refused.
- **S2** (answer 51) [proof that arrives after a challenge's deadline]: "B". It is no longer accepted.
  - `storage.rules`: the recipient sends or replaces the proof only before the challenge's `dueAt`, when it has one.
  - The app: once the deadline has passed, the recipient gets no buttons to send or replace the proof, and reads that it closed. A proof already sent late still shows "Enviada después del plazo.".
- **S3** (answer 61) [a voucher not yet expired, or a challenge still within its deadline, when its month moves to the album]: "B". The month closes everything: no redeeming and no proof from the album.
  - The month's end is the local midnight after its last day, as the album's `isMonthOver` reads it. Assumption, marked as such: the rules derive it from the day's `unlockAt` (a local midnight), counting the remaining days of that month in UTC from twelve hours later, so it holds for zones within ±12 h; a daylight saving change later in that month moves it by at most an hour.
  - `firestore.rules`: a voucher is redeemed only before its month's end. `storage.rules`: the proof only before its month's end.
  - The app: no redeem button and no proof buttons once the month has ended, also where the home screen falls back to an ended month (`currentAt`); the expiry and deadline pickers end at the month's last day.

## Tasks

| ID | Specs | Route | Status | Commit / evidence |
|---|---|---|---|---|
| T1 | S1, S2, S3 (rules) | inline; Risk items 2 and 3: independent verifier with emulator probes | done, verifier pending | the `fix(rules)` commit that holds this row; `node --check scripts/check-lock.mjs` OK, `oxlint scripts functions` exit 0; RED/GREEN on the emulators by the verifier (base `2e68ad3` against this commit) |
| T2 | S2, S3 (app) | inline | open | |

- **T1**: `firestore.rules` (the voucher's redemption before its month's end), `storage.rules` (`canSendProof`: before `dueAt` and before the month's end), `scripts/check-lock.mjs` (S1's recipient probe; S2's proof probes where the seed has a challenge; S3 skipped with its reason, since the cloud has no ended test month), and the README's list of probes. Its own commit.
- **T2**: `monthEndOf` beside the deadline helpers (`surprises/Deadlines.kt`), unit-tested against the rules' arithmetic; `ProofUpload` and the builder's redeem button closed after the deadline or the month's end; the pickers capped at the month's last day.

## Log

- **L1** (2026-12-09) The user, verbatim: "Por cierto tu tambien puedes trabajar en otras cosas mientras termina la otra sesion". Then, on the app's look: "Osea el diseño y animaciones la aplicacion todavia no lo tiene o si?". On my proposal (answers 51, 59 and 61 now, as rules; then the whole Almanaque design in the app as its own front, with 56, 57, 62 and 63 inside it): "Sí, arranca así". And: "igualmente recuerda que tienes al asitente orquestador para repartir carga de trabajo y terminar mas rapido".
- **L2** (2026-12-09) The map, from a read-only explorer at `2e68ad3`. 59 holds already (the 24-hour window; `scripts/check-lock.mjs` probes it for the builder only). 51: nothing enforces `dueAt`; the proof is a Storage file (`calendars/{c}/proofs/{d}/proof`), judged by `canSendProof`, which reads the calendar and the surprise, the two Firestore reads a Storage request may make. 61: the album is read-only already, but the rules know no month's end, and `currentAt` (`calendar/CalendarMonth.kt`) shows an ended month on the home screen when no month is current, with the redeem and proof buttons live. 62 holds by design (a button, no fling); 56, 57 and 63 go to the design front (`odd/tasks/front-d-almanaque.md`, the Asistente Orquestador's). The cloud has no ended test month, so S3's rules are proven on the emulators, not by check:lock.
