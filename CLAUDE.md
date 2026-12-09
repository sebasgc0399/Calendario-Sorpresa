# Calendario de Sorpresas

A private gift calendar for a couple. Each one builds a calendar for the other
and opens the one the other built: one surprise per day, and each day stays
locked until its date.

## People and scope

- The user is the developer. The idea and the requirements come from their
  partner, who acts as the "client": questions for her go in a playful
  client/developer format.
- Two users only, for now ("solo para nosotros dos por ahora"): not public, not
  multi-tenant. Do not design for many users, but do not close that door.
- Both phones are Android ("No se va usar en iphone").
- Occasions are a fixed set of four: Christmas (December), birthday,
  anniversary and Valentine's Day.
- The idea comes from Tuadviento.es (named by the partner in writing), which
  charged after 3-4 free days. Build our own app; do not copy its look.
- Sources, all ignored by git: the founding conversation
  `WhatsApp Video 2026-12-08 at 4.26.09 PM_deepgram.txt`, the partner's voice
  note `WhatsApp Ptt 2026-12-08 at 5.39.03 PM_deepgram.txt` (answers 1-3), and
  two WhatsApp screenshots with answers 4-9 and 10-19 (summarized below; not
  stored in the repo).

## Requirements from the partner (2026-12-08)

Quotes are hers, verbatim; the number in parentheses is the question.
"Interpretation" marks what is inferred, not said.

1. **Both build, both open.** "Ambos se preparan uno al otro" (1): each one is
   the builder of one calendar and the recipient of the other.
   - When a day is opened, the builder gets a notification "que diga que ya lo ha visto".
   - The recipient reacts "igual que WhatsApp": "se podrá responder con
     cualquier emoji o mensaje de cierto número de caracteres" (16).
2. **A roulette picks what goes behind each day**, so it is "algo diferente y
   que no siempre sea lo mismo" (2). Types: written message ("todo cuenta",
   11), photo, video, voucher ("vale"), audio and challenge ("reto").
   - "Lo que sale es ley" (10). The exception: "el único día en que se podrá
     elegir es el 3 de noviembre, 4 de diciembre, 24 de diciembre, 7 de abril,
     14 de febrero, etc... solos los días festivos/importantes para el receptor
     y el creador". Interpretation: a list of special days, editable, where the
     builder picks the type by hand.
   - A voucher can be marked as redeemed, and a challenge asks for proof
     (photo or video) that it was done ("ambos", 17).
3. **A calendar covers the whole month of its occasion** ("es todo el mes",
   14): "si es diciembre 31 días, si es febrero 28 o 29 días, si es noviembre
   30 días" (4).
4. **The builder is reminded to fill it early:** "la cuenta empieza desde 15
   días antes de que inicie el mes"; "en noviembre para diciembre, se daría
   desde octubre un aviso para completar ambos meses" (4). The reminder goes
   to the builder (confirmed in 19: "exacto").
5. **Locked until its date** (5). Each day opens "a las 12 de la noche" (13).
6. **Used from a phone, as an installed app** ("prefiero una app instalada", 6).
7. **Two notices** (7): a notification that a surprise is waiting, and a
   half-screen window inside the app when it is opened (option C in 12: not a
   system overlay).
8. **The builder chooses the colors** ("quien arma es quien elige el color",
   18), for example "en tonos rosas o azules" (8); the recipient sees them.
9. **No deadline:** "sin fecha exacta de entrega, sin prisa" (9).

Still open (ask her, in the playful format): answer 15 asked what happens when
the builder does not fill a day in time, and she wrote "habrá sugerencias de
respuestas". Interpretation: the app suggests ideas so no day stays empty.
Confirm it before building it.

## Stack

The user chooses the stack: propose changes, never make them on your own.

- Frontend: a native Android app in Kotlin with Jetpack Compose, in `android/`
  (decided 2026-12-08: "si, pasemos el frontend a Kotlin"). The web frontend
  (`src/`, Vite, PWA) is being replaced; see `odd/tasks/kotlin-frontend.md`.
