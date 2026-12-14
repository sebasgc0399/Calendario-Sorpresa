# UX full-app audit batch (K1–K12)

Objective: the «Asistente UX y UI» full-app correction batch K1–K12 with texts 91–100, built before the batched phone pass.
Branch: `feat/ux-app` (worktree `D:/Project/calendario-sorpresas-e`); each unit is written on its own branch and worktree, then merged here. Delivery: work-unit commits; the parent session merges `feat/ux-app` into main (its decision). Test runner: JVM JUnit 4 through `C:/Users/fuelc/AppData/Local/Temp/claude/s/414259280602/scratchpad/gw-locked.sh <worktree> <log> <args>`.

## Specs

Every fenced block is copied character for character from UX's batch (`C:/Users/fuelc/AppData/Local/Temp/claude/s/414259280602/scratchpad/ux-audit-batch.md`, received 2026-12-13). Paths in it are relative to `android/app/src/main/java/com/calendariosorpresas/app/`. Text outside the fences is a pointer or an "(assembler's note)", never a requirement.

### S0. The user's words and the bar

```
Take it after the phone pass. Paths are relative to android/app/src/main/java/com/calendariosorpresas/app/ in worktree e (feat/ux-app). This comes from the user's feedback, relayed verbatim by the parent: «no me gusta esos botones asi de simples que ni parecen botones sino texto con hipervinculo, y ademas hay demasiado espacio en la pantalla … deberia quedar impecable toda la app».
```

### S1. Foundations (F1–F10)

