# Calendario de Sorpresas

A private gift calendar for two people: one builds it, the other opens one
surprise per day. Each day stays locked until its date, enforced by Firestore
security rules with the server clock.

Stack: a native Android app in Kotlin with Jetpack Compose (`android/`), and
Firebase as the backend (Auth, Firestore; Storage and Cloud Functions when a
feature needs them). Node scripts in `scripts/` seed test data and prove the
lock.

Development, the seed and the lock check run against the cloud project. Since
release 1.0.0 that project holds the couple's real data, so new rules are
proved on the local emulators instead (`npm run test:rules`, below).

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
   FIREBASE_STORAGE_BUCKET=...   # storageBucket in the web app config, without gs://

   TEST_BUILDER_EMAIL=...
   TEST_BUILDER_PASSWORD=...
   TEST_RECIPIENT_EMAIL=...
   TEST_RECIPIENT_PASSWORD=...
   ```

5. In Storage, create the default bucket (Get started). The photos, videos and
   audio behind each day live there, behind the same lock.
6. Point the Firebase CLI at the project with `firebase use --add`, then deploy
   the rules: `firebase deploy --only firestore:rules,storage`. On the first
   Storage deploy, the CLI asks to let Storage read Firestore: accept it, since
   `storage.rules` reads each surprise's `unlockAt` from Firestore.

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

### The release build

The release build is signed with a keystore that never enters the repo. It
lives in `~/.android/keys/calendario-sorpresas/`:

- `release.jks`: the keystore (PKCS12, alias `calendario`).
- `keystore.properties`: `storeFile` (an absolute path), `storePassword`,
  `keyAlias` and `keyPassword`.

Set `RELEASE_KEYSTORE_PROPERTIES` to read that file from somewhere else.

```sh
cd android
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

Without `keystore.properties` the build still succeeds, but it leaves
`app-release-unsigned.apk`, which no phone installs.

Back up the whole folder. Every update must be signed with the same key: a
build signed with another key installs only after uninstalling the app.

The SHA-1 and SHA-256 of this key are registered on the Firebase Android app.

The version is `versionName` in `android/app/build.gradle.kts`. `versionCode`
is major * 10000 + minor * 100 + patch, so 1.0.0 is 10000.

### Emulator mode

For screen checks on the Android emulator, a debug build can run against the
local Firebase emulators instead of the cloud project, which holds the couple's
real data. In this mode the app is the project `demo-calendario-sorpresas`,
which exists nowhere, and sends Auth, Firestore, Storage and Functions to the
host computer (`10.0.2.2` from the Android emulator). No Functions emulator
runs, so the AI ideas fail. FCM fails to register, and Google sign-in fails:
it asks Google for an OAuth client that does not exist, in place of the cloud
project's.

```sh
npm run emulators       # Auth 9099, Firestore 8085, Storage 9199; Java 21+ on the PATH; Ctrl+C stops them
npm run seed:emulator   # in another terminal, after every start: the emulators keep nothing
cd android
./gradlew :app:installDebug -PfirebaseEmulators=true   # with only the Android emulator connected
```

Sign in with the test account form: `builder@example.com` or
`recipient@example.com`, password `demo-password`. The seed makes them in the
emulators only and pairs them in `couples/test-couple` as the app does, with
the birthdays `--11-03` and `--04-07` and the anniversaries `--07-09` and
`--12-04`, the second named «Nuestra primera cita». It refuses any project that
is not a `demo-` one.

`-PfirebaseEmulators=true` adds `android/app/src/debug/emulators` to the debug
build only: without it, and in every release build, the app is the usual one.
Build without it before installing on a phone. After the emulators restart,
clear the app's data: its session and cache belong to the run before.

Flagged builds still carry the cloud project's google-services values; only
the demo app the switch starts first keeps the app off them. Before adding any
other Firebase SDK (Crashlytics, Analytics), route it to the emulators or turn
it off in emulator mode.

## Seed and lock check

