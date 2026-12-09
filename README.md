# Calendario de Sorpresas

A private gift calendar for two people: one builds it, the other opens one
surprise per day. Each day stays locked until its date, enforced by Firestore
security rules with the server clock.

Stack: a native Android app in Kotlin with Jetpack Compose (`android/`), and
Firebase as the backend (Auth, Firestore; Storage and Cloud Functions when a
feature needs them). Node scripts in `scripts/` seed test data and prove the
lock.

There are no emulators: development, the seed and the lock check all run
against the cloud project.

## Set up the Firebase project

1. In Authentication, enable two sign-in providers: Google, for the two real
   users, and Email/Password, only for the test accounts.
2. Register the Android app (Project settings > Your apps) with the package
   name `com.calendariosorpresas.app` and the SHA-1 of the debug keystore:

   ```sh
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```

   Download `google-services.json` after adding the SHA-1 and enabling Google,
   so it includes the Android OAuth client, and save it as
   `android/app/google-services.json` (ignored by git).
3. Create two Email/Password test accounts by hand in Authentication (one
   builds, one opens). The debug build shows their sign-in form; a release
   build shows only "Entrar con Google".
4. Register a web app in the same project: the scripts use the Firebase JS SDK
   and read its config. Create `.env.local` in the repo root (ignored by git):

   ```sh
   FIREBASE_API_KEY=...
   FIREBASE_AUTH_DOMAIN=...
   FIREBASE_PROJECT_ID=...
   FIREBASE_APP_ID=...

   TEST_BUILDER_EMAIL=...
   TEST_BUILDER_PASSWORD=...
   TEST_RECIPIENT_EMAIL=...
   TEST_RECIPIENT_PASSWORD=...
   ```

5. Point the Firebase CLI at the project with `firebase use --add`, then deploy
   the rules: `firebase deploy --only firestore:rules`.

Never put a Firebase Admin SDK service account key (`*-firebase-adminsdk-*.json`)
in the repo: the app does not need one, and the scripts go through the rules on
purpose.

## Build and run the app

Open `android/` in Android Studio, or build from the command line with the JDK
that ships with Android Studio:

```sh
cd android
./gradlew :app:assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug    # with a phone connected and USB debugging on
```

Google sign-in uses Credential Manager and works only when the SHA-1 of the
keystore that signed the build is registered in the Firebase project.

## Seed and lock check

```sh
npm install
npm run seed         # two test Christmas calendars for December 2026, one per direction
npm run check:lock   # the date lock, checked against the cloud
npm run lint         # lints the scripts
```

`npm run seed` writes two calendars for the whole December 2026 (31 days each),
in the time zone of the machine that runs it:

- `calendars/christmas-2026-test`: the test builder builds it for the test
  recipient. Days 1 to 24 hold a test surprise; days 25 to 31 are empty, for the
  builder to fill.
- `calendars/christmas-2026-test-swapped`: the same month with the roles
  swapped (the test recipient builds it for the test builder), with a few
  surprises (days 1, 4, 8, 15 and 24).

`npm run check:lock` signs in with the test accounts and checks that a signed-out
user is denied, that the recipient reads an unlocked day but not a locked one,
and that the builder reads every day. It only picks days of
`christmas-2026-test` that hold a surprise. It also checks the "seen" mark and
the reactions:

- A locked day has no mark, and the recipient cannot create one.
- The recipient marks an unlocked day seen. The mark is written once and never
  deleted, so each run marks the next unlocked day without one (SKIP once
  every unlocked day has a mark).
- On the first unlocked day, a text reaction of 99 or 201 characters is denied,
  and texts of 100 and 200 characters, 200 `ñ`, 100 emoji and the family
  emoji are allowed: their code points, UTF-16 units and UTF-8 bytes differ, so
  they show which unit the rules' `size()` counts. Every run ends that reaction
  with the same 200-character text.
- The builder cannot send the reaction the recipient was just allowed, and
  cannot mark seen an unlocked day the recipient could mark.
- The builder can write a surprise's stored type again but cannot change it.

Right after the first deploy on a new Firestore database, the rules can take
several minutes to apply everywhere: the seed may fail with `permission-denied`
or stop halfway. Wait and run it again; it overwrites what it wrote.

## Data model

| Path                               | Fields                                                                                        | Who reads                                 |
| ---------------------------------- | --------------------------------------------------------------------------------------------- | ----------------------------------------- |
| `calendars/{id}`                   | occasion, title, targetDate, builderUid, recipientUid, memberUids; optional timeZone, palette | both members                              |
| `calendars/{id}/days/{dayId}`      | number, unlockAt                                                                              | both members, always (the grid)           |
| `calendars/{id}/surprises/{dayId}` | unlockAt, type, title, body                                                                   | builder always; recipient from `unlockAt` |
| `calendars/{id}/opens/{dayId}`     | seenAt, reaction (`emoji` or `text`, with `at`)                                               | both members                              |

Days and surprises are separate because Firestore rules are not filters: the grid
must read every day, while the surprise content stays locked.

- `occasion`: `christmas`, `valentines`, `anniversary` or `birthday`
  (`calendar/Occasions.kt`). A calendar covers the whole month of its
  `targetDate`, and the app counts down to that date.
- `timeZone`: an IANA id such as `Europe/Madrid`. Days open at midnight in that
  zone; the app falls back to the phone's zone when it is missing.
- `palette`: the id of the colors the builder picked (front C).
- `dayId`: the two-digit day number, `01` to `31`. The grid shows every day of the
  month, even one without a day document.
- `type` is one of `message`, `photo`, `video`, `voucher`, `audio` or
  `challenge` (shown as Mensaje, Foto, Vídeo, Vale, Audio and Reto). The
  roulette stores it as soon as it is drawn, with the day's `unlockAt`, and
  adds the day to `days` if it is not there yet, so reopening the day never
  spins again; the rules refuse to change a stored type. On special days the
  builder picks it by hand. `title` and
  `body` are the written part of a message, a voucher or a challenge.
- `opens/{dayId}` is written only by the recipient, and only from the
  surprise's `unlockAt`: `seenAt` (server time) once, when the recipient first
  opens a filled surprise, then `reaction`, an `emoji` or a `text` of 100 to
  200 characters, with `at` (server time). The reaction can be changed later;
  `seenAt` cannot, and nothing deletes the document. Its create ("seen") and
  its updates (reaction) are what notify the builder.

## Deploy

```sh
firebase deploy --only firestore:rules
```