```
## 1. Foundations (one unit, before any migration)
F1 Theme (ui/theme):
- `Shapes(small = 6.dp)`.
- `outline` = the palette's muted at 100 %.
- The type scale in section 6.
- A unit test over EVERY palette:
  - outline vs background ≥3:1;
  - text colours vs background ≥4.5:1;
  - white on busy primary (85 %) ≥4.5:1;
  - onSurfaceVariant on surfaceVariant ≥4.5:1.
F2 New file ui/AppButtons.kt. All corners use shapes.small. Every height uses heightIn, never a fixed height:
- Primary: filled primary, min 52, full width, Alfa 18/22, tinted 4 dp shadow (1 dp when pressed).
  - busy = primary at 85 % with a busy label (5.48:1).
  - enabled=false = surfaceVariant / onSurfaceVariant, no shadow.
  - compact = min 44 visual, 48 touch target, wraps its content.
- Secondary: outlined, 1 dp `outline`, ink content, Roboto Medium 15, optional leading icon 18 dp. Min 52 at full width; compact = 44 visual / 48 touch, 14 dp horizontal padding.
- Destructive: the Secondary shape, with border and content in primary at 100 %, and a leading icon (armar_remove, or the exit icon for sign-out). Never filled.
- Stacking: Primary on top, the other button 12 dp below.
- K5 counts full-width buttons only. The compact «Enviar» beside the conversation field doesn't count.
F3 Press feedback, one rule:
- Buttons and Material rows/cards keep the ripple, bounded to their shape.
- The press veil stays only on drawn almanac objects (picker sheets and days, idea rows).
- Haptics stay as they are.
F4 StateBlock, one shared composable for loading, empty, locked and error:
- Centred in the free space.
- Icon 24 dp (the alert icon for errors) + the message in body + an optional action.
- The action is a Secondary «Reintentar», or «Volver al calendario» (text 98).
- Loading uses the board's skeleton when there is one; otherwise a progress indicator with the line.
- An error is never bare text.
F5 Status line: EditorStatus is the only component for inline status and failures.
- It sits 8 dp under the control it refers to.
- When that control is in the bottom-pinned action block, it sits directly above the block instead.
F6 PageHeader: back arrow, muted context line, title at 24. It replaces three header patterns: AccountParts.kt:108 (Avisos), AccountDatePages.kt:210-234, ColorsPage.kt:56-80 and LedgerPage.kt:139-163. Today's titles are 22, 24 and 28; all become 24.
F7 Spacing tokens:
- Side margin 20 dp everywhere:
  - P1–P5: drop CoupleSetup.kt:224-229's extra 4 dp (its comment still assumes 16);
  - Login: 24 + 8 → 20 (LoginScreen.kt:68, 79, 105);
  - the waiting sheet: 28 → 20 (WaitingSurprise.kt:624).
- Gaps: title→text 8, text→control 16, control→status 8, between stacked buttons 12, between sections 24.
- The bottom action block sits navigationBars + 24 dp above the bottom edge.
F8 Layout rule E1, which answers «demasiado espacio»:
- No screen is one line under its header with the rest blank.
- A single-purpose screen centres its content group vertically between the header and the bottom action block.
- Its actions are pinned at the bottom, like the picker result pages.
F9 Dialogs: PaperDialog is the only chrome.
- Title (24) + optional body + stacked buttons, all 52 tall: the confirming action on top, then «Cancelar» as Secondary.
- A destructive confirmation uses Destructive.
- The two drawn dialogs (the deadline's torn sheet and the album's band) keep their drawing, but their buttons follow F2.
F10 Delete the dead TextButton/AlertDialog composables after confirming no callers: auth/SignOutButton.kt:71-79, ui/NoticeSoundAction.kt:160-197 and ui/PaletteAction.kt:111-154. Keep their state classes.
Optional guard: a source test that fails when `TextButton(` or `AlertDialog(` appears in main, so they don't come back.
```

### S2. Migrations to the set

```
## 2. Migrations to the set
Primary:
- AlmanacButton, EditorPrimaryButton (EditorParts.kt:103, today a fixed height).
- MainAction (couple/CoupleSetup.kt:378-409).
- «¡Girar!» (surprises/Roulette.kt:654-703), with the busy label «Girando…» (text 100).
- «Marcar como canjeado» (VoucherRedemption.kt:326-335).
- Drop the 54 dp override (WaitingSurprise.kt:661-667).
Compact primary:
- «Ya me pagó» (couple/LedgerPanel.kt:548-564).
- «Enviar»: drop the forced 48 (DayConversation.kt:343-347).
Secondary:
- PlainButton, EditorOutlinedButton, and SecondaryAction (CoupleSetup.kt).
- SourceButton, AudioSourceButton and «Detener» (MediaViews.kt:451, 604, 644), with an icon. If a board draws the 84 dp source tiles, keep the tile size and apply the Secondary tokens.
- SaveToGalleryButton (GallerySave.kt:159-173).
- The album's «Cerrar» (AlbumScreen.kt:595-604, today a filled button).
TextButtons → Secondary:
- «Reintentar»: DaySkeleton.kt:165 (fixes every day and album day at once) and Roulette.kt:268.
- «Más tarde» (WaitingSurprise.kt:689).
- «Tengo una invitación» (CoupleSetup.kt:310).
- «Crear otra invitación» (CoupleSetup.kt:413; PairingInvitation.kt:96-97).
- DeadlineField.kt:256-267: full-width Primary «Listo», with «Cancelar» stacked under it.
- VoucherRedemption.kt:355-381: AlertDialog → PaperDialog, with «Marcar» as the Primary.
Links:
- «Otras ideas» (surprises/ideas/PencilIdeasList.kt:472-515) → compact Secondary with a leading refresh icon. Keep the press haptic.
- Idea rows (PencilIdeasList.kt:527): RowHeight 48, plus a decorative trailing «+» at 20 dp in graphite. The row keeps its click and its veil; add onClickLabel «Usar esta idea» (text 99).
Destructive:
- The sign-out confirmation «Salir» (account/AccountPages.kt:260-267).
- The sign-out entry (AccountPages.kt:145-157): icon and label in primary, kept apart under the rule.
- The confirmations in section 5.
Other:
- couple/PairingLinkOutcome.kt:47-51 → PaperDialog titled «Ya tienes pareja en la app.» (text 88), with one Primary «Listo».
- LedgerPage.kt:173-191: «Cancelar»/«Guardar» in a row → stacked, Primary on top.
```

### S3. Hierarchy (K5)

```
## 3. Hierarchy (K5)
- P2 (PairingInvitation.kt:70-81):
  - Waiting: «Compartir enlace» Primary, then «Copiar código» and «Crear otra invitación» as Secondaries.
  - Expired: «Crear otra invitación» becomes the Primary; hide share and copy.
  - Failed: «Reintentar» Primary.
- The BuilderDay status line goes under its control (BuilderDay.kt:422 vs 596).
- The «Otras ideas» result line goes under the ideas list (EditorIdeas.kt:311 via BuilderDay.kt:611).
- ColorsPage.kt:92 and LedgerPage.kt:192: show the failure above the pinned action (F5).
- The busy look is primary at 85 % (AccountParts.kt:234 is 70 %, only 4.11:1).
- ProfileCard (AccountPages.kt:172-180) does nothing, so it goes flat.
```

### S4. Unfinished states (K10) and E1

```
## 4. Unfinished states (K10) and E1
- Calendar:
  - Error (CalendarScreen.kt:660, 1616): StateBlock with «Reintentar», which does reloads++. When ScreenState.Error.before has calendars, keep them on screen and show the failure as a status line instead.
  - «Cargando…» (:659): sheet and grid skeleton.
  - Builder days while fills load: muted 0.45 → ≥0.7 (:2077, 2239).
- Day: locked and «aún se está preparando» (RecipientDay.kt:168, 171) → a centred StateBlock + «Volver al calendario».
- Failures that need a retry:
  - ChallengeProof.kt:330-331, 381-386;
  - DayConversation.kt:180 (restart the listener);
  - MediaViews.kt:1277-1281 and 1469 (video and audio).
- Plain red Text → EditorStatus: MediaViews.kt:215, 375; Cassette.kt:277; LedgerPanel.kt:323-329 (add «Reintentar»).
- Album:
  - AlbumScreen.kt:467: skeleton grid.
  - :518-549: add «Reintentar».
  - AlbumDay.kt:57, 80, 84, 86, 116: reuse EmptyDay/StateLine and DashedRule instead of bare Text and HorizontalDivider.
- Pairing:
  - CoupleSetup.kt:232 `Loading -> Unit` (I checked: blank page) → P2 skeleton or a centred progress.
  - :233, 267, 343 → StateBlock.
  - PairingInvitation.kt:119-121: no permanent skeleton.
    - Expired: the sheet with the old code muted and struck through, and «Esta invitación ya no sirve.» (87).
    - Failed: StateBlock with INVITE_FAILED.
  - PairingInvitation.kt:166: below API 33, show «Código copiado» (text 94).
  - P3 (couple/PairingCode.kt:75-102): PageHeader with a back arrow, the field centred (E1), and its label «Código» (text 91; today TalkBack hears «Escribe el código» twice). While checking: «Comprobando…» (text 92) with a small progress, field and button disabled.
  - P4 (PairingJoin.kt:207-212): busy Primary «Uniéndome…» (text 93).
  - P5 (PairingTogether.kt:161-177): centre the scene vertically.
- Login: LoginScreen.kt:195-196 keep the ink at 100 % plus a small progress mark (today 3.12:1); :198 heightIn(min = 52).
```

### S5. Confirmations (K4)

```
## 5. Confirmations (K4), each a PaperDialog with Destructive + «Cancelar»
- «Crear otra invitación» while the code still works (PairingInvitation.kt:96): text 95.
- «Quitar» an anniversary (AccountDatePages.kt:185-188): text 96.
- «Quitar esta foto» (MediaViews.kt:1082-1094; BuilderDay.kt:676): text 97. Each ✕ also gets its own TalkBack label.
```

(scope cut, L4) The ✕'s own TalkBack label is dropped. The «¿Quitar esta foto?» dialog stays.

### S6. Type (K8), sizes and semantics (K7, K11, K12)

```
## 6. Type (K8), and sizes and semantics (K7, K11, K12)
Scale in Type.kt, mapped onto the Material roles; point the unused roles at the nearest:

| Style | Font | Role |
|---|---|---|
| display | Alfa 36/40, auto-shrinking to 24 | displaySmall |
| title | Alfa 24/28 | headlineSmall |
| button | Alfa 18/22 | titleMedium |
| body | Roboto 15/22 (24 on notebook lines) | bodyLarge |
| bodyStrong | Roboto Medium 15/20 | labelLarge and titleSmall |
| small | Roboto 13/18 | bodySmall |
| overline | Roboto Medium 11, tracking 0.25 em, capitals | labelSmall |

Then remove every sp override that a role now covers: 15 sp ×20, 18 sp ×9, plus the 13/14/16/17/22/28 strays. Fixed sizes inside drawings stay (day numbers, countdown, picker numbers).
Sizes and semantics:
- Tabs 48 (CalendarScreen.kt:1709).
- Deadline days: 48 rows + minimumInteractiveComponentSize (DeadlineField.kt:236).
- AlbumGrid.kt:126, 175: minimumInteractiveComponentSize.
- Picker:
  - with 20 dp margins and DAYS_X = 0, a day is 49 dp (PickerLayout.kt:122);
  - the caption box is sized from the text in sp, not a fixed 20 dp (MonthDayPicker.kt:203, 215-219; at 1.3× it overlaps the grid by 6 dp).
- Grid day semantics: give Role.Button to every day that opens on tap, in both grids. If the comment at CalendarScreen.kt:2126 gives a TalkBack reason for having no role, tell me before changing it.
```

(scope cut, L4) The grid-day Role.Button item is dropped, and so is the check of CalendarScreen.kt:2126. Touch targets (K7), contrast and the 1.3× font scale (K11) stay as specified.

### S7. Texts 91–100, as confirmed by the parent (main 7f51377, CLAUDE.md)

```
- **91** [P3, the code field's label]: «Código»; the heading already says
  «Escribe el código», and TalkBack read it twice.
- **92** [P3, while the code is being checked]: «Comprobando…», the verb of 89.
- **93** [P4, «Unirme» while it works]: «Uniéndome…».
- **94** [after «Copiar código», only on Android 12 and older, which show no
  confirmation of their own]: «Código copiado».
- **95** [the question before replacing a working invitation]: «¿Crear otra
  invitación?», «El código que compartiste deja de servir.», buttons «Crear
  otra» and «Cancelar»; it keeps 87's «sirve».
- **96** [the question before removing an anniversary]: «¿Quitar este
  aniversario?», «Tu pareja también deja de verlo.» (anniversaries are shared),
  buttons «Quitar» and «Cancelar».
- **97** [the question before removing a photo]: «¿Quitar esta foto?», buttons
  «Quitar» and «Cancelar»; TalkBack reads each ✕ as «Quitar la foto 2 de 3».
- **98** [the action on a locked or still-preparing day]: «Volver al
  calendario».
- **99** [TalkBack's action on an idea row]: «Usar esta idea».
- **100** [«¡Girar!» while it works, if the code has no such label yet]:
  «Girando…».
```

(scope cut, L4) Two texts are dropped, because they were TalkBack-only:
- 99 «Usar esta idea»;
- 97's «Quitar la foto N de M».

These stay:
- 91 «Código», which is visible on screen;
- 94 «Código copiado»;
- 97's dialog;
- the idea row's trailing «+».

(assembler's note) Answer to UX's question in 99: the tap writes the idea into the field. `EditorIdeas.kt:258` calls `insertIdea`, which puts it at the cursor and never replaces what is written (`surprises/ideas/IdeaInsert.kt`).

### S8. What "ready for the phone pass" means (the parent, 2026-12-13)

```
So "ready for the phone pass" means:
- the recheck is clean;
- T10 is merged;
- the K1–K12 batch with texts 91–100 is merged;
- one scoped verifier has run over the batch.
```

### S9. Pinned pairing actions (UX, 2026-12-13, after Video Studio's T43 contact sheet)

```
1. E1 also covers the pairing steps P1, P2 and P4. Their action block is pinned at the bottom: navigationBars + 24 dp, 20 dp sides, Primary on top and the Secondary 12 dp under it. The content stays top-aligned under the title, scrolling on short phones.
   - P1: «Invitar» + «Tengo una invitación».
   - P2: the buttons from section 3.
   - P4: «Unirme».
   - Why: on P1, «Invitar» today jumps about 170 dp when the grid collapses into the result, and the lower half of the page goes empty. With the block pinned, it never moves, and the free space sits between the content and the actions.
   - P3 keeps its centred field, as specified.
```

### S10. Pairing answers (UX, 2026-12-13, after A2's merge)

```
1. Accept your recommendation.
   - The pinned block keeps S3's three buttons; «Crear otra invitación» stays there because it becomes the Primary when the code expires.
   - «Tengo una invitación» moves into the content as a compact Secondary: centred under the waiting line, 24 dp below it. Don't drop it. It's the only way out when both partners created invitations.
2. Accept: read-only while checking. The keyboard stays, the text can't change, and the button is disabled until the check ends.
3. A plain muted line with no glyph and no progress mark. The wait can last days, so a progress mark would read as "still loading" or "stuck".
   Make this a general rule in EditorStatus: the check mark is only for a finished success. An in-progress line («Guardando…», «Comprobando…», «Esperando…») never gets it. «Comprobando…» keeps its small progress mark, because that one is a short, active check. Please check the other EditorStatus(failed = false) callers for the same mistake.
```

## Tasks

| ID | Specs | Unit | Route | Status | Commit |
|---|---|---|---|---|---|
| A0 | S1 (F2's picker note) | Merge writer H's T10 (feat/ux-picker-result) first: it changes `account/AccountParts.kt`, which A1 also changes | inline | done | f07c556 |
| A1 | S1, S6 type scale, S7 | Foundations F1–F10: theme, `ui/AppButtons.kt`, StateBlock, EditorStatus rule, PageHeader, spacing tokens, PaperDialog, dead code; the shared buttons (AlmanacButton, PlainButton, EditorPrimaryButton, EditorOutlinedButton) become thin wrappers over the set | delegated writer (context backstop: the parent's session is long and coordinates the parallel units), worktree `feat/ux-audit-base` | done | d3136b0, e90c708, 304ac82, 19d8953 |
| A2 | S2–S7 for its files | Pairing, login, account and picker, plus S9 | delegated writer, parallel with A3 and A4 (disjoint surfaces, several minutes each), worktree `feat/ux-audit-pair` | done (L12) | eeb4bbc, bf36dcb, 76982b3, 4898c19, a2c9324, merge 2227cb6, 7afbb4c |
| A3 | S2–S7 for its files | Calendar, album, ledger panel, waiting sheet | delegated writer, parallel, worktree `feat/ux-audit-cal` | done (L8) | 14c7b6f, 085d2e9, 65200ea, 5c12052, merge 8860f13 |
| A4 | S2–S7 for its files | Day surfaces (surprises/*, ideas) | delegated writer, parallel, worktree `feat/ux-audit-day` | done (L10) | fca42c1, 099ec35, 9d22533, 0451c36, merge 19d0163, 432d2c7 |
| A5 | S1 F10 guard, all | Merge A2–A4, the `TextButton(`/`AlertDialog(` source guard, full suite and assembleDebug once | inline | done (L13) | 08b8288, fcae760, 7afbb4c, cf0f523 |
| A7 | S10 | UX's pairing answers: «Tengo una invitación» into P2's content, P3 read-only while checking, EditorStatus's check only for a finished success | inline | done (L14) | 9019ae7 |
| A6 | S0–S10 | One scoped verifier over the batch | delegated verifier (requested by the parent, S8) | done (L15) | B1, N1 and N4 corrected in ec07940, 944472e; scoped recheck FIXED |
| A8 | S1–S7 (phone pass 1) | The parent's rulings on pass 1: N7, a filled day's preparation, the day subtitle, «Actualizando…» overlay, the empty ideas area with text 101, days before a mid-month calendar | inline | done (L17, L18) | f392675, 10e567b, d277844, 1fd5ab0, 4eb452a, 2fb3dfd |
| A9 | S1, S7 (window 2) | Window 2 on the emulator: X1, the editor's form jumping 64 dp when its ideas list arrives; X2, a notebook page's rules at a larger font, then under each line's baseline; UX's dark toast and the late slide (L20–L22) | inline | done; final emulator pass PASS (L22) | 0067057, 49a5a6e, 9905ad4, c495550, 2523db0, ea8ffe2, d45cb9c |
| A10 | S1–S7 (addendum 3–7, 13 colors) | Account: «Salir de la cuenta» as a Secondary, one sheet height, the pinned-block band, the colors and ledger system bars, the picker circle | delegated writer, parallel (disjoint surfaces, several minutes each), branch `feat/ux-w2-account` | done, merged (e48f827); P1/P4 caps b38f79d | 59ff901..f19f4bc |
| A11 | S1–S7 (addendum 1, 2, 10, 15 roulette) | The deadline picker's current value and 48 dp cells; «¡Girar!» pinned | delegated writer, parallel, branch `feat/ux-w2-picker` | done, merged (1c260c6); wiring 78aabdb, fade cd191fa | faa30e5, 5acae33, b7956c9 |
| A12 | S1–S7 (addendum 8, 9, 13, 14, 15 sheet and photo) | The quick-messages heading fit, the empty past day centred, the top bar's NBSP, the overline's dot | delegated writer, parallel, branch `feat/ux-w2-day` | done, merged (7f5ce1e); photo ✕ ab3bc57, «·» 955545e | 876e213..8cd58db |
| A13 | S1–S7 (addendum 11, 12, 5's calendar wiring) | The legend's 16 dp FlowRow, the notice clear of the bar | inline | done; 5 needs no calendar wiring (L21) | 33bbe00 |
| A14 | F1 (back-tail check 1) | Open for 1.0.1 by the parent's ruling: re-check with a finger on the phone once 1.0.0 is installed | — | open | |
| A15 | S1 (UX eye review, L22) | Quick replies: on a reply of 2–3 lines the leading dash centres on the whole row; align it with the first line's centre, like a bullet (the «+» stays centred) | inline | done, held for 1.0.1 | 1552698 (RED compile, GREEN 2/2) |
| A16 | S1 (UX eye review, L22) | «A la tercera, se paga» wraps at fs 1.3 as «A la tercera, se / paga», a one-word orphan; give the caption a balanced line break (LineBreak.Heading, or Paragraph with the balanced strategy) so it reads «A la tercera, / se paga» | inline | done, held for 1.0.1 (a no-break space, the repo's way for «Tú lo armas») | f9b9eb1 (RED compile, GREEN 3/3) |

## Log

- **L1** (2026-12-13) The user's words, relayed by the parent and UX: «no me gusta esos botones asi de simples que ni parecen botones sino texto con hipervinculo, y ademas hay demasiado espacio en la pantalla … deberia quedar impecable toda la app». UX sent the K1–K12 batch for after the phone pass.
- **L2** (2026-12-13) The parent reversed the order, verbatim: "Change of plan: build the K1–K12 batch BEFORE the phone pass, not after it." "Split the batch into parallel writers by area if that's faster: buttons and theme first, since the others depend on them, then pairing/login/account and calendar/days/album. That's your call." Decision: foundations first (A1), then three area writers in parallel (A2–A4), each in its own worktree so their builds never see each other's half-written files.
- **L3** (2026-12-13) Forecast: well over 400 authored changed lines (four units of roughly 300–700 each). Delivery strategy: work-unit commits per unit on its branch, merged into `feat/ux-app`; the parent merges `feat/ux-app` into main whole, as for the UX block.
- **L4** (2026-12-13) A scope cut from the user, relayed by the parent: «TalkBack eso no lo necesitamos ningun tienen ninguna dificultad». K12 is dropped: no TalkBack-specific work and no tests for it, and nothing in the phone pass. Semantics that standard components already give stay. UX confirmed which items drop: 99, 97's ✕ labels and the grid-day Role.Button. It also confirmed what stays: 91, 94, the «+», the photo dialog, K7 and K11. The notes under S5–S7 mark the cut.
- **L5** (2026-12-13) UX added S9 (P1, P2 and P4 actions pinned at the bottom). The verbatim text is in S9, and it goes to A2. UX's second note asked to keep the hero's number 80 and caps 13.8 fixed under font scale. They already are: `MonthDayPicker.kt` draws them through `drawnSize` (dp→sp at the current density, lines 362 and 619-629), like the picker's other numbers.
- **L6** (2026-12-13) A1 done on `feat/ux-audit-base` (d3136b0, e90c708, 304ac82, 19d8953). RED first: the theme run failed 10 tests (sky's busy primary, every S6 role), and the set's tests failed to compile (95 unresolved names). GREEN: `testDebugUnitTest` 1014 tests, 0 failures, and `assembleDebug` built. Decisions:
  - **Sky failed F1's busy check** at 4.39:1 (white on 85 % primary over the paper). Its primary goes 3 % darker, `0A6C94` → `0A6990`, which gives at least 4.5:1. Every other palette passed all four checks unchanged.
  - **5.48 vs 5.51:** Compose stores sRGB at 8 bits a channel, so the classic busy fill measures 5.51:1. The batch's 5.48 is the blend before rounding. The test allows ±0.05.
  - **Roles outside S6's table** point at the nearest style: `displayMedium` and `headlineLarge` (32) → display, `headlineMedium` (28) and `titleLarge` (21) → title, `bodyMedium` (14) → body, `labelMedium` (12) → small. `titleLarge` and `labelMedium` were ties, decided by role (a heading, a label). `displayLarge` stays the drawings' 84 countdown, per "Fixed sizes inside drawings stay".
  - **EditorStatus** takes `placement: StatusPlacement?`, which defaults to null: no gap of its own, so today's six callers keep their spacing. `UNDER_CONTROL` brings 8 dp above it, `ABOVE_ACTIONS` 8 dp under it.
  - **A Primary with busy and enabled = false** shows busy. A disabled Secondary or Destructive gets the outlineVariant line and muted words.
  - **For A2–A4:** `AlmanacButton` callers that pass `enabled = false` while working now show the disabled look until they switch to `busy` (SignOutDialog, LedgerPage). `Actualizando…` (CalendarScreen) is `labelSmall`, now the tracked overline.
- **L7** (2026-12-13) A1 merged into feat/ux-app as 6ad335f. The only conflict was in this document's log, where A1's entry became L6. The `android/` tree equals A1's head, where the full run gave 1014 tests, 0 failures, and assembleDebug built. A1's judgment calls are accepted: busy callers switch in A2–A4, EditorStatus placement defaults to none, the role remap, and Destructive has no busy of its own. A2, A3 and A4 started together from 6ad335f, in worktrees `audit-pair`, `audit-cal` and `audit-day`.
- **L8** (2026-12-13) A3 is done in four commits (14c7b6f, 085d2e9, 65200ea, 5c12052) and merged as 8860f13. On its branch the run gave 1028 tests, 0 failures, and assembleDebug built. RED was observed twice: first as compile errors, then as `FAINT_ALPHA` and `TabMinHeight` failing.
  - **Calls accepted:**
    - the kept-calendars failure line carries «Reintentar» too, because the listener has stopped by then;
    - a second failure keeps the calendars on screen;
    - the debt card's 12 sp line becomes `small` (13).
  - **Text side effect:** reusing EmptyDay splits the album's «Este día quedó vacío: te costó una X.» into «Este día quedó vacío.» and «Te costó una X.». I'm keeping the split and told the parent, who can object.
  - **Open with UX:** two 30 sp titles (the waiting sheet and the album month) and three numbers (26 and two at 40). My proposal: the titles go to `title` and the numbers stay as figures.
  - **Phone checks** are in the pass checklist.
- **L9** (2026-12-13) UX's answer on A3's sizes:
  - both 30 sp titles go to `title`, which ef4192c does;
  - the figures stay fixed (26, 40, 40, and LedgerPage.kt:372's amount), on condition they don't clip at 1.3×.
  - The parent keeps the album's split empty-day text, which matches answers 71 and 72.
- **L10** (2026-12-13) A4 is done in four commits (fca42c1, 099ec35, 9d22533, 0451c36) and merged as 19d0163. On its branch the run gave 1023 tests, 0 failures, and assembleDebug built. RED was observed as 23 unresolved references.
  - **Fixed inline in 432d2c7:**
    - «Grabar audio» and «Detener» get their icons, the new drawables `media_record` and `media_stop`;
    - StateBlock no longer adds its own 20 dp sides, which doubled inside the day's and the calendar's padding.
  - **Accepted:**
    - «¡Girar!» is drawn with the Primary's tokens, to keep the wheel's press scale and haptic, as the picker does;
    - «Otras ideas» is an OutlinedButton on the Secondary's tokens, to keep its press haptic. It looks the same as the set;
    - «Guardar» beside a photo is the full-height Secondary (S2 doesn't say compact);
    - the 20 sp titles go to `title`;
    - the ★ mark stays at 14.
  - **Phone check:** the source buttons are now 52 dp with 15 sp labels, while `sourceLayout`'s widths assume 13 sp, so check the labels for wrapping at 1.3×.
- **L11** (2026-12-13) UX ruled on A4's calls. 1, 2 and 5 are accepted. The others got rules, applied inline in 08b8288:
  - **Rule 3:** a button's size goes by its width, so «Guardar» beside a photo is compact.
  - **Rule 4:** dialog titles take `title`, and a heading inside a page above content takes `bodyStrong`, so the media words' title is now `titleSmall`.
  - **Rule 6:** button labels never wrap. The source buttons now measure their labels with TextMeasurer and stack 12 dp apart when a label wouldn't fit on one line. Tiles test their longest word, which I asked UX to confirm. RED was a compile failure on the new `sourceLayout(style, labelWidthsDp, widthDp)`; GREEN was `surprises.*` with exit 0, and MediaSourcesTest gave 10/10.
  - **Follow-up, not blocking:** an `interactionSource` parameter on PrimaryButton and SecondaryButton, so «¡Girar!», «Otras ideas» and the picker stop copying tokens.
  - **Seam:** with A3 and A4 merged and the follow-ups in, the run gave 1037 tests, 0 failures, and assembleDebug built.
- **L12** (2026-12-13) A2 is done in five commits (eeb4bbc, bf36dcb, 76982b3, 4898c19, a2c9324) and merged as 2227cb6. On its branch the run gave 1049 tests, 0 failures, and assembleDebug built.
  - **S9, partly:** the pinned blocks on P1, P2 and P4 use a local `PinnedStep`, because A1's `PinnedActions` would double the 20 dp sides inside CalendarScreen.
  - **Test-first, partly:** A33's two tests were written together with the code, so no RED was observed for them.
  - **Fixed inline in 7afbb4c:**
    - a «Quitar» that was confirmed is still applied when the page leaves during the 150 ms fade (`RemoveQuestion.pageLeft`). RED was the unresolved `pageLeft`; GREEN was `account.*` with exit 0;
    - `AlmanacTypography` is built lazily. Before, touching `AppType` first gave null roles, which A2 found in a JVM test;
    - three unused alert drawables are deleted.
  - **Accepted:**
    - «Volver» as P3's back label;
    - «Invitando…» as P2's busy label;
    - P4's «Reintentar» after a failure;
    - a hero save failure shows only on the result page.
  - **Open with UX:** P2 waiting holds four pinned buttons; P3's field is disabled, not read-only, while checking; the P2 waiting line shows a check mark.
- **L13** (2026-12-13) A5 is done. A rescan finds no side-by-side button rows and no `TextButton(` or `AlertDialog(` in main. The source guard `ui/NoTextLinkButtonsTest` is added; its matcher is pinned on a sample, since the tree was already clean and no RED could be observed. With A1–A4 and the follow-ups, the full run gives 1081 tests, 0 failures, and assembleDebug built.
- **L14** (2026-12-13) UX answered the three pairing questions (S10), and A7 applies them inline in 9019ae7.
  - P2: «Tengo una invitación» leaves the pinned block. It is now a compact Secondary, centred 24 dp under the status line, in every state.
  - P2's waiting line: `EditorStatus` gains `waiting`. The mark is chosen by `editorStatusMark`, which reuses `StatusMark`: Done for a finished success, Problem for a failure, and none while waiting, with the text in the muted role.
  - The other `failed = false` callers were checked. «Código copiado», «Guardado.» and «Fotos guardadas.» are finished successes and keep the check. P3's «Comprobando…» is its own line, with its progress mark.
  - P3: the field is `readOnly`, not disabled, while it checks. The docs say a read-only field keeps its focus; whether the keyboard stays open is a phone check. P3 shows no button while it checks: «Reintentar» appears only after a failed read.
  - Test-first: the RED was unresolved `invitationLineWaits`/`editorStatusMark`, then GREEN. The P3 swap has no JVM test, because there are no Compose UI tests. The full run gives 1085 tests, 0 failures, and assembleDebug built.
- **L15** (2026-12-13) A6, the scoped verifier, ran on `1f2a335` against the baseline `3b4c64e`.
  - **Verdicts:**
    - MET: S1–S5, S7, S9 and S10.
    - Accepted deviations: the grid-day Role.Button, text 99 and the ✕ labels, all cut in L4.
    - PARTLY MET: S6. **B1:** A1's `DisplayText` (36 shrinking to 24) had no callers, so the calendar header, the login title and P2's codes still wrapped.
  - **Corrected in one batch:**
    - **B1** (ec07940): `DisplayText` now prefers one line. `displaySizeSp` picks the largest size from 36 down to 24 that keeps the words on one line, then the largest that fits their `maxLines`, else 24 with «…». The calendar header and the login title use up to 2 lines, the codes 1. The guard `ui/theme/DisplayTextTest` bans the plain display style outside `ui/theme`; its RED named the same four sites.
    - **N1** (944472e): `RemoveQuestion.round`, so a cancelled dialog's late fade can't drop a «Quitar» confirmed again inside 150 ms. The verifier's probes are now regression tests.
    - **N4** (944472e): `PageHeader(backEnabled)`, so the ledger's arrow is drawn disabled while it saves, as at the baseline.
  - **Recheck on `944472e`:** B1, N1 and N4 are FIXED. For B1, the verifier read Compose 1.13.1's bytecode: an ellipsized last line counts as overflow, so a code steps down rather than ending in «…».
  - **Advisories left:**
    - N2: a «Reintentar» that fails again shows no change.
    - N3: the press veil on the album arrow, the album card and the day arrow, unchanged from the baseline; the parent decides whether F3 covers them.
    - N5: «A la tercera, se paga» at 12 sp in `NotebookCard`, not in S6's list.
    - N6, N7: phone checks.
    - At 2.0× the P2 skeleton keeps a 40 sp line under a code shrunk to 28 sp.
  - **For UX:** the login title is now one line at about 26 sp instead of two at 36.
  - **Totals:** the full run gives 1093 tests, 0 failures, and assembleDebug built. A6's phone checks are added to the pass checklist.
- **L16** (2026-12-13) The parent ruled on N3: "F3 covers them — switch all three to the ripple". F3's rule keeps the veil only on drawn almanac objects (picker sheets and days, idea rows).
  - The album's top-bar arrows (both use `AlbumTopBar`) and the day's back arrow are now `IconButton`s. The album's month card is a plain `clickable`, clipped to its shape, so it takes the theme's ripple.
  - The guard `ui/almanac/PressVeilPlacesTest` pins where the veil may stay: MonthDayPicker (3: the sheet, the days and the sheet's own drawn arrow), CalendarScreen (1, the grid's day) and PencilIdeasList (1, the idea row). Its RED named AlbumScreen×2 and SurpriseDialog×1.
  - The parent also accepted the one-line display titles and asked that the login screen and the calendar header go into UX's fs 1.0 and 1.3 screenshot set.
  - The full run gives 1094 tests, 0 failures, and assembleDebug built.
- **L17** (2026-12-13) The batched phone pass (one worker driving the SM-S918B) installed the APK of 94f09f0 with `install -r`, after the signer check, and kept the app's data.
  - **Early stop:** it stopped at 11:44, because of physical touches it hadn't made (the notification shade). The final tally was 15 PASS, 1 FAIL, 79 NOT RUN, 24 N/A and 3 NEEDS USER. Every setting was restored, and nothing was spun, paid, sent or saved.
  - **The FAIL is N7, at 1.3×:** «Otras ideas» wrapped to two lines beside «MENSAJES RÁPIDOS», and the row grew to 52.3 dp. In the fix, the heading takes the row's weight, so the heading wraps and never the button. The full run gives 1094 tests, 0 failures, and assembleDebug built.
  - **Not batch defects:**
    - The double haptic on «Otras ideas» is the press haptic plus the release haptic. An adb tap puts them 1 ms apart; a finger puts them about 100 ms apart.
    - The cold-start jump of about 15 dp when «Actualizando…» leaves comes from 6ae1cdd, before the batch.
    - The empty ideas list on day 17's first open is L20's design: a prepare that fails or hits the cap shows no line. Why the server didn't prepare that day is a cloud question.
    - «de 5 a 15 minutos» on a 12 s audio is MediaLimits' minimum, an open partner question (32).
  - **Still to run** is most of the checklist, in a second window with the user away from the phone. Some checks need test data the account lacks:
    - recipient days with content;
    - the waiting sheet;
    - a debt for the creditor card;
    - the 2027 named calendars.
- **L18** (2026-12-13) The parent's rulings on pass 1, verbatim in substance: «Fix the cold-start jump now: take «Actualizando…» out of the layout flow as an overlay in a fixed slot that fades in and out. UX picks the slot»; day 17 is not a server failure, «when the day already holds a surprise, don't call prepare and don't show «Escribiendo…». When there are no ideas, show no empty block, only «Otras ideas»»; the audio minimum and the double haptic are not bugs; the subtitle «wrap to two lines, never truncate»; a mid-month calendar's days that opened before it «show as closed past days with no content and no «preparing» line». UX's answers: the overlay at the bottom centre with four conditions, the ideas area as recommendation A, no line for the mid-month days. Text 101 decided by the parent (main db96abb).
  - **10e567b:** `EditorIdeasState` takes `holdsSurprise`; a filled day never asks prepareIdeas and never writes «Escribiendo…». RED was a counted preparation call.
  - **d277844:** the day's top-bar line wraps instead of ending in «…».
  - **1fd5ab0:** «Actualizando…» is `UpdatingPatch`, out of the page's flow at the bottom centre (navigation bar + 24 dp): the muted waiting `EditorStatus`, one line, on a round patch of the page's background with no outline or shadow, fading over 150 ms. `UpdatingHintState` shows it only after 500 ms of cache and keeps it 800 ms once shown (`delay`, so the animator scale leaves them alone); it yields to a tap's notice and to pairing. Taps pass through.
  - **4eb452a:** the rows' 6 dp gap comes only with a row (`ideasRowsGap`); the placeholder is «Escribe aquí.» until an idea line is on the paper or being written, then «Escribe aquí, o toca una idea.».
  - **2fb3dfd:** the explorer mapped the gap: the recipient saw `Locked(null)` → «Aquí todavía no hay sorpresa. Vuelve más tarde.», the client never parsed the calendar's `createdAt`, and the rules already forbid a surprise on those days. `Calendar.createdAt` is read; `monthDays` marks `beforeCalendar` when no `emptyAt` and `unlockAt <= createdAt`; `CalendarDay.leftEmpty` drives the grid's muted no-X look on both sides, «quedó vacío», the debt gate (`debtBlocksDay` now takes `leftEmpty`), the fill reads, the album's grid, title and sheet, and the opened day's empty sheet («Este día quedó vacío.», no note) through `recipientShowsEmptySheet`. A surprise the read finds still shows. No server change is needed. Caveats for the parent: days repaired later by `writeMissingDays` are not judged by the server either, and the builder may rewrite `createdAt` (cosmetic only, the read wins on open).
  - RED: compile errors for every new symbol across the six focused test classes. GREEN: 32 focused tests. Full run 1112 tests, 0 failures, assembleDebug built.
  - Risk: item 6 for the Compose wiring (the overlay's slot and fade, the opened day's sheet), which no JVM test renders; the logic under it is pinned, and the second phone window checks the rest.
- **L19** (2026-12-13) Window 2 moved to the emulator. The user, relayed verbatim by the parent: «Sabes mejor, yo usar mi celular mejor trabaja con el emulador, porque pronto ire a dormir, espero que tengas mi aplicacion para mañana». The phone was off limits for the night.
  - **Emulator setup:** AVD `calendario_pixel`, signed in as the same user (104bZ…). Its time zone was moved from GMT to America/Bogota with `service call alarm 3 s16 America/Bogota`, and its density set to 450 so it is 384 dp wide like the phone. 3b55e0b's debug APK was installed with `install -r` after the signer check.
  - **Results:** 32 PASS (12 carried forward), 1 FAIL, 60 NOT RUN, 26 N/A, 6 NEEDS USER (sounds and haptics), and 2 PENDING (nqYS day 14 opens at 00:00). W2-1 to W2-6 and N7 pass. Results are in the scratchpad's `pass2-results.md`.
  - **F1 is left to the parent.** It is the back-tail fix's check 1 (8b193ba): a press on day B during the back arrow's tail showed no veil and no 0.95 scale, though B still opened on release. A 600 ms hold opened nothing.
    - adb knows the touch-down only to about ±100 ms.
    - Likely cause: the cell's press reads `awaitFirstDown(requireUnconsumed = true, pass = Initial)` while something consumes the down during the tail.
    - Not fixed tonight: it is touch routing, a release-eve risk.
  - **Extra findings fixed:**
    - X1: the ideas list arrived about 200 ms after the form and pushed «Guardar» down 64 dp. Now the list and the form under it wait until the list knows its rows (`EditorIdeasState.settled`), 500 ms at most (`rememberIdeasSettled`), then fade in together over 150 ms.
    - X2: «Cuenta y monto»'s and «Las X»'s rules stayed 24 dp apart while the 24 sp lines grew. They now come from `notebookCardRules`: one text line apart, the first 12 dp + 11 sp down.
  - **Sent to UX:** at fs 1.3 the «Actualizando…» patch covers the last row's lock icons for about 1 s; the recommendation is to accept it. Offline, the patch staying with the cache is W2-2's expected behaviour.
  - **Checks:** RED was compile errors for `settled` and `notebookCardRules`. GREEN: the focused classes passed (EditorIdeasStateTest 7, NotebookCardRulesTest 2, NotebookRulesTest 5, AuditDayIdeasTest 2). The full run passed 1115 tests with 0 failures, and assembleDebug built.
  - **Risk:** item 6 for the Compose wiring (the fade gate, the drawn rules). The logic under it is pinned, and the emulator re-check covers the rest.
- **L20** (2026-12-13) UX's rulings on window 2, with the parent's gate.
  - **The toast:** UX asked for the «Actualizando…» patch as a dark toast. Their reasons: «the patch is the page's own colour with no edge, so where it covers something you can't see the patch»; and «inverseSurface (the ink), fully rounded, padding 16 × 8 dp … bodyLarge, scheme.inverseOnSurface, maxLines = 1». Done in 9905ad4.
  - **X1 and X2** were accepted, with one condition on X1: «if the day's ideas arrive after the 500 ms cap, the form must not jump again». Done in c495550.
  - **The addendum:** 14 fixes, plus 3 nits under item 15. It is kept verbatim in the scratchpad's `ux-addendum-w2.md`.
  - **The gate**, verbatim: «Must ship: items 1–12. Best effort, same as the nits: items 13–14 … and item 15's three nits. If they aren't done by morning, they go to 1.0.1.»
  - **F1:** the parent ruled «no change for 1.0.0. It moves to 1.0.1 … re-check it with a finger on the phone once 1.0.0 is installed, then fix it if it reproduces» (A14, open).
  - **How the work is split:** three parallel writers on separate worktrees branched from c495550 (A10–A12), and 11 and 12 inline. Merges, one suite run, then one emulator re-shoot.
- **L21** (2026-12-13) The notebook rules, the writers' merges and main.
  - **X2 failed its emulator recheck.** At 130 % Android 14 scales fonts nonlinearly: 24 sp turned into 26.4 dp, while Compose keeps a line's ratio to its 15 sp font and drew it 31.2 dp (88 px against the rules' 74.25). `textLinePx` now gives a line as Compose lays it out, and both notebooks space their rules by it (2523db0). Tests use a fake nonlinear Density.
  - **UX, verbatim:** «each rule sits 2 dp under its line's baseline, rounded to whole px … take each line's baseline from the TextLayoutResult … Fold it into the same baseline source anyway, so the two notebooks can't drift apart.» The reason: at 100 % the page's rule sat 11 of 24 into the line and read as a strikethrough, as UX saw in the shot account__ledger-page__fs1.0, which predates X2.
  - **The parent** made it must-ship for 1.0.0. If it missed the morning, the fallback was «keep X2; draw «Cuenta y monto»'s card without rules».
  - **Done in ea8ffe2:** `notebookRulesUnder` is shared by both notebooks and starts from the layout's FirstBaseline. The JVM tests pin line 1 and line N at fs 1.0, at linear 1.3 and at nonlinear 1.3. Line N assumes even line heights. The XCard mixes styles, so it is checked on screen; UX's per-line fix path is ready if it drifts.
  - **Merges:** A11, A12 and A10.
  - **Changes outside the writers' surfaces:**
    - the roulette's room (78aabdb);
    - the photo grid's ✕ (ab3bc57);
    - the type line fading out then in (cd191fa);
    - the day's top bar with a no-break space before «·», as colorsContext has (955545e).
  - **Item 5 needed no calendar wiring:** CalendarScreen has no pinned block; line 897 is the toast.
  - **main (1d97e6e, release 1.0.0)** was merged in (43089c3).
  - **Checks:**
    - the RED/GREEN evidence per writer is in their logs;
    - textLinePx: 4 rules failed, then 12/12 passed;
    - the baseline rules: a compile RED, then 3/4/7 passed;
    - DayHeaderTest: 1 failure, then green;
    - the full suite on 43089c3: 1148 tests, 0 failures, and assembleDebug built.
  - **The final emulator pass** on 43089c3 is running, under the scratchpad's `emu-final-brief.md`.
  - **Risk:** item 6 for the Compose wiring (the bands, the insets, the roulette's room, the drawn rules), which the emulator pass covers. Item 3 for PinnedActions: every pinned block gets the band and 16 dp more height, as UX asked («This goes in the shared pinned-block component»).
- **L22** (2026-12-14) The final emulator pass, «Las X», P1/P4, and merge-ready.
  - **Final pass on 43089c3** (the scratchpad's pass2-results.md, «Final pass (43089c3)»):
    - **PASS:** the toast; B1 and B2 (+2.47/+2.46 dp under every baseline); items 1–8 and 11–14; 15b; 15c; X1-normal; N1 (nqYS day 14 after 00:04, its seen mark written as expected).
    - **Item 9:** marginal by measurement (1.6–2.3 dp, with the tilted sheet's ±2.5 dp); UX passed it by eye.
    - **B3, «Las X»: FAIL.** At fs 1.0 a rule sat 1.09 dp above «Tu pareja 0»'s baseline. Its count rows align two sizes by baseline, so they are taller than a line, and the fixed pitch drifted.
  - **UX's per-line path, sent ahead of the shot,** verbatim: «place each text line's rule from that line's own baseline … use the pitch only for the empty rules below the last line». Done in d45cb9c:
    - NotebookCard stacks its children and reads each one's First and Last baselines, so each line is ruled under its own baseline, and a row under its lowest.
    - The field passes its first and last baselines.
    - Tests: the old algorithm put «Tu pareja 0»'s rule at 158 against the expected 160. That RED was not run separately, because the new API didn't exist yet. GREEN: 6 + 8 + 3 tests, and 1151 in the full run.
  - **Re-shoot on d45cb9c: PASS everywhere.** Every text line is +2.46 to +2.48 dp, on the builder's and the recipient's «Las X» too, at fs 1.0 and 1.3. No debt card shows (0 X).
  - **P1/P4.** Video Studio, verbatim: «Yes, P1 and P4 should get the 6 dp. The storyboard isn't tight on purpose». UX: «keep it, no revert». Done in b38f79d: the inline caps hang 7 dp above the ink, at 32.1 dp. Video Studio moves the storyboard's caps too.
  - **NOT RUN, and how each gets covered:**
    - item 10 and 15a: the parent's release smoke before the wipe, with one spin on a test day;
    - X1-late: `emu network delay` barely slows the guest;
    - E1–E4: recipient media and challenge days only;
    - P1/P2/P4: the account is paired.
  - **New nit for 1.0.1:** the quick-reply dash (A15).
  - **Checks:** the full suite on b38f79d ran 1151 tests with 0 failures, and assembleDebug built.
  - **Risk:**
    - item 6 for the Compose wiring, now covered by the emulator pass, except item 10, which the smoke covers;
    - item 3 for NotebookCard's content, which changed from ColumnScope to plain children: its three callers use no ColumnScope API, and the build passes.
  - **UX sign-off for 1.0.0** (2026-12-14): «Notebooks on d45cb9c: PASS by eye … UX sign-off for 1.0.0 from my side.» One more nit for 1.0.1: A16.
- **L23** (2026-12-14) The release smoke on 1.0.0 (main 7c6f5a3), and the parent's rulings.
  - **Signer: PASS.** The V2 signer is CN=Calendario Sorpresas, SHA-1 7428e12f…, versionCode 10000, versionName 1.0.0.
  - **Install: PASS.** The debug app was uninstalled and 1.0.0 installed; it is not debuggable.
  - **Google sign-in: NOT RUN.** The emulator has no Google account. Credential Manager only offered «Add another account», and the flow was cancelled with no DEVELOPER_ERROR. 104bZ and nqYS are Email/Password accounts, and only debug builds show that form.
  - **Grid, item 10, 15a: NOT RUN.** No spin was done and nothing was written to the cloud.
  - **Cleanup: PASS.** The app is signed out and force-stopped, at fs 1.0 and density 450.
  - **The SHA-1 concern:** the local google-services.json listed only the debug SHA-1. The parent checked on Google's side: `apps:android:sha:list` shows 7428e12f…, and a fresh sdkconfig lists both Android clients. The local file is an older download. Credential Manager uses the web client ID, so no rebuild is needed.
  - **The parent's rulings:**
    - step 2 is proven by the user's first Google sign-in on the phone at go-live;
    - item 10: the parent shoots the roulette on the user's phone before their first spin, with the user present (no test credentials);
    - 15a stays for real use;
    - the parent wipes Firestore and Storage after this.
  - **Emulator:** 1.0.0 stays installed and signed out.
- **L24** (2026-12-14) A15 and A16 for 1.0.1, on feat/1.0.1-polish from main 2484b1f. The parent's go, verbatim: «Go for A15 and A16, test-first … JVM tests only. Tell me when it's merge-ready; I'll hold it for 1.0.1».
  - **A16 (f9b9eb1):**
    - One shared `THIRD_X_PAYS` = «A la tercera, se\u00A0paga», used under «Las X» and the ledger's boxes. The no-break space keeps «se paga» together, so a large font wraps after the comma.
    - I chose it over LineBreak.Heading: it is deterministic, testable on the JVM, and the same means as «Tú lo armas».
  - **A15 (1552698):**
    - An idea's dash centres in a slot one text line tall, top-aligned with the text, so on a reply of several lines it sits on the first. The slot is `ideaFirstLinePx()`, from `textLinePx` on the row's own style.
    - A one-line row draws as before, and the «+» stays centred.
    - The component is shared, so the editor's ideas get the same bullet.
  - **Checks:** RED was a compile failure. GREEN: IdeaDashTest 2/2, ThirdXPaysTest 3/3, the full suite 1156 tests with 0 failures, and assembleDebug built.
  - **Not checked on screen:** the cloud is production now, and no emulator sign-in is allowed. The eye check goes with A14, on the phone with the user present.
  - **Risk:** none of items 1–5. Item 6 in part: the tests pin the slot's height and the string, not the Compose wiring.
