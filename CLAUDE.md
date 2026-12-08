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
- Occasions are a fixed set of four: Christmas (December), birthday,
  anniversary and Valentine's Day.
- The idea comes from Tuadviento.es (named by the partner in writing), which
  charged after 3-4 free days. Build our own app; do not copy its look.
- Sources, all ignored by git: the founding conversation
  `WhatsApp Video 2026-12-08 at 4.26.09 PM_deepgram.txt`, the partner's voice
  note `WhatsApp Ptt 2026-12-08 at 5.39.03 PM_deepgram.txt` (answers 1-3), and a
  WhatsApp screenshot with answers 4-9 (summarized below; not stored in the repo).

## Requirements from the partner (2026-12-08)

Quotes are hers, verbatim. "Interpretation" marks what is inferred, not said.

1. **Both build, both open.** "Ambos se preparan uno al otro": each one is the
   builder of one calendar and the recipient of the other.
   - When a day is opened, the builder gets a notification "que diga que ya lo ha visto".
   - The recipient reacts to each surprise "igual que WhatsApp": "le gustó, le
     encantó, le entristece, etcétera".
2. **A roulette picks what goes behind each day.** "Mediante una ruleta que
   determine qué es lo que una persona debe agregar a ese día", so it is
   "algo diferente y que no siempre sea lo mismo". The types: photo, video,
   voucher ("vale"), audio and challenge ("reto"); the reference app had
   "foto, video, vale, audio" and she adds the challenge.
3. **A calendar covers the whole month of its occasion:** "si es diciembre 31
   días, si es febrero 28 o 29 días, si es noviembre 30 días".
4. **Filling starts early:** "la cuenta empieza desde 15 días antes de que inicie
   el mes"; "en noviembre para diciembre, se daría desde octubre un aviso para
   completar ambos meses". Interpretation: from 15 days before the occasion's
   month, the builder is reminded to fill it; when two occasion months are
   consecutive, one reminder covers both.
5. **Locked until its date** ("queda bloqueado hasta su fecha").
6. **Used from a phone**, and she prefers an installed app ("prefiero una app
   instalada"). The PWA must install well on her phone.
7. **Two notices:** one that a surprise is waiting, and "otro que aparezca tipo
   notificación emergente a media pantalla". Interpretation: a push
   notification, plus a half-screen sheet inside the app.
8. **Colors and style can be changed**, by the builder and by the recipient too:
   "cuando abra el día pueda ser en tonos rosas o azules, etc."
9. **No deadline:** "sin fecha exacta de entrega, sin prisa".

Still open (ask her, one at a time, in the playful format):

- Can the builder re-spin or override the roulette, or is its result final?
  She said "va a ser opcional"; the transcript is unclear there.
- Is a plain written message a type too, or only the five above?
- Android or iPhone? It decides how push notifications work in the installed PWA.

## Stack

The user chooses the stack: propose changes, never make them on your own.

- Vite + React + TypeScript as a PWA (vite-plugin-pwa).
- Firebase: Auth and Firestore; Storage and Cloud Functions only when a feature
  needs them (the project is on the Blaze plan); Firebase Hosting.
- Vitest for the minimum tests.
- No emulators: development, the seed and the lock check run against the cloud
  project. The user chose this instead of installing Java 21.
- Requirements 1, 4 and 7 need push notifications and scheduled jobs. How to
  deliver them (for example Firebase Cloud Messaging plus scheduled Cloud
  Functions) is a stack decision for the user: propose it before building it.

## Architecture

- `src/features/{auth,calendar,surprises}`: one folder per feature.
  `src/lib/firebase.ts` initializes Firebase from `.env.local`.
- Data model and rules: see `README.md` and `firestore.rules`. The model already
  allows two calendars with swapped `builderUid` and `recipientUid`; the UI still
  loads only the first calendar of the user.
- The lock lives in `firestore.rules`: the recipient reads a surprise only when
  `request.time >= unlockAt`, with the server clock. Days (the grid) and
  surprises (the content) are separate collections because rules are not
  filters. The lock check in the UI is cosmetic; never move the lock to the client.
- Sign-in: Google (`signInWithPopup`) for the two real users; Email/Password only
  for the test accounts, whose form renders only in development
  (`src/features/auth/TestAccountForm.tsx`).
- `npm run seed` loads `calendars/christmas-2026-test` (24 days; requirement 3
  asks for the whole month) and `npm run check:lock` proves the lock. Both use
  the client SDK through the rules, with the `TEST_*` accounts in `.env.local`.
  They run in Node, so they cannot use Google sign-in.

## Working agreement

- Fast vibecoding. odd-ws runs in the sibling instance `../calendario-sorpresas-ws`
  (`controles` profile: guards, rules per layer and the doctor; no tickets, no
  formal reviews). Only the user can type odd-ws commands; propose turning a
  repeated correction into a rule with `/odd-ws:graduar`.
- Order: the skeleton on main (done), then three fronts in parallel, one git
  worktree and branch each:
  - A, calendar (`src/features/calendar`): a month grid of 28 to 31 days, the
    lock until the date, a countdown per occasion, and both calendars of each
    user (the one they build and the one they open).
  - B, surprises (`src/features/surprises`, Storage): the roulette, the five
    types, the reactions and the "seen" mark.
  - C, look and notices: colors and style set by the builder and the recipient,
    the "surprise waiting" notice, the half-screen sheet, the "seen" and
    reaction notices to the builder, and the reminder to fill the month.
    Notices need the stack decision above first.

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

- Commits: `a69ca7f` (skeleton), `1514b43` (cloud instead of emulators),
  `8f7867f` (this file), `c85416a` (Google sign-in).
- The Firebase project exists. Still pending: `.env.local`, the Google and
  Email/Password providers, the test accounts, the rules deploy, the seed and
  the first `check:lock` run.
- The partner answered questions 1-9. Fronts A, B and C are unblocked, except
  the notices in C.