```sh
npm install
npm run seed         # pairs the test accounts; two test Christmas calendars, one per direction
npm run check:lock   # the date lock (Firestore and Storage), pairing and calendar creation, checked against the cloud
npm run lint         # lints the scripts
npm run test:rules   # the couple's named dates, on the local Auth and Firestore emulators
```

`npm run test:rules` starts the Auth and Firestore emulators for the project
`demo-calendario-sorpresas`, which never reaches Firebase, and runs
`scripts/rules.emulator.test.mjs` against `firestore.rules`; the file refuses
any project that is not a `demo-` one. The emulators need Java 21 or later on
the `PATH` (Android Studio's `jbr/bin` works).

`npm run seed` first pairs the two test accounts in `couples/test-couple`, as
the app does: the test builder makes the couple and an invite code in one batch,
and the test recipient reads the invite by its code and joins in one batch that
deletes it. Each member stores their own email (`memberEmails`) and birthday (the builder `--11-03`, the
recipient `--04-07`), and the couple gets two anniversaries (`--07-09` and
`--12-04`); a couple already complete only gets what it lacks. A debtor can neither
fill nor open a day, so it then settles any open debt between them as the app
does ("Ya me pagó", by the creditor). Then it writes two
calendars of that couple for the whole December 2026 (31 days each), in the time
zone of the machine that runs it, counting down to the 24th:

Each calendar's id is the one the app gives it, `<yyyy>-<MM>-<builderUid>` (one
calendar per builder per month), so the app finds it and plans no second
December.

- `calendars/2026-12-<test builder's uid>`: the test builder builds it for the test
  recipient. Days 1 to 24 hold a test surprise, except the days that had already
  opened when the seed first ran: the rules refuse a surprise on a past day, so
  those stay empty for good. Days 25 to 29 are empty, for the builder to fill.
  Day 24 holds a test photo (a small PNG in Storage) instead of a written
  message. Days 13 to 16 hold files from
  `scripts/fixtures`, to try the album and the players on a phone: 3 photos, an
  audio, a video, and 15 photos (the most a surprise holds). Day 22 holds a voucher lasting until the end of
  2027 and day 23 a challenge due by December 30. Days 30 and 31 hold two more
  vouchers for check:lock's redemption probes: day 30's expires when day 31
  opens, and day 31's lasts until the end of 2027. Every test surprise opens at
  its day's `unlockAt` (the rules require it), so those probes wait for the
  vouchers' days (22, 30 and 31) and skip before them. Each test surprise of a
  day still ahead is
  deleted and written again, because the rules keep a stored type and freeze a
  seen surprise. Only a missing day is written: the rules let no builder move
  or delete a stored day, give no day a surprise after its midnight, and let no
  builder delete a surprise once its day has opened, so a
  day already past keeps the surprise it got on an earlier run, if any. The
  calendars' `targetDate` and `timeZone` are frozen too: run the seed from a
  machine in the zone of its first run.
- `calendars/2026-12-<test recipient's uid>`: the same month with the roles
  swapped (the test recipient builds it for the test builder), with a few
  surprises (days 1, 4, 8, 15 and 24). Day 15 holds the test video.

`npm run check:lock` signs in with the test accounts and checks:

- The lock: a signed-out user is denied, the recipient reads an unlocked day but
  not a locked one, and the builder reads every day. It only picks days of
  the test builder's calendar that hold a surprise.
- The "seen" mark:
  - A locked day has no mark, and the recipient cannot create one.
  - The recipient marks an unlocked day seen. The mark is written once and never
  deleted, so each run marks the next unlocked day without one (SKIP once
  every unlocked day has a mark).
  - The recipient can no longer add a reaction to the mark (the conversation
  replaced it), and the builder cannot mark seen an unlocked day the recipient
  could mark.
