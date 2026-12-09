# Kotlin frontend

Objective: replace the web frontend with a native Android app in Kotlin; Firebase stays as the backend.
Branch: main (working agreement: the skeleton goes in series on main). Delivery: ask-on-risk, forecast ~900 authored lines.
Test runner: Gradle from `android/` (`gradlew.bat :app:assembleDebug`, `:app:testDebugUnitTest`); the lock is proven with `npm run check:lock`.

## Specs

- **S1** The frontend becomes a native Android app in Kotlin: "si, pasemos el frontend a Kotlin". Firebase stays as the backend: the user answered "si" to "¿Pasamos el frontend a Kotlin nativo para Android y mantenemos Firebase como backend?". The app lives in `android/`; the web frontend (`src/`, Vite, PWA) is removed once the Kotlin app reaches the skeleton's features.
- **S2** Android only: "No se va usar en iphone".
- **S3** Sign-in as decided for the web ("si, vamos así"): Google for the two real users, Email/Password only for the test accounts, whose form shows only in debug builds.
- **S4** Same backend contract as the web skeleton: `calendars/{id}`, `calendars/{id}/days/{dayId}`, `calendars/{id}/surprises/{dayId}`; `firestore.rules` is unchanged and remains the only lock. The app shows the user's calendar grid, marks locked days, and opens a surprise in a dialog; a permission-denied read shows the day as still locked.
- **S5** Scope: this feature migrates the skeleton only (sign-in, grid, surprise dialog). The partner's requirements in `CLAUDE.md` belong to fronts A, B and C afterwards.

## Tasks

| ID | Specs | Route | Status | Commit / evidence |
| -- | ----- | ----- | ------ | ----------------- |
| T1 | S1, S2 | inline | done | Android project in `android/` (AGP 9.5.3, Gradle 9.9.3, Compose); `:app:assembleDebug` BUILD SUCCESSFUL, `app-debug.apk` 13 MB; commit `feat: scaffold the Android app in Kotlin` |
| T2 | S1, S3 | user | done | App registered in project `calendario-sorpresa`; `google-services.json` in `android/app/`; Google and Email/Password providers enabled. The file has the web client (type 3) but no Android client (type 1): re-download it after checking the SHA-1 |
| T3 | S3 | inline | done | Google through Credential Manager + Firebase Auth; the test account form lives in `src/debug`, `src/release` has an empty one. `assembleDebug` and `assembleRelease` BUILD SUCCESSFUL; "Cuenta de prueba" found 1 time in the debug dex, 0 in the release dex; commit `feat(android): sign in with Google and debug-only test accounts` |
| T4 | S4 | inline | done | `calendar/CalendarRepository.kt` (first calendar by `memberUids`, days by `number`), `surprises/SurpriseRepository.kt` (PERMISSION_DENIED -> `Locked`), `SurpriseDialog`, grid with lock marks; `firebase-firestore` from the BoM. Both builds BUILD SUCCESSFUL; not run on a phone; the lock itself is proven by `npm run check:lock`, not yet run; commit `feat(android): show the calendar grid and open surprises` |
| T5 | S1 | inline | pending | Remove the web frontend; README and CLAUDE.md point to `android/` |

Route evidence: every task stays inline (one understood change at a time, no parallel units; Writer trigger not met).

## Log

- **L1** (2026-12-08) User request, verbatim: "si, pasemos el frontend a Kotlin y esto respondio".
- **L2** (2026-12-08) Toolchain found: Android Studio AI-261 with JDK 21 in `jbr`, SDK platforms android-36/36.1/37.0, build-tools up to 37.0.0, adb; no device attached. Versions from Google Maven and Gradle: AGP 9.5.3, Gradle 9.9.3, Compose BOM 2026.12.00, Firebase BoM 35.2.0, google-services 4.6.0, Kotlin Compose plugin 2.5.0 (built-in Kotlin aligns KGP to it). Next: T1.
- **L3** (2026-12-08) T1: the Gradle 9.9.3 wrapper jar matches the SHA-256 published by Gradle. The current AndroidX and Compose libraries require compileSdk 37.1 or later; set `compileSdk { version = release(37) { minorApiLevel = 2 } }` (targetSdk stays 36) and AGP installed platform android-37.2 by itself. applicationId `com.calendariosorpresas.app`, minSdk 26. `google-services.json` is ignored by git, like `.env.local`. Next: T2 needs the user (Firebase console).
- **L4** (2026-12-08) T2 done by the user (screenshots: app registered, providers enabled). T3: credentials 1.6.0 (latest stable; Maven `release` points to 1.7.0-alpha03), googleid 1.2.1, Firebase BoM 35.2.0 (`firebase-auth`), google-services 4.6.0, kotlinx-coroutines-play-services 1.11.0. API checked with Context7 (firebase/quickstart-android): `GetSignInWithGoogleOption(default_web_client_id)` -> `GoogleIdTokenCredential` -> `GoogleAuthProvider.getCredential` -> `signInWithCredential`; sign-out also calls `clearCredentialState`. No unit test: sign-in needs a device and Google Play services, none attached; structural checks instead (both builds, dex strings). Not yet run on a phone. Next: T4.
- **L5** (2026-12-08) T3 touches auth (Risk item 2), so an independent verifier reviewed `40c4925`: S3 met, no blockers; the release dex has no test form strings. Advisory applied: sign-out now clears the Credential Manager state before `FirebaseAuth.signOut()`, because signing out removes the signed-in screen and cancels its coroutine. Advisories kept: the rules let any Google account sign in and create a calendar (allowlist proposed earlier); the debug form reports every Firebase error as wrong credentials.
- **L6** (2026-12-08) T4 ported from the web skeleton with the same copy and the same contract; `firestore.rules` untouched. The UI lock is cosmetic (`Instant.now()` once per visit); a read the rules reject shows "Todavía no. Esta sorpresa aún está cerrada.". API checked with Context7 (Firebase docs: `firebase-firestore` via BoM 35.2.0, `getTimestamp` returns `Timestamp?`). One `packageDebug` run failed with an APK splitter error and passed on rerun with no change (likely a Windows file lock). Warning kept: `PasswordVisualTransformation` with `OutlinedTextField` is deprecated in the current Compose BOM (debug-only test form). The user decided notifications (CLAUDE.md, commit `000ce87`). Next: run on a phone with the test accounts and the seed (needs the user's OK), then T5.
