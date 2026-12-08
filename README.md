# Calendario de Sorpresas

A private gift calendar for two people: one builds it, the other opens one
surprise per day. Each day stays locked until its date, enforced by Firestore
security rules with the server clock.

Stack: Vite + React + TypeScript as a PWA, Firebase (Auth, Firestore; Storage
and Cloud Functions when a feature needs them), Firebase Hosting, Vitest.

## Requirements

- Node.js 20 or later.
- Firebase CLI (`npm install -g firebase-tools`).
- Java 21 or later, for the Firebase emulators (firebase-tools 15 refuses older versions).

## Run locally

Development always runs against the emulators, with the `demo-calendario-sorpresas`
project, which only exists there.

```sh
npm install
npm run emulators   # terminal 1: Auth on 9099, Firestore on 8080, UI on 4000
npm run seed        # terminal 2: two test users and a 24-day Christmas calendar
npm run dev         # terminal 2: the app on http://localhost:5173
```

Test users (password `sorpresa123`):

| Email                 | Role                             |
| --------------------- | -------------------------------- |
| `arma@sorpresas.test` | Builds the calendar, sees every day |
| `abre@sorpresas.test` | Opens it, one day at a time      |

## Tests

```sh
npm test   # starts the Firestore emulator and runs the security rules tests
```

## Data model

| Path                                   | Fields                                                  | Who reads                           |
| -------------------------------------- | ------------------------------------------------------- | ----------------------------------- |
| `calendars/{id}`                       | occasion, title, targetDate, builderUid, recipientUid, memberUids | both members              |
| `calendars/{id}/days/{dayId}`          | number, unlockAt                                        | both members, always (the grid)     |
| `calendars/{id}/surprises/{dayId}`     | unlockAt, type, title, body                             | builder always; recipient from `unlockAt` |

Days and surprises are separate because Firestore rules are not filters: the grid
must read every day, while the surprise content stays locked.

## Production

1. Create the real Firebase project and a web app in it, and enable Email/Password sign-in.
2. Create the two accounts by hand in Authentication (there is no sign-up screen).
3. Put the web app config in `.env.production.local` (ignored by git):

   ```sh
   VITE_FIREBASE_API_KEY=...
   VITE_FIREBASE_AUTH_DOMAIN=...
   VITE_FIREBASE_PROJECT_ID=...
   VITE_FIREBASE_APP_ID=...
   ```

4. Point `.firebaserc` at the real project, then `npm run build` and
   `firebase deploy --only firestore:rules,hosting`.