- The day's conversation, on today's day (SKIP when no day with a surprise is
  open today):
  - Before the recipient opens the day, the builder cannot write in it; the
  recipient then marks it seen.
  - The builder writes, but not in the recipient's name and not the recipient's
  first reply.
  - On the first run of each day: the recipient cannot write before the first
  reply, nor send a first reply of 99 or 201 characters, and sends one of 100.
  - The recipient cannot rewrite the first reply; writes a short message and
  one of 1000 `ñ` (2000 UTF-8 bytes, so a rules `size()` counting bytes would
  show); cannot write 1001 characters, an empty message, a message dated with
  the phone's clock or one with another field; cannot change or delete a sent
  message.
  - The builder cannot write in a seen day after that day, nor in a day before
  its date. In that past day the recipient cannot send a first reply of a valid
  length either (answer 59: a day opened late can no longer be answered; SKIP
  when that day already has one).
- The surprise type: on a day the recipient has not seen, the builder can write
  the stored type again but cannot change it. On a seen day, the builder cannot
  change the title (the freeze).
- Photos, on a test photo day still ahead and not seen: the builder puts 15
  photos in its list, but not 16, not an empty list, not the same photo twice,
  not a photo of another day or another calendar, and not something that is not
  a path; the last write puts back the test photo. A day of another type takes
  no photos (SKIP while the next day to open is itself a photo, as day 13 is).
  After December 24 no test photo day is ahead, and that part skips.
- Deadlines, on the test voucher and challenge of days still ahead: the builder
  sets `expiresAt` (voucher) and `dueAt` (challenge) a month after the day
  opens, but not before it opens nor as text, and writes the seed's value back;
  a message day takes neither (SKIP while the next day to open holds files,
  December 13 to 16). Redeeming, once a test voucher's day has opened
  (SKIP before December 22, with that reason: a voucher opens with its day): the
  recipient marks it seen if needed, and the builder redeems a voucher not
  expired, once, then is denied a second time; from December 31 the builder
  cannot redeem day 30's, already expired (a voucher that expires within a day
  is kept unredeemed for that probe). The seed cannot write a voucher again once
  its day has passed, so a redeemed one only gets the denial. Once the test
  month has ended, an unredeemed voucher not expired is denied too (answer 61:
  the month closes everything).
- Pairing: a member reads their couple and finds it with the app's query, but
  cannot add a third member nor put an invite code on it. The builder invites
  with a code (the couple and its invite in one batch), but not in someone
  else's name, not with an invite its couple does not name, not with a code
  outside the alphabet, not with the partner's birthday; nobody lists the
  invites. The builder replaces the code only by deleting the old invite in the
  same batch. The recipient reads the invite by its code (the replaced one is
  gone) but not the couple, and cannot join without deleting the invite, while
  keeping the code, or setting the inviter's birthday, nor delete the invite
  outside a join. The allowed join is a SKIP: a complete couple can be neither
  changed nor deleted, so only the seed joins (on an empty database), and an
  expired code needs a backdated invite, which no client can write; both rest
  on probes against the local emulator.
- Emails, birthdays and anniversaries: the recipient cannot change their
  partner's email, store another email as their own, or remove their own; the
  recipient changes their own birthday but
  not their partner's, nor in another format (`04-07`, `--13-07`, `--04-32`,
  `--4-7`); changes and clears the anniversaries, but cannot store three, the
  same one twice, out of order or malformed, nor change them with the debt's
  amount. Each allowed change is put back as the seed left it.
- Creation: a calendar needs a complete couple of its builder and its
  recipient (not without a couple, not for someone else, not for themself, not
  through an invitation still waiting).
- The debt of the third X: the recipient saves their own payment account, but
  cannot write their own X, open a debt, set the debt's amount (`debtAmount`),
  or clear a debt their partner does not have (SKIP when the partner has a
  debt, or a stored 0 X and no debt; a partner without an X key gets one from
  that write, a real change). An update that changes nothing passes the rules
  whatever it names, so each probe writes values that differ from the stored
  ones. Only the server can open a debt, and the script has no Admin SDK key, so
  the block itself (a debtor cannot open a day they have not seen, nor fill or
  change a surprise of the calendar they build, except to redeem a voucher;
  seen days stay readable) and "only the creditor clears" rest on the rules
  (`owesDebt`, `mayOpenDay`, `clearsPartnerDebt`) and on probes against the
  local emulators, not on a cloud probe. The builder's surprise writes above,
  made without a debt, are the allowed side.
