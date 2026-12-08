# Calendario de Sorpresas

A private gift calendar for two people: one builds it, the other opens one
surprise per day. Each day stays locked until its date, enforced by Firestore
security rules with the server clock.

Stack: Vite + React + TypeScript as a PWA, Firebase (Auth, Firestore; Storage
and Cloud Functions when a feature needs them), Firebase Hosting, Vitest.

There are no emulators: development, the seed and the lock check all run
against the cloud project.

## Set up the Firebase project

1. Create the Firebase project and a web app in it, and enable Email/Password
   sign-in in Authentication.
2. Create the accounts by hand in Authentication (there is no sign-up screen):
   two test accounts for the seed and the lock check (one builds, one opens),
   and later the real ones.
3. Create `.env.local` in the repo root (ignored by git). The `VITE_*` values are
   the web app config from Project settings > Your apps; the `TEST_*` values are
   only read by the scripts and never reach the app bundle:

   ```sh
   VITE_FIREBASE_API_KEY=...
   VITE_FIREBASE_AUTH_DOMAIN=...
   VITE_FIREBASE_PROJECT_ID=...
   VITE_FIREBASE_APP_ID=...

   TEST_BUILDER_EMAIL=...
   TEST_BUILDER_PASSWORD=...
   TEST_RECIPIENT_EMAIL=...
   TEST_RECIPIENT_PASSWORD=...
   ```

4. Point the Firebase CLI at the project with `firebase use --add`, then deploy
   the rules: `firebase deploy --only firestore:rules`.

## Run

```sh
npm install
npm run seed         # a 24-day test Christmas calendar (calendars/christmas-2026-test)
npm run check:lock   # the date lock, checked against the cloud
npm run dev          # the app on http://localhost:5173
```

`npm run check:lock` signs in with the test accounts and checks that a signed-out
user is denied, that the recipient reads an unlocked day but not a locked one,
and that the builder reads every day.

## Data model

| Path                               | Fields                                                            | Who reads                                 |
| ---------------------------------- | ----------------------------------------------------------------- | ----------------------------------------- |
| `calendars/{id}`                   | occasion, title, targetDate, builderUid, recipientUid, memberUids | both members                              |
| `calendars/{id}/days/{dayId}`      | number, unlockAt                                                  | both members, always (the grid)           |
| `calendars/{id}/surprises/{dayId}` | unlockAt, type, title, body                                       | builder always; recipient from `unlockAt` |

Days and surprises are separate because Firestore rules are not filters: the grid
must read every day, while the surprise content stays locked.

## Deploy

```sh
npm run build
firebase deploy --only firestore:rules,hosting
```
