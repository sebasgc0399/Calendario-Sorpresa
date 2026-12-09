# Front C: look and notices

Objective: front C of the working agreement in `CLAUDE.md`: the builder's colors, the notices, the half-screen window and AI point 2, plus two fixes seen on the phone.
Branch: `feat/look-notices` (worktree `../calendario-sorpresas-c`). Delivery: the parent merges each task into `main` once it works and brings the other fronts up to date.
Test runner: Gradle from `android/` (`./gradlew :app:assembleDebug`, `:app:testDebugUnitTest`); the lock is proven with `npm run check:lock` against the cloud, only with the user's OK.

## Specs

- **S1** Front C, verbatim from the working agreement: "C, look and notices: colors chosen by the builder, the "surprise waiting" notification, the half-screen window in the app, the "seen" and reaction notices, and the reminder to fill the month (see Notifications above), with the AI rescue ideas (AI point 2)."
- **S2** Two fixes seen on the phone, verbatim from the user: "el teclado tapa la contraseña y el botón "Entrar", y "Salir" tarda unos 3 s sin avisar." From the phone run (L9 of `kotlin-frontend.md`): "Salir" can also be tapped twice.
- **S3** Requirement 8: "quien arma es quien elige el color" (18), for example "en tonos rosas o azules" (8); the recipient sees them.
- **S4** Requirement 7: two notices, a notification that a surprise is waiting, and a half-screen window inside the app when it is opened (option C in 12: not a system overlay).
- **S5** Requirement 4, verbatim: "la cuenta empieza desde 15 días antes de que inicie el mes"; "en noviembre para diciembre, se daría desde octubre un aviso para completar ambos meses" (4). The reminder goes to the builder (confirmed in 19: "exacto").
- **S6** Notifications, verbatim from `CLAUDE.md`: "The phone itself schedules the time-based notices as local notifications: "a surprise is waiting" at midnight (to the recipient) and the reminder to fill the month (to the builder). Android 12+ may deliver an inexact alarm about 10 minutes late; an exact one needs a permission the user grants by hand. A late notice reveals nothing early: the server clock keeps the lock." and "The notices that start on the other phone, "seen" and reactions (to the builder), go through Firebase Cloud Messaging, sent by Cloud Functions triggered by Firestore writes. No scheduled Cloud Functions."
- **S7** AI point 2, verbatim from `CLAUDE.md`: "The rescue before midnight, in the background, with Opus 5.5: when tomorrow is still empty, the phone's evening job asks for ideas before it shows the reminder, so the reminder arrives with ideas ready." It reuses front B's ideas function.
- **S8** Data contract with front B (parent decision): the recipient writes `calendars/{calendarId}/opens/{dayId}` with `seenAt` when it opens a day and adds `reaction` (`emoji` or `text`, with `at`); this front's functions trigger on its create ("seen") and update (reaction).

## Tasks

| ID | Specs | Route | Status | Commit / evidence |
|---|---|---|---|---|
| T1 | S2 | delegated (writer C; three parallel fronts) | done | `81a2af2`; debug and release builds pass (L3) |
| T2 | S3 | delegated (writer C) | done | `c76afba` (palettes, picker, save), `a75e379` (wiring); debug and release builds pass (L3, L4) |
| T3 | S4, S5, S6 (local part) | delegated (writer C) | partial: local notices done; the half-screen window waits for front B's `opens/` contract | `c5acc48`; debug and release builds and lint pass (L4) |
| T4 | S6 (FCM part), S8 | delegated (writer C) | open; after front B's T1 and `functions/` merge | |
| T5 | S7 | delegated (writer C) | open; after front B's T3 merges | |

- **T1**: the sign-in form stays visible above the keyboard (Google button, test form with its password and "Entrar"); "Salir" shows "Saliendo…", cannot be tapped twice, and keeps the current order (clear the credential, then sign out of Firebase).
- **T2**: the palettes (pinks, blues and more), the builder's color picker that saves `palette` on the calendar, and the theme that applies it for both members. Front A adds `palette` to the `Calendar` model.
- **T3**: the local notifications (midnight "surprise waiting" for the recipient, the fill-the-month reminder for the builder from 15 days before the month) and the half-screen window when the app opens with a surprise waiting.
- **T4**: the FCM token per user (`users/{uid}`, a `firestore.rules` change: independent verifier) and the "seen" and reaction notices from Cloud Functions.
- **T5**: the evening rescue with AI ideas.

## Log