- Empty days: the builder rewrites an unlocked day as it is, but cannot move it
  to a later date nor delete it; nor move or delete a day still ahead; cannot
  mark a day empty (`emptyAt`), nor fill a day the midnight job left empty
  (SKIP until it has marked one). As the builder of the swapped calendar, the
  recipient cannot delete a surprise whose day has opened; fills an empty day
  still ahead, but not with a surprise that opens before its day, cannot move
  that surprise's opening before its day, and deletes it (its day is still
  ahead); and cannot fill a day already past.
- New days and calendar dates, on a scratch calendar of the test builder whose
  date began 30 minutes ago: the builder writes that missing day at its own
  midnight, but not to open a year later, nor (after its midnight) to open
  later within the hour, nor already marked empty; saves the calendar's colors,
  but cannot move its `targetDate`, change its `timeZone` or remove its scratch
  mark; the recipient, its other member, cannot delete it. Last of the run, the
  builder can neither delete the test calendar nor mark it scratch. A mark that
  gets through (rules not applied yet) is removed at once; if the test calendar
  already carries one, both checks are skipped and a FAIL line says to remove
  its `scratch` field in the Firebase console, since its delete would be real.
  Run `npm run seed` right before: the midnight job adds X to the test accounts
  for the test days left empty, a debtor can neither fill nor open a day, and
  the seed settles their debts.

A last section checks Storage: the recipient downloads the first file of an
unlocked day (SKIP while no unlocked day holds one), but cannot download the
photo of day 24 nor get a download link to it before its date, and the builder
downloads it. The builder cannot delete
that photo (its surprise lists it), but adds a spare photo to the day and
deletes it. After December 24 no test photo is locked, and that part prints SKIP.
Then the proof of the test challenge (day 23, due by December 30), as the
recipient: sent before its deadline, refused from December 31 (answer 51) and
refused once the test month has ended (answer 61); SKIP before December 23. An
allowed probe replaces the proof with a one-byte PNG.

