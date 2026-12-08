# Calendario de Sorpresas

A private gift calendar for a couple: one person builds a calendar, the other
opens one surprise per day, and each day stays locked until its date.

## People and scope

- The user is the developer. The idea and the requirements come from their
  partner, who acts as the "client": questions for her go in a playful
  client/developer format.
- Two users only, for now ("solo para nosotros dos por ahora"): not public, not
  multi-tenant. Do not design for many users, but do not close that door.
- Occasions are a fixed set of four: Christmas (December), birthday,
  anniversary and Valentine's Day.
- The idea comes from an Instagram app that charged after 3-4 free days. The
  transcript of the founding conversation is
  `WhatsApp Video 2026-12-08 at 4.26.09 PM_deepgram.txt` (ignored by git).
- Pending answers from the partner: question 1 (who builds and who opens),
  2 (what is behind each day) and 9 (the deadline; two weeks if it is for
  Christmas). Fronts A, B and C wait for them.

## Stack

The user chooses the stack: propose changes, never make them on your own.

- Vite + React + TypeScript as a PWA (vite-plugin-pwa).
- Firebase: Auth and Firestore; Storage and Cloud Functions only when a feature
  needs them (the project is on the Blaze plan); Firebase Hosting.
- Vitest for the minimum tests.
- No emulators: development, the seed and the lock check run against the cloud
  project. The user chose this instead of installing Java 21.

## Architecture

- `src/features/{auth,calendar,surprises}`: one folder per feature.
  `src/lib/firebase.ts` initializes Firebase from `.env.local`.
- Data model and rules: see `README.md` and `firestore.rules`.
- The lock lives in `firestore.rules`: the recipient reads a surprise only when
  `request.time >= unlockAt`, with the server clock. Days (the grid) and
  surprises (the content) are separate collections because rules are not
  filters. The lock check in the UI is cosmetic; never move the lock to the client.
- Sign-in: Google (`signInWithPopup`) for the two real users; Email/Password only
  for the test accounts, whose form renders only in development
  (`src/features/auth/TestAccountForm.tsx`).
- `npm run seed` loads `calendars/christmas-2026-test` and `npm run check:lock`
  proves the lock. Both use the client SDK through the rules, with the `TEST_*`
  accounts in `.env.local`. They run in Node, so they cannot use Google sign-in.

## Working agreement

- Fast vibecoding. odd-ws runs in the sibling instance `../calendario-sorpresas-ws`
  (`controles` profile: guards, rules per layer and the doctor; no tickets, no
  formal reviews). Only the user can type odd-ws commands; propose turning a
  repeated correction into a rule with `/odd-ws:graduar`.
- Order: the skeleton on main (done), then three fronts in parallel, one git
  worktree and branch each:
  - A, calendar: the grid, the lock until the date, a countdown per occasion (`src/features/calendar`).
  - B, surprises: message, photo, video, voucher, challenge (`src/features/surprises`, Storage).
  - C, look: a style per occasion and the daily notice.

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

- Commits `a69ca7f` (skeleton) and `1514b43` (cloud instead of emulators).
- The Firebase project exists. Still pending: `.env.local`, the test accounts,
  the rules deploy, the seed and the first `check:lock` run.
- Google sign-in decided and built. The user still has to enable the Google
  and Email/Password providers in the console.