- **L1** (2026-12-08) User request, verbatim: "Siguiente: los tres frentes en paralelo, como dice el acuerdo de trabajo de CLAUDE.md: - A, calendario. B, sorpresas, con los puntos 1 y 3 de IA. C, aspecto y avisos, con el punto 2 de IA. - Un worktree y una rama por frente, y un subagente por frente. Integra en main cuando cada frente funcione y pon al día a los demás. - Al frente C súmale dos detalles que vi en el celular: el teclado tapa la contraseña y el botón "Entrar", y "Salir" tarda unos 3 s sin avisar. Reglas: pregúntame solo las decisiones que son mías, de a una y con tu propuesta. Las técnicas las tomas tú y me las cuentas en una línea. Tests, los mínimos: lo que hay que probar es el candado. Desplegar, sembrar o correr check:lock necesita mi OK."
- **L2** (2026-12-08) Plan approved by the user ("Si"). Parent decisions: "Salir" keeps the order verified in T3 of `kotlin-frontend.md` and adds feedback; new libraries inside the decided stack (Firebase Messaging, WorkManager); the `opens/{dayId}` contract in S8. Front A is rewriting `CalendarScreen.kt`: this front touches it only at the sign-out call site and, in T2, where the palette is applied.
- **L3** (2026-12-08) Writer C, T1 and T2 (own files). Decisions:
  - Keyboard: the content takes `padding(padding).consumeWindowInsets(padding).imePadding()` in `MainActivity` (the Compose insets pattern under a `Scaffold`), so every screen ends above the keyboard.
  - Keyboard: `android:windowSoftInputMode="adjustResize"` on the activity, so Android 10 and older (minSdk 26) report the keyboard as IME insets instead of panning.
  - Keyboard: the debug form brings itself into view (`BringIntoViewRequester`) on each step of the keyboard animation while it has focus, so "Entrar" ends up visible, not only the focused field.
  - "Salir": `auth/SignOutButton.kt` shows "Saliendo…", is disabled, and checks its flag inside `onClick` too (a second tap can arrive before the disabled button is drawn); it calls `signOut(context)` unchanged in its own `rememberCoroutineScope`, and the busy state is never reset because the sign-out removes the screen.
  - `CalendarScreen.kt`: only the `SignOutButton()` line and its import changed; `Header`'s `onSignOut` parameter, its lambda, and the `signOut` and `TextButton` imports are now dead, left for front A's rewrite or the merge.
  - Palettes: six, with stable English ids `classic` (today's look, the default), `rose`, `blush`, `blue`, `sky`, `lavender`; Spanish labels "Clásico", "Rosa", "Rosa palo", "Azul", "Celeste", "Lavanda". Each maps to the same Material 3 roles as today (surfaceVariant = locked, onSurfaceVariant = muted).
  - Contrast: in the five new palettes white on primary is 5.5:1 or more and muted on locked 4.8:1 or more; the classic look keeps its muted on locked at 3.7:1 (unchanged, below 4.5:1 for the 22sp day number).
  - `CalendarioTheme(paletteId: String? = null)` provides `LocalPalette`; the grid should read `LocalPalette.current.locked` and `.muted` instead of the top-level `Locked` and `Muted`, which stay for now.
  - `ui/ColorPicker.kt`: presentational radio group (`selectableGroup`, rows with `Role.RadioButton`, a decorative grid preview hidden from TalkBack); the caller saves.
  - `savePalette(calendarId, paletteId)` lives in `ui/theme/PaletteRepository.kt` (the allowed surface); it rejects unknown ids and updates only `palette`. The parent may move it to `calendar/` when wiring.
  - Checks: `./gradlew :app:assembleDebug :app:assembleRelease` passed after T1 (only warning: the existing `PasswordVisualTransformation` deprecation in the debug form) and after T2. No tests added (the user's minimum; these tasks do not touch the lock). Not run on a phone yet.
  - Next: the parent wires `ColorPicker` and `CalendarioTheme(paletteId)` after front A's T1 adds `palette` to `Calendar`; then T3.
- **L4** (2026-12-08) Writer C, T2 wiring and the local part of T3, on `main` `901fb8d` (fronts A T1 and C T1-T2 merged). Decisions:
  - Wiring: `CalendarScreen` wraps its content and the surprise dialog in `CalendarioTheme(paletteId)` with the shown calendar's `palette`, inside a `Surface` that paints the palette's background and text color; with both roles, each calendar shows its own builder's colors.
  - Builder entry: `ui/PaletteAction.kt`, a "Colores" button under the calendar info (only when `isBuilder`) that opens `ColorPicker` in an `AlertDialog` ("Colores del calendario", "Listo").
  - Saving: optimistic; the choice shows at once through `chosenPalettes` (by calendar id) in `CalendarScreen`, `savePalette` runs in the action's scope, and a failed save goes back to the last saved palette with "No se pudieron guardar los colores. Inténtalo de nuevo.". Offline, Firestore queues the write and the colors stay.
  - The recipient sees a new palette on the next load of the calendar screen; there is no live listener.
  - `ColorPicker` lost its own heading and hint (the dialog has them), and its labels use `onSurface`.
  - `tertiary` (the special days' border): gold `0xFF8C6400` for classic, rose, blush and lavender, amber `0xFFA15C00` for blue and sky; 3.9:1 or more on every locked tile and 4.8:1 or more on every background.
  - Classic `Muted` is now `0xFF6A5B5E` (was `0xFF7A6A6D`): 4.7:1 on `Locked`, 6.1:1 on `Paper` (parent decision).
  - The strip under the status bar keeps the outer theme's classic background, because the palette is applied inside `CalendarScreen` and not in `MainActivity`'s `Scaffold`.
  - Notices: `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP)`, inexact and allowed in Doze. It never goes off before its time; on Android 12 and later the docs promise it "within one hour of the supplied trigger time, unless any battery-saving restrictions are in effect such as battery saver or Doze", and Android 8 to 11 may defer it longer (corrected in L5 from "up to about 15 minutes late in Doze"; the parent updates `CLAUDE.md` after measuring on a phone); no exact-alarm permission and no new dependency (no WorkManager).
  - Recipient: one "¡Tienes una sorpresa esperando!" notice at each day's `unlockAt` still ahead, "Ya puedes abrir el día N de «título»."; one notification per calendar, a newer day replaces the older one.
  - Builder: a reminder at 20:00 in the phone's zone every evening from 15 days before the month to the eve of its last day; it is planned only while some day ahead has no surprise, and checked again in Firestore when it goes off (7 s limit; on failure it goes out without a count).
  - The reminder text gives the count: "A «título» le faltan N días por llenar.", "le falta 1 día", or "Revisa si a «título» le faltan días por llenar." without a count.
  - Data: reuses front A's `loadUserCalendars`, `loadMonth` and `Calendar.month()`; the only new query is `loadFilledDayIds` (`calendars/{id}/surprises` ids, builder only) in `notifications/NoticeRepository.kt`.
  - Plan: rebuilt from Firestore on every app start and sign-in (`NoticeSetup` in `MainActivity`), saved as JSON in SharedPreferences, and the earliest 64 notices ahead are armed. Each notice arms the next ones; the boot and app-update broadcasts arm the saved plan again without the network. Sign-out cancels everything.
  - Safety: the alarm receiver is not exported; the boot receiver is exported only for `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` and ignores other actions. PendingIntents are explicit and immutable, and a notice goes out only if the signed-in user is the one who planned it.
  - Permission: `POST_NOTIFICATIONS` is requested on every app start while not granted (Android stops showing the dialog after two denials); notices stay scheduled and are just not posted without it.
  - Channels: "Sorpresas esperando" and "Recordatorios para llenar", both at default importance (with sound).
  - Icon: the launcher's gift-box foreground is used as the small icon; `res/drawable` was outside this round's surface.
  - Seam for front B: when the builder fills a day, calling `rescheduleNotices(context, uid)` drops the reminders of a full calendar right away (today, the app-start rebuild and the check when a reminder goes off handle it).
  - Checks: `./gradlew :app:assembleDebug :app:assembleRelease` passed after the wiring and after T3 (with `lintVitalRelease`); `./gradlew :app:lintDebug` gives 0 errors and 3 older warnings, none in the new code. No tests added (the user's minimum). Not run on a phone yet.
  - Next: the half-screen window (S4) and the FCM notices (T4) after front B's `opens/` contract; the evening AI rescue (T5) after front B's T3.
- **L5** (2026-12-08) Writer C, the verifier's fixes to the local notices (T2-T3 merged in `main` `2a71adb`, no blockers):
  - An empty day no longer announces a surprise: when the recipient's alarm goes off, the receiver reads `surprises/{dayId}` with front B's `fetchSurprise` (7 s limit). Only a successful read posts "¡Tienes una sorpresa esperando!"; a denial (locked or missing, which the rules treat alike), a failure or the time limit posts "Se abrió un día de tu calendario" / "Ya se abrió el día N de «título»."
  - The chain cannot break: `NoticeAlarmReceiver` arms the next notices in a `finally` around the delivery, and a `CoroutineExceptionHandler` logs an unexpected failure instead of crashing the app in the background.
  - Small icon: `res/drawable/ic_notification.xml`, a one-color 24 dp gift box (the ribbon is the gap between the halves), instead of the launcher foreground.
  - L4's lateness statement is corrected to the docs' wording (one hour on Android 12+ outside battery saver and Doze; longer possible on Android 8-11).