The seen mark, conversation and type checks leave their writes on the test calendar,
as described above, and the debt checks leave the recipient's payment account on
the test couple (a new one each run). The pairing checks write a one-member
couple with its invites and delete them at the end; the empty-day checks delete
the surprise they write.
The two calendars a run writes in the test couple (the one the creation checks
write, and the new-day checks' calendar with its one day) carry `scratch: true`:
the app and the midnight job ignore them, and their builder deletes them, days
first, when their section ends, even if a check throws. Those deletes are checks
too. A calendar the run could not delete gets a `LEFT  calendars/<id>` line at
the end; delete it, with its days, from the Firebase console.

Deploy the rules before seeding: the seed and the app need the `couples` and `invites` rules,
and the seed's test photos need the Storage rules.
Right after the first deploy on a new Firestore database, the rules can take
several minutes to apply everywhere: the seed may fail with `permission-denied`
or stop halfway. Wait and run it again; it overwrites what it wrote.

## Data model

| Path                               | Fields                                                                                        | Who reads                                 |
| ---------------------------------- | ---------------------------------------------------------------------------------------------------------- | ----------------------------------------- |
| `couples/{id}`                     | memberUids, createdBy, createdAt, memberEmails, birthdays, personalDays, anniversaries, anniversaryNames, inviteCode; the ledger (below) | its members |
| `invites/{code}`                   | coupleId, inviterUid, inviterName, createdAt                                                  | anyone signed in, by its code (no list)   |
| `calendars/{id}`                   | occasion, title, targetDate, builderUid, recipientUid, memberUids, coupleId; optional timeZone, palette, scratch | both members                        |
| `calendars/{id}/days/{dayId}`      | number, unlockAt; emptyAt, grace (server only)                                                | both members, always (the grid)           |
| `calendars/{id}/surprises/{dayId}` | unlockAt, type, title, body; optional media, redeemedAt                                       | builder always; recipient from `unlockAt` |
| `calendars/{id}/opens/{dayId}`     | seenAt                                                                                        | both members                              |
| `calendars/{id}/opens/{dayId}/messages/{messageId}` | authorUid, text, sentAt                                                      | both members                              |
| `calendars/{id}/ideas/{dayId}`     | basis, preparedAt, types (the AI's lines; server only)                                        | the builder                               |
| `hints/{uid}`                      | text, register (the builder's hints for the AI)                                               | its owner                                 |

Days and surprises are separate because Firestore rules are not filters: the grid
must read every day, while the surprise content stays locked.

- Pairing (`couples`, `invites`): the inviter creates a one-member couple and
  `invites/{code}` in one batch; the couple's `inviteCode` names the code, 8
  characters of Crockford's base32 (`0123456789ABCDEFGHJKMNPQRSTVWXYZ`, 40
  random bits), shown `K7P4·QX2M` and shared by link
  (`https://calendario-sorpresa.web.app/i/{code}`), QR or by hand. The partner
  gets the invite by its code (`inviterName` is the inviter's Google name, or
  their email), and joins in one batch that adds their own uid, removes
  `inviteCode` and deletes the invite. A code expires 7 days after its
  `createdAt` (there is no stored expiry), works once, and a new invitation or
  a revoke deletes the old one in the same batch. Two members at most.
  `memberEmails` maps each member's uid to their token email, written by them
  at create and at join (both require it) and never changed or removed by
  anyone else, so «Tu cuenta» shows «Tu pareja: <email>»: a forwarded link can
  reach the wrong person, and this is how the inviter sees who joined.
  `birthdays` maps each member's uid to their own birthday (`--11-03`,
  `java.time.MonthDay`), which only they write; `personalDays` maps each
  member's uid to the general days they celebrate as their own, which only they
  mark: `womens-day` (8 March), `mens-day-co` (19 March), `mens-day-mx`
  (19 November), `engineers-day-co` (17 August), `engineers-day-mx` (1 July),
  `mothers-day-co` (the second Sunday of May) and `mothers-day-mx` (10 May);
  `anniversaries` holds 0 to 2
  of them, distinct and ascending, which either member writes, and
  `anniversaryNames` maps each of those dates to the name the couple gives it
  (1 to 30 characters, one line; a date with no entry reads «Aniversario»):
  every key must be one of the anniversaries, so a date and its name are
  written together. A couple stored
  before keeps `inviterEmail`, `invitedEmail` and `inviterBirthday`; nothing
  reads them.
- Creating calendars: once paired, each phone creates the calendars its user
  builds, for the next time each occasion month comes: Christmas (December, with
  the 4 December anniversary inside), Valentine's Day (February) and the July
  anniversary for both, and the partner's birthday month only for the one who is
  not having the birthday. Each gets all its day documents. The rules accept a
  calendar only when `coupleId` names a complete couple of its builder and its
  recipient, and an update cannot change it. If one occasion fails, the others
  are still created.
- The ledger of the third X (`couples`): `payAccounts` maps each member's uid to
  the account where they get paid (Nequi or an account number), and each member
  writes only their own; `debtAmount` is the amount in pesos, which only the
  developer sets, from the Firebase console ("no lo pondré yo", answer 43): no
  member can write it, so it cannot change while a debt is open. `xCounts` maps each member's uid to their X as a builder, and `debts`
  maps a member's uid to their open debt (`amount` and `since`). The debt opens
  at the third X with the `debtAmount` of then (null if none was set); the X
  keep adding while it is open, and every three more add the `debtAmount` of
  then to it ("se van sumando"). A debt opened without an amount takes the
  `debtAmount` for every three X once one is set. Only the server writes `xCounts` and `debts`, except
  "Ya me pagó": the creditor removes the partner's debt and sets their X to 0 in
  one write. While a member owes ("no puede armar ni abrir, hasta pagar"), the
  rules deny them the surprise of a day they have not seen yet (no
  `opens/{dayId}`) and a new seen mark, and any create or update of a surprise
  in the calendar they build, except a voucher's redemption (answer 26); the days
  they saw stay readable. In the app, a debtor who taps a day already seen gets
  front B's day view with its conversation (46), and the debt notice only where
  the editor, the roulette or a surprise never opened would show. Storage does
  not enforce the block: without the surprise, the media path is unknown. An
  unpaid debt stays until it is cleared.
- Empty days (`emptyAt`, answer 29): a day gets its surprise before its
  midnight or never. The rules refuse a new surprise, and any change to a
  surprise's content (anything but a redemption), once the day's `unlockAt`
  has passed on the server clock, or once the day has `emptyAt`; only the
  server sets `emptyAt`. A surprise's own `unlockAt` must be its day's, and
  once the day has opened nobody deletes its surprise. Nobody deletes a
  calendar either, except a scratch one (`scratch: true`, check:lock's): the
  mark is set only when the calendar is created and never changes, the app and
  the midnight job ignore such a calendar, and only its builder deletes it and
  its days. The builder cannot choose that deadline: a stored day
  can be neither changed nor deleted, a new day must open at local midnight of
  its date (read from the calendar's `targetDate`, within an hour for a daylight
  saving change, and in the past when it is written after that midnight), and a
  calendar's `targetDate` and `timeZone` cannot change once set.
  The Cloud Function `judgeEmptyDays` (`functions/emptyDays.js`) runs at minute
  1 of every hour. It looks at the days that unlocked in the last 48 hours, in
  the calendars whose month is near. A day with no filled surprise (none, or one
  the roulette drew but nobody filled, by the app's `Surprise.isFilled`: a photo,
  a video's or an audio's file, or a body that is not blank), without
  `emptyAt`, and stored before its midnight (so its builder could fill it) is
  judged in one transaction: it gets `emptyAt`, its builder gets one more X,
  and every third X opens or grows their debt. Then the recipient gets a push
  notice ("El día N quedó vacío"), so they do not wait for that day's gift. A
  day already marked is never judged again, so a second run changes nothing.
  A calendar without `coupleId` gets `emptyAt` but no X, and so does a
  calendar in its grace month (answer 58): one created less than 15 days before
  00:00 of its month's first day in its zone, or once the month began. Its
  creation time is the document's `createTime`, which only the server sets; the
  recipient's notice then names no X.
- The album (requirement 11): once a calendar's month has ended in its zone,
  both members find it under "Álbum", the newest month first. Each day shows
  what it held (the surprise with its photos, the voucher's state, the
  challenge's proof, the day's conversation, closed by then), read-only: the
  album writes no seen mark. A day with `emptyAt`
  shows an ✕ (in the calendar's grid too) and, opened, "Este día quedó vacío"
  (front B's words for that day) with the X it cost. The rules apply as everywhere: a debtor's days never opened stay
  closed.

- `occasion`: `christmas`, `valentines`, `friendship` (Colombia's Día del Amor y
  la Amistad, the third Saturday of September), `anniversary`, `birthday`, or
  the id of the partner's personal day that picked the month (`womens-day`,
  `mens-day-co`, `mens-day-mx`, `engineers-day-co`, `engineers-day-mx`,
  `mothers-day-co`, `mothers-day-mx`)
  (`calendar/Occasions.kt`). A calendar covers the whole month of its
  `targetDate`, and the app counts down to that date. Christmas counts down to
  the 24th (`CHRISTMAS_DATE`).
- `timeZone`: an IANA id such as `Europe/Madrid`, the builder's zone when the
  calendar was created. Each day's `unlockAt` is local midnight of its date in
  that zone; the app falls back to the phone's zone when the field is missing.
- `palette`: the id of the colors the builder picked (front C).
- `scratch`: `true` only on the calendars `npm run check:lock` writes, set when
  the calendar is created and frozen after. The app and the midnight job skip
  such a calendar, and only its builder may delete it and its days.
- `dayId`: the two-digit day number, `01` to `31`. The grid shows every day of the
  month, even one without a day document.
- `type` is one of `message`, `photo`, `video`, `voucher`, `audio` or
  `challenge` (shown as Mensaje, Foto, Vídeo, Vale, Audio and Reto). The
  roulette stores it as soon as it is drawn, with the day's `unlockAt`, and
  adds the day to `days` if it is not there yet, so reopening the day never
  spins again; the rules refuse to change a stored type. On special days the
  builder picks it by hand. `title` and
  `body` are the written part of a message, a voucher or a challenge, and an
  optional caption for a photo, a video or an audio.
- `media` (video and audio): `path` of the file in Storage and its
  `contentType`. One file per day; a new upload gets a new name and replaces
  the old one. A video lasts 1 to 10 minutes and an audio 5 to 15 (the app
  checks it; the limits live in `surprises/MediaLimits.kt`). The phone
  compresses a video to H.264 MP4 at 720p (Media3 Transformer) before uploading
  it. A photo surprise written before `photos` existed names its one photo here.
- `photos` (photo): the Storage paths of 1 to 15 photos ("límite de 15"), in
  the order they show, each in the day's own folder and none twice (the rules
  check all three). The phone turns each photo into a JPEG of at most 2048 px.
  The builder adds photos and takes them out until the day opens.
- `redeemedAt` (vouchers): the server time when the builder marked it redeemed,
  after a confirmation, and only once the recipient has seen it, before it
  expires and before its day's month ends (answer 61: the month closes
  everything). It is set once and never removed; both see it.
- `expiresAt` (vouchers) and `dueAt` (challenges): the moment the voucher
  stops being redeemable and the challenge's deadline, set by the builder when
  building it ("depende del creador", "El plazo lo pone el creador"). The app
  asks for a date, from the day's own date to its month's last day, and stores
  the start of the next day in the phone's zone, so the date picked is the last
  valid one; the rules want it later than the day's `unlockAt`. There is no
  warning before a voucher expires; an expired one shows as "Vencido". A proof
  is no longer accepted after the deadline (answer 51) nor once the day's month
  has ended (answer 61); one sent late before that rule still shows as late.
  The month's end is the local midnight after its last day, computed from the
  day's `unlockAt` (`monthEndOf`, the same in both rule files and the app); it
  is exact for zones from UTC-11 to UTC+12, off by up to an hour on a daylight
  saving change later in the month, and wrong beyond that range (UTC+13 and
  up, UTC-12).
- Once the recipient has seen a surprise (`opens/{dayId}` exists), the builder
  can only redeem it: the rules refuse any other change, and the app shows the
  surprise as sent instead of the editor. The same holds from the day's
  midnight, seen or not: a change to the content would fill the day late.
- A challenge's proof is a photo or a video (at most 10 minutes) that the
  recipient sends after opening the day; it lives only in Storage (see below)
  and the builder sees it. There is no approval step yet.
- `opens/{dayId}` is written only by the recipient, and only from the
  surprise's `unlockAt`: `seenAt` (server time) once, when the recipient first
  opens a filled surprise. It never changes and nothing deletes it; its create
  ("seen") notifies the builder. Older documents may still hold a `reaction`
  (an emoji or a text), from before the conversation; the app no longer shows it.
- `opens/{dayId}/messages/{messageId}`, the day's conversation: both members
  write (`authorUid` is the writer, `sentAt` the server time), only on that day
  (24 hours from the surprise's `unlockAt`) and only once the recipient has
  opened it. The recipient's first reply has the id `firstReply` and 100 to 200
  characters, and the recipient writes nothing else before it; every other
  message has 1 to 1000. More than 60% of each message must be text, not emoji:
  the app checks that, not the rules. A message is never changed or deleted;
  each new one notifies the other member.
- The AI (`CLAUDE.md`, "AI", points 1, 3 and 4): three callable Cloud Functions
  in `functions/ai.js`, with the Anthropic key in Secret Manager
  (`ANTHROPIC_API_KEY`). Each checks the caller (the calendar's builder for
  `prepareIdeas` and `otherIdeas`, either member for `quickReplies`) and a cap
  per user per day (`aiUsage/{uid}`, server only: 100 days prepared, 40 "Otras
  ideas", 60 quick replies, counted in Bogotá's day).
  - `prepareIdeas({ calendarId, dayId? })`, Claude Opus 5.5: for the next 4
    days that can still be filled and hold no filled surprise (or that day
    alone), 5 lines of each of the six types, stored in `ideas/{dayId}` as
    `types.<type>.items`. `basis` is a hash of the prompts, so a change of
    hints or register prepares the days again. Returns `{ prepared, remaining }`;
    the app calls again while `remaining > 0` and the call prepared something.
  - `otherIdeas({ calendarId, dayId, type })`, Claude Sonnet 5.5 without
    thinking, streamed: the first new line replaces that type's lines and each
    next one is added as it finishes, so the app draws them as they arrive.
    Returns `{ count }`; lines already written stay if the call fails, and a
    refusal takes them back, leaving the type as it was (`count` 0).
  - `quickReplies({ calendarId, dayId, messageId? })`, Claude Opus 5.5: 5
    replies to the partner's message (or, without `messageId`, to the surprise,
    for the recipient once the day is opened). The text goes sanitized (both
    names as placeholders, put back in the replies; emails, links and numbers
    of six or more digits removed) and is never logged. Returns `{ replies }`.
  - Sexual content: an explicit message is never sent (no replies, no cap
    used) and an explicit hint is left out; the model answers a sexual request
    with a skip flag; a declined answer, or a line that sounds like an
    assistant ("lo siento", "como IA"), is dropped (`functions/aiText.js`).
  - Every line kept is sendable (more than 60% text, at most 200 characters).
    The hints live in `hints/{uid}` (`text` up to 1000 characters, `register`
    `tu` or `usted`), apart from `users/{uid}`, which the app rewrites whole.

Files in Storage (`storage.rules`), behind the same lock as the surprise:

| Path                                          | What                                   | Who writes                        | Who reads                                 |
| --------------------------------------------- | -------------------------------------- | --------------------------------- | ----------------------------------------- |
| `calendars/{id}/surprises/{dayId}/{fileName}` | the photo, video or audio of a surprise | builder creates; must match the type; never overwritten | builder always; recipient from `unlockAt` |
| `calendars/{id}/proofs/{dayId}/proof`         | the photo or video proving a challenge | recipient, from `unlockAt` until the deadline and the month's end; may replace it until then | builder always; recipient from `unlockAt` |

Limits: photos up to 10 MB (JPEG, PNG or WebP), videos up to 200 MB (MP4),
audio up to 50 MB. Files are read one by one (`get`); nobody lists a folder.
The surprise's `media.path` or its `photos` list names the current files. A
surprise file can only be created, and the builder may delete a file only when
the surprise no longer names it (a replaced video or audio, a photo taken out). Together with the freeze of a seen surprise in
`firestore.rules`, the file the recipient saw stays in place. The builder can
still delete the whole surprise document while its day is still ahead; the app
never does, and the seed relies on it to rewrite its test surprises. A
surprise's `unlockAt` is always its day's, so a file opens with its day.

## Deploy

```sh
firebase deploy --only firestore:rules,storage
(cd functions && npm ci && npm test)   # the midnight job and the AI's text checks (a fake Anthropic client)
firebase functions:secrets:set ANTHROPIC_API_KEY   # once, by the user: the key never goes in the repo
firebase deploy --only functions
```

The AI functions need the secret: until it is set, `--only functions` stops
at them. To deploy the others alone, name them:
`firebase deploy --only functions:noticeSeen,functions:noticeMessage,functions:judgeEmptyDays`.

Deploy the rules before the midnight job: the job relies on them to refuse a
surprise after its day's midnight. Once the job runs, the test accounts get X
for the empty test days: run `npm run seed` before `npm run check:lock`.