- Backend: Firebase. Auth and Firestore; Storage and Cloud Functions when a
  feature needs them (the project is on the Blaze plan).
- Notifications (requirements 1, 4 and 7), decided 2026-12-08 ("vale hagamoslo
  asi"):
  - The phone itself schedules the time-based notices as local notifications:
    "a surprise is waiting" at midnight (to the recipient) and the reminder to
    fill the month (to the builder). Android 12+ may deliver an inexact alarm
    about 10 minutes late; an exact one needs a permission the user grants by
    hand. A late notice reveals nothing early: the server clock keeps the lock.
  - The notices that start on the other phone, "seen" and reactions (to the
    builder), go through Firebase Cloud Messaging, sent by Cloud Functions
    triggered by Firestore writes. No scheduled Cloud Functions.
- No emulators: development, the seed and the lock check run against the cloud
  project.
- Build: Android Studio 2026.1 is installed with its JDK 21 (`jbr`) and the
  Android SDK (platforms 36 and 37). Gradle uses that JDK.

## Architecture

- `android/`: the Kotlin app (Gradle). The repo root holds the Firebase backend:
  `firestore.rules`, `firebase.json` and the Node scripts in `scripts/`.
- Data model and rules: see `README.md` and `firestore.rules`. The model already
  allows two calendars with swapped `builderUid` and `recipientUid`.
- The lock lives in `firestore.rules`: the recipient reads a surprise only when
  `request.time >= unlockAt`, with the server clock. Days (the grid) and
  surprises (the content) are separate collections because rules are not
  filters. The lock check in the UI is cosmetic; never move the lock to the client.
- Sign-in: Google for the two real users; Email/Password only for the test
  accounts, whose form shows only in debug builds.
- `npm run seed` loads `calendars/christmas-2026-test` (24 days; requirement 3
  asks for the whole month) and `npm run check:lock` proves the lock. Both use
  the Firebase JS SDK through the rules, with the `TEST_*` accounts in
  `.env.local`, so a Firebase web app config stays in `.env.local` for them.

## Working agreement

- Fast vibecoding. odd-ws runs in the sibling instance `../calendario-sorpresas-ws`
  (`controles` profile: guards, rules per layer and the doctor; no tickets, no
  formal reviews). Only the user can type odd-ws commands; propose turning a
  repeated correction into a rule with `/odd-ws:graduar`.
- Order: the Kotlin migration of the skeleton (`odd/tasks/kotlin-frontend.md`),
  then three fronts in parallel, one git worktree and branch each:
  - A, calendar: a month grid of 28 to 31 days, the lock until midnight of each
    day, a countdown per occasion, both calendars of each user, the special days.
  - B, surprises: the roulette, the six types, voucher redemption, challenge
    proof, reactions and the "seen" mark (Storage for media).
  - C, look and notices: colors chosen by the builder, the "surprise waiting"
    notification, the half-screen window in the app, the "seen" and reaction
    notices, and the reminder to fill the month (see Notifications above).

  Declare each front's files before launching it, one subagent per front.
  Merge into main as each front works and bring the others up to date.
- Questions: only the decisions that belong to the user, one at a time, each
  with a proposal. Technical decisions are yours: make them and report each in one line.
- Tests: the minimum. The lock is what must be proven.

## Conventions

- UI copy in Spanish; code, comments and docs in English.
- Conventional commits.
- Claude cannot write `.env*` files: the user writes `.env.local` (template in `README.md`).
- Deploying, seeding and `check:lock` touch the cloud project: each needs the
  user's explicit OK for the project and their Firebase CLI session.

## Status (2026-12-08)

- Commits: `a69ca7f` (web skeleton), `1514b43` (cloud instead of emulators),
  `8f7867f` (this file), `c85416a` (Google sign-in on the web), `a85e7ec`
  (answers 1-9).
- The Firebase project exists. Still pending: `.env.local`, the Google and
  Email/Password providers, the test accounts, the Android app registration
  (`google-services.json`), the rules deploy, the seed and the first `check:lock` run.
- The partner answered questions 1-19; only answer 15 needs confirming.
