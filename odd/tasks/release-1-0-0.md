# Release 1.0.0: the signed app and a clean database for the couple

Objective: version 1.0.0, signed for release, installed on both phones, with Firestore and Storage wiped so the user and the partner start from nothing.
Branch: `feat/release-1.0.0` from main `43e40cd` (worktree `D:/Project/calendario-sorpresas-r`). Delivery: work-unit commits, merged into main by the parent; tag `v1.0.0` on main at go-live. Test runner: `./gradlew assembleRelease testDebugUnitTest` (JAVA_HOME = Android Studio's jbr), `npm test` in `functions/`, `npm run lint`.

## Specs

- **S1** Signed release, version 1.0.0. The user, verbatim: «Configura la versión firmada para mi pareja, cuando sea posible y dejar todo listo y la BD, para ya usarlo mi pareja y yo, que sera la version 1.0.0». The keystore and its passwords stay outside every repo, in `~/.android/keys/calendario-sorpresas/` (`release.jks` and `keystore.properties`). `versionName` is "1.0.0" and `versionCode` is 10000 (major * 10000 + minor * 100 + patch). R8 stays off (assumption: the app was tested unshrunk; shrinking needs its own keep rules and pass).
- **S2** Google sign-in works on the signed build: the release SHA-1 and SHA-256 are registered on the Firebase Android app.
- **S3** The database. The user, verbatim (2026-12-12): «la idea es borrar todos los datos storage y BD, cuando lo vaya a usar con mi pareja». Now: «dejar todo listo y la BD, para ya usarlo mi pareja y yo». Firestore and Storage are wiped at go-live. Auth accounts stay (assumption: the wipe names only Storage and the database; the real accounts sign in with Google, and the test accounts keep `npm run check:lock` working).
- **S4** «cuando sea posible»: the wipe and the install come after window 2 and its fixes are on main, and after a smoke pass on the release build.
- **S5** Window 2 moves to the emulator. The user, verbatim: «Sabes mejor, yo usar mi celular mejor trabaja con el emulador, porque pronto ire a dormir, espero que tengas mi aplicacion para mañana».
- **S6** Before real use (the parent's advisories, L7 of ux-contract.md and engram 8201):
  - New accounts stop after both real accounts exist: the user unticks «Enable create (sign-up)» in the Firebase console (Authentication, Settings, User actions). A sign-up probe must then fail. This closes the Email/Password hole (setsOwnEmail trusts token.email) and strangers' AI calls.
  - App Check is not enforced in 1.0.0 (decision): the app has no App Check client, the APK is sideloaded, and a wrong Play Integrity setting would lock both phones out. With sign-up off, only the four known accounts can call the AI.
  - A day document written after its midnight but due after the calendar existed is judged empty with grace (no X); days before the calendar's creation stay unjudged, as today.
- **S7** Install: the user's phone has the debug app (another signer), so 1.0.0 installs only after uninstalling it once. The user, verbatim: «Sí, desinstálala mañana e instala la 1.0.0». This is a one-time exception to the never-uninstall rule, for this install only. The partner's phone gets the APK file from the user.

## Tasks

| ID | Specs | Route | Status | Evidence |
|---|---|---|---|---|
| T1 | S1 | inline (parent) | done | d592a50; `apksigner verify` shows SHA-1 7428e12f…, `aapt` shows versionCode 10000, versionName 1.0.0; 1112 unit tests, 0 failures |
| T2 | S2 | inline (parent) | done | `firebase apps:android:sha:list` shows SHA_1 7428e12f… and SHA_256 f6cf397f… |
| T3 | S6 (late days) | inline (parent) | done, deployed | e490e9f; RED 2 of 43, GREEN 43 of 43 (`npm test` in functions); oxlint exit 0; `firebase deploy --only functions:judgeEmptyDays` from 7c6f5a3: "Successful update operation" |
| T4 | S1 | inline (parent): README, how to build and back up | done | d592a50 |
| T5 | S4, S5 | AO: window 2 on the emulator and its fixes; parent: merge, release build, smoke on the emulator (Google sign-in with the release key) | done, except sign-in and item 10, which move to the phone | 7c6f5a3; release smoke step 1 PASS, install PASS, sign-in NOT RUN (the emulator has no Google account) |
| T6 | S3 | parent | done | Storage: 43 objects under `calendars/` removed, then `ls` matches no objects. Firestore: deleted aiUsage, calendars, couples, users; a second run lists no collections |
| T7 | S6 (sign-up), S7 | user: console toggle, installs; parent: probe | open | |
| T8 | S1 | parent: tag v1.0.0 on main | open | |

## Log

- **L1** 2026-12-13 21:55, the user, verbatim: «Configura la versión firmada para mi pareja, cuando sea posible y dejar todo listo y la BD, para ya usarlo mi pareja y yo, que sera la version 1.0.0».
- **L2** Keystore created by a script that never prints the password (PKCS12, RSA 4096, alias `calendario`, valid 10000 days). SHA-1 74:28:E1:2F:1A:33:BE:1F:E6:F9:C5:A9:30:1C:FE:35:1E:A2:D6:05 and SHA-256 F6:CF:39:7F:75:36:E8:B7:98:35:85:A2:6B:1C:0F:AC:08:3B:94:CD:AD:A0:D6:1C:75:17:C3:FC:01:9B:D5:97, both registered on app 1:1005617935926:android:16929e7a76bf937b278a97.
- **L3** 2026-12-13 22:05, the user, verbatim: «Sabes mejor, yo usar mi celular mejor trabaja con el emulador, porque pronto ire a dormir, espero que tengas mi aplicacion para mañana». AO was told: window 2 on the emulator, hands off the phone.
- **L4** AO started window 2 at 22:02 on emulator-5554 (AVD calendario_pixel, signed in as 104bZ, time zone America/Bogota, density 450). NEEDS USER: sounds, haptics, Samsung UI. nqYS day 14 runs after 00:00.
- **L5** Next, tomorrow: merge AO's fixes and this branch into main; build the release from main; smoke it on the emulator once window 2 is over (the debug app must go first there: another signer); deploy judgeEmptyDays; wipe; tag v1.0.0; the user installs and pairs; the user unticks sign-up; the parent runs the sign-up probe.
- **L6** 2026-12-13, the user, verbatim: «Sí, desinstálala mañana e instala la 1.0.0». S7 updated: the parent uninstalls the debug app from R5CW30T2FDV once, on 12-14, then installs 1.0.0 (check the signer is 7428e12f… first).
- **L7** UX reviewed window 2's 55 emulator shots and sent AO 12 fixes and 3 nits, with no new texts. It reverses one ruling: «Salir de la cuenta» becomes a full-width 52 dp Secondary with the exit icon (no red, no confirmation). The parent agreed and set the gate: all 12 fixes are in 1.0.0; the nits go in only if done by the morning of 12-14, otherwise in 1.0.1.
- **L8** UX corrected the count: the addendum has 14 fixes, plus 3 nits under item 15. The gate, on UX's recommendation: items 1–12 must ship in 1.0.0. Items 13–14 (typographic polish around «·») and the nits are best effort, otherwise in 1.0.1. AO was told.
- **L9** AO's feat/ux-app head c495550 (suite 1116/0, assembleDebug OK) holds X1, X2, the dark «Actualizando…» toast and its docs. The addendum runs in 3 parallel writers (feat/ux-w2-account, feat/ux-w2-picker, feat/ux-w2-day), then one re-shoot on the emulator, which stays busy until then. Ruling on F1 (no veil or scale for a press during the back's 300 ms tail; the tap still opens B; a 600 ms hold opened nothing, timed by adb to ±100 ms): no change in 1.0.0, re-checked with a finger on the phone for 1.0.1.
- **L10** Go-live prepared:
  - Storage holds only `calendars/` (16.7 MB) in gs://calendario-sorpresa.firebasestorage.app. gcloud is signed in as the user.
  - The wipe: `gcloud storage rm --recursive gs://calendario-sorpresa.firebasestorage.app/calendars --project calendario-sorpresa`, then `firebase firestore:delete --all-collections --force --project calendario-sorpresa`.
  - The sign-up probe (scratchpad `signup-probe.mjs`, run with `node --input-type=module <` from the repo root) tries a throwaway Email/Password sign-up. Run tonight, it said `OPEN` and deleted the account again. After the user's toggle it must say `CLOSED: auth/admin-restricted-operation`.
  - An independent verifier is checking T1 and T3 (high-risk items 2 and 5: the signing key and the release).
- **L11** The verifier found no blockers. S1, S2 and the late-days part of S6 PASS; the rest is not yet due.
  - Evidence: the functions tests pass 43 of 43. A differential against 43e40cd showed 8 of 168 isDue cases and 32 of 648 judgeDay cases changed, all of them the intended late day in an existing calendar. No secret is in the repo's history.
  - Advisories fixed in d278313: a keystore.properties without storeFile no longer breaks every build (signingReport probe: release "Config: none", debug unchanged), and the README says storeFile must be an absolute path.
  - Accepted for 1.0.0: a day repaired more than 48 h after its midnight stays unjudged, as before, because LOOKBACK_MS is 48 h.
  - The verifier's scratch was removed; the node_modules junction was unlinked first.
- **L12** Gate addition (UX, found by AO while rechecking X2): at 100 % the notebook rules on «Cuenta y monto» and in the message field cross the lowercase letters, so they read as a strikethrough. Ruling: must-ship for 1.0.0, each rule 2 dp under its line's baseline, with a test. Fallback: revert X2 (49a5a6e). Never ship rules that cross the letters.
- **L13** UX corrected the fallback with evidence: the crossing at 100 % predates X2 (shot account__ledger-page__fs1.0, taken before X2), so reverting X2 is strictly worse. New fallback, only if the baseline fix misses the morning: keep X2; draw «Cuenta y monto»'s card without rules (plain paper, the same margins, the margin line); the message field keeps its rules only if tonight's crop shows them under the baseline at fs 1.0 and 1.3. AO was told.
- **L14** (2026-12-14, past midnight) Window 2 is closed:
  - AO's feat/ux-app 3478e19 (1151 tests, 0 failures) holds items 1–15 and the notebook rules ruled per line (d45cb9c, +2.46 to +2.48 dp under every baseline at fs 1.0 and 1.3). UX signed off.
  - It was merged into main (7c6f5a3; the secret scan of the diff came back clean), and this branch fast-forwarded to it.
  - The release built from 7c6f5a3: 1151 tests, 0 failures; signer SHA-1 7428e12f…; versionCode 10000; versionName 1.0.0; sha256 8ea5c8a43f204b84…. It was copied to the user's Downloads as `calendario-sorpresas-1.0.0.apk`.
  - judgeEmptyDays was deployed.
  - Test day 26 on 104bZ was freed for the roulette shot: its type-only surprise was deleted as the builder.
  - AO runs the release smoke on emulator-5554, steps 1–6 (signer, install, Google sign-in, grids, item 10 at fs 1.0 and 1.3, one spin for 15a, sign-out). Step 1 passed.
  - For 1.0.1: A14 (F1), A15 (the quick reply's dash), A16 («paga» alone on its line at fs 1.3).
- **L15** The release smoke on emulator-5554 (AO):
  - Results: the signer and the install PASS; the app is not debuggable. Google sign-in was NOT RUN: the emulator has no Google account, and Credential Manager went to the add-account page.
  - Why the debug build had been signed in: 104bZ and nqYS are Email/Password test accounts, through the debug-only form. So they are not the user's real Google account.
  - AO found that the local google-services.json lists only the debug SHA-1. The parent checked the live config (`firebase apps:sdkconfig ANDROID`): it lists Android OAuth clients for both 7428e12f… (release) and fe24d4cb… (debug). Credential Manager uses the unchanged web client ID, so no rebuild is needed.
  - Ruling: the user's first Google sign-in on the phone is the proof of S2. Item 10 is shot on the phone before the first spin, with the user present (a screenshot only). Nobody types the test credentials (.env.local is off limits). AO signed out and force-stopped the release app on the emulator; no cloud writes.
- **L16** (2026-12-14 ~00:50) The wipe, authorized by L1 and the 2026-12-12 quote in S3:
  - Storage: `gcloud storage rm --recursive` removed the 43 objects under `calendars/` (nothing else was in the bucket), and a later `ls` matches no objects.
  - Firestore: `firebase firestore:delete --all-collections --force` deleted aiUsage, calendars, couples and users, and a second run lists no collections.
  - Auth accounts stay. `npm run check:lock` would now fail until a re-seed, and the seed is not run again on the live project.
- **L17** (2026-12-14 ~01:00) The user connected the phone, then stopped the install before anything changed (the one command was a read-only check): «Yo me esperare a mañana, ya ire a dormir». Then: «Pues mañana ya deberiamos tener la version 1.0.1, o a menos que quieras mejorarla mas o pulirla». Decision:
  - Tomorrow's install is 1.0.1 (versionCode 10001): AO's A15 (the quick reply's dash aligned with the first line) and A16 (a balanced break for «A la tercera, se paga»), test-first with JVM tests.
  - A14 stays out: it needs a finger on the phone.
  - No screen pass: the cloud is production.
  - The one-time uninstall authorization (L6) carries over to this install.
- **L18** (2026-12-14) 1.0.1 built:
  - feat/1.0.1-polish 67598e2 (A15 1552698, A16 f9b9eb1; 1156 tests, 0 failures) merged into main (21c9e13). The parent checked that AppType.body is the theme's bodyLarge, so the idea text keeps its style.
  - Version bumped to 1.0.1 / 10001 (3fb1378); main 2997dee pushed.
  - The release built from 2997dee: 1156 tests, 0 failures; signer SHA-1 7428e12f…; versionCode 10001; versionName 1.0.1; sha256 8610f647b0036e58…. Gradle reported 7 h 22 m, because the PC slept mid-build.
  - It was copied to the user's Downloads as `calendario-sorpresas-1.0.1.apk`. Tag v1.0.1 sits at 2997dee and was pushed.
  - A15 and A16 are not seen on screen yet: check them on the phone with real data.
