# UX block: the data contract (rules, check:lock, seed, Hosting)

Objective: the server side of the approved UX block (U2 birthdays, U2.6 anniversaries, U3 pairing by link, QR and code), so the «Asistente Orquestador» (AO) builds the app side against it after front D.
Branch: `feat/ux-contract` from main `fc91baf`. Delivery: work-unit commits; the parent deploys together with AO's app, because the deployed APK still pairs by email. Test runner: `npm run lint`, the local Firestore emulator for the rules, then `npm run seed` and `npm run check:lock` against the cloud at deploy time.

## Specs

- **S1** The user, verbatim: «Vale, no te veo haciendo nada, tu tambien trabaja para que terminemos rapido el desarrollo». The parent takes the contract side; AO takes the app side (AO, verbatim: "Agreed on option (a). You take the contract on feat/ux-contract; I take the app side after front D, built against odd/tasks/ux-contract.md; we deploy together.").
- **S2** Birthdays (U2.1, verbatim): "Each member stores only their own birthday as "--MM-DD" (for example a map keyed by uid). The rules let a member write only their own. Remove inviterBirthday, otherBirthday and the two hardcoded birthdays." "No backfill, because the data is wiped."
- **S3** Anniversaries (U2.6, verbatim): "The couple doc gets `anniversaries`: a list of 0–2 "--MM-DD" strings, distinct and sorted." "Who can edit: both members of the couple, either one. The last write wins." "A member may update only `anniversaries` (and their own birthday from U2.1). No other couple field changes, including the ledger fields." "The list has at most 2 entries, each matching ^--(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$, with no duplicates."
- **S4** Invite code (U3.1, verbatim): "one document per code, ≥40 random bits, 7 characters from an unambiguous alphabet, shown grouped (K7P·4QX)"; "single use, expires in 7 days, and the inviter can revoke it («Crear otra invitación» cancels the old one)"; "`get` is allowed and `list` denied, so codes can't be enumerated." Decision (the parent): 7 characters of a 32-letter alphabet hold only 35 bits, so the code has **8** characters of Crockford's base32 (`0123456789ABCDEFGHJKMNPQRSTVWXYZ`), 40 bits, shown `K7P4·QX2M`.
- **S5** Joining (U3.2, verbatim): "Joining keeps today's constraints: the couple has exactly one member, the joiner adds only their own uid, and only memberUids changes (plus the joiner's own birthday, from U2). A joiner who is already in a couple is refused. Joining deletes the joiner's own pending invites, as joinCouple does today". U3.3: "The inviter's own code is refused, with a message (question 79)."
- **S6** Answer 75 A: "It goes: only the link, the QR and the code." `invitedEmail`, `inviterEmail`, their query and their rules go.
- **S7** The link (U3.5, verbatim): "https on the Firebase Hosting default domain, path /i/{code}"; "assetlinks.json lists the SHA-256 of the release and debug signing certificates". AO, verbatim: "The APK the user has is debug-signed: 22:7D:27:E0:59:4D:86:2E:DB:FC:1D:09:4C:4C:6B:E7:15:E9:07:3C:60:F0:F1:50:47:A7:EC:87:3F:62:36:AE."
- **S8** The page (U3.6, verbatim): "a static one-screen page, with no Firestore read and no personal data"; "it shows «Calendario de Sorpresas», the code from the URL printed large, a button that opens the app through a Chrome intent: URL carrying the code, and one line telling them to type the code in the app"; "there is no download button". Answer 84 B: «Abrir invitación» and «Si no se abre, escribe este código en la app.»
- **S9** check:lock and the seed follow the new contract, and the deploy (rules, then Hosting) passes `npm run seed` and `npm run check:lock` with 0 FAIL.
- **S10** The test calendar ids (AO, verbatim): "Please switch TEST_CALENDAR_ID and TEST_SWAPPED_CALENDAR_ID to the `<yyyy-MM>-<builderUid>` form for the builder you seed, and have seed.mjs and check-lock.mjs follow (the storage paths use the same constant)." "The calendar id is `${yyyy}-${MM}-${uid}`, for example "2026-12-<uid>"."
- **S11** `memberEmails` («Asistente UX y UI», verbatim): "The couple doc gets `memberEmails` (uid → email). Each member writes only their own entry." "The rules check it against request.auth.token.email, so it can't be spoofed." AO, verbatim: "Seeded couples should carry memberEmails for both uids." Decision (the parent, on the user's delegation): required at create and at join, and never removed, so nobody joins unseen (U3.9).

## The contract (for the app side)

### `couples/{coupleId}`

| Field | Who writes it | Shape |
|---|---|---|
| `memberUids` | the creator at create (`[uid]`); the joiner adds their own uid | list of 1 or 2 uids |
| `createdBy` | the creator, at create | uid |
| `createdAt` | the creator, at create | `serverTimestamp()` |
| `memberEmails` | each member, only their own key: required at create and at join; a member may add their own later; nobody removes or changes another's | map uid → the token's email (S11) |
| `birthdays` | each member, only their own key, at any time (also at create and at join) | map uid → `"--MM-DD"` |
| `anniversaries` | either member of the couple | list of 0–2 `"--MM-DD"`, distinct, ascending |
| `inviteCode` | the creator, while the couple has one member; removed by the join | the pending code (S4) |
| `payAccounts`, `debtAmount`, `xCounts`, `debts` | unchanged | unchanged |

- `"--MM-DD"` is `java.time.MonthDay.toString()`. The rules check the format only; the app refuses impossible dates (02-30, 04-31). `--02-29` is valid.
- Gone: `inviterEmail`, `invitedEmail`, `inviterBirthday` (S2, S6). A couple stored before keeps them; nothing reads them.
- Read: members only. Nobody reads a couple before joining it: the joiner reads the invite.

### `invites/{code}`

| Field | Shape |
|---|---|
| (the document id) | the code: 8 characters of `0123456789ABCDEFGHJKMNPQRSTVWXYZ`, uppercase, no separator |
| `coupleId` | the inviter's one-member couple |
| `inviterUid` | the inviter |
| `inviterName` | the inviter's token `name` (the Google display name), or the token email when the token has no name |
| `createdAt` | `serverTimestamp()` (the rules require the request time) |

- **Expiry:** there is no stored expiry. A code expires 7 days after its `createdAt`: the rules refuse a join from `createdAt + 7 days` on, and the app shows it as expired from the same instant (`createdAt + 7 days <= now`). A client cannot write `request.time + 7 days`, so a stored `expiresAt` could not be checked.
- `get`: any signed-in user. `list`: never. `update`: never.
- `delete`: the inviter at any time; the joiner in the join batch (below).

### Call sequences

1. **Invite (P1 → P2).** One batch: `couples/{new id}` with `memberUids [uid]`, `createdBy uid`, `createdAt serverTimestamp()`, `memberEmails {uid: token email}`, `birthdays {uid: "--MM-DD"}`, `inviteCode CODE`; and `invites/CODE` with `coupleId`, `inviterUid`, `inviterName`, `createdAt serverTimestamp()`. The code comes from `SecureRandom`. A clash with a live code fails the batch (a create on an existing document): draw a new code and retry.
2. **New invitation («Crear otra invitación»).** One batch: delete `invites/OLD`, create `invites/NEW`, update the couple's `inviteCode` to `NEW`.
3. **Revoke without a new one.** One batch: delete `invites/OLD` and remove the couple's `inviteCode` (`FieldValue.delete()`), or delete the whole one-member couple and its invite.
4. **Join (P3/link → P4 → P5).** `get invites/CODE`:
   - missing → «Ese código no sirve. Pídele a tu pareja uno nuevo.» (79 A): it is wrong, used or revoked;
   - expired (`createdAt + 7 days <= now`) → the same text;
   - `inviterUid == my uid` → «Esa invitación es tuya. Compártela con tu pareja.» (79 A);
   - already in a couple of two (the app's existing `memberUids array-contains me` query) → refuse before writing;
   - otherwise P4 with `inviterName`. «Unirme» runs one batch: update `couples/{coupleId}` with `memberUids: arrayUnion(me)`, `memberEmails.{me}: token email`, `birthdays.{me}: "--MM-DD"`, `inviteCode: FieldValue.delete()`; and delete `invites/CODE`. Before it, as today, the app deletes the joiner's own pending one-member couples and their invites.
5. **P5 on both phones.** The inviter keeps the snapshot listener on `couples/{coupleId}` (CoupleSetup.kt:275-278): `memberUids.size == 2` means joined. The joiner shows P5 when the batch commits.
6. **Birthday and anniversaries later («Tu cuenta»).** `update(couples/{id}, "birthdays.{me}", "--MM-DD")`; `update(couples/{id}, "anniversaries", sortedDistinctList)` (0–2 entries; an empty list or `FieldValue.delete()` removes them all).

### Other answers for the app side

- **Messages and markSeen (U1.5).** A message create needs `opens/{dayId}` (firestore.rules, `isOpened()`), so sending waits for markSeen. Reading the conversation needs only membership, so it can load in parallel.
- **Calendar ids and the existence check (U2.6).** The rules do not read a calendar's id or occasion. Use the deterministic id the spec names. Existence comes from the server's complete listing (the existing `memberUids array-contains` query; the builder is in every calendar's memberUids), by builder and month: no new index. Don't `get` a calendar that may not exist: the read rule (`request.auth.uid in resource.data.memberUids`) errors on a missing document, so the get is denied (corrected in L6).
- **The grace month under the month rule (AO's point 1).** No change: the app still creates every planned calendar up to 12 months ahead (`nextOccurrence`), so only a calendar planned late (the first months after pairing, or an anniversary added less than 15 days before its month) gets grace, which matches answer 58's own wording: "a calendar created less than 15 days before its month, or with the month already started".

## Tasks

| ID | Specs | Route | Status | Evidence |
|---|---|---|---|---|
| T1 | S2-S6, S9 | inline (the parent); rules in their own commit, Risk item 2, independent verifier | done; verifier no blockers, two advisories fixed (L4); cloud run at deploy | 1474bf0, L4's commit |
| T2 | S7, S8, S9 | inline (the parent); Risk item 5 | written (L3); verifier no blockers, two advisories fixed (L7); deploy with the app | 14408cb, L7's commit |
| T3 | S10, S9 | inline (the parent) | done (L5); cloud run at deploy | L5's commit |
| T4 | S11, S9 | inline (the parent); Risk item 2, independent verifier | done on the emulator (L5); verifier no blockers (L7); cloud run at deploy | L5's commit |

## Log

- **L1** (2026-12-12) The user, verbatim: «Vale, no te veo haciendo nada, tu tambien trabaja para que terminemos rapido el desarrollo». The parent took the contract side of the UX block; AO agreed (S1). AO's four contract needs, verbatim in summary: the grace month under the month rule; indexes; assetlinks' fingerprint; the code document's access, expiry, join transaction and what the inviter listens to. Answered in «The contract».
- **L2** (2026-12-12) T1 written: firestore.rules (`couples` by code, `birthdays`, `anniversaries`, new `invites/{code}`; the email invite and `provesEmail` gone), the seed's pairing by code with both birthdays and two anniversaries, check:lock's pairing, birthday and anniversary probes, the README. Evidence: `npm run lint` clean; 58 PASS / 0 FAIL of scratch probes on a fresh local Firestore emulator (`@firebase/rules-unit-testing` 6.0.0, outside the repo), among them the allowed join, the join refused at 7 days and allowed a minute before, the inviter's own code, a revoked and a replaced code, each settings rule and the ledger untouched. check:lock cannot prove an allowed join (a complete couple can be neither changed nor deleted) nor an expired code (no client backdates an invite): both are a SKIP line there and rest on the emulator. Notes: `inviterName` is the token's name, which the inviter controls; the code, shared by the inviter, is what proves who invites. assetlinks lists only the debug fingerprint: there is no release keystore yet. Not deployed: the deployed APK pairs by email.
- **L3** (2026-12-12) T2 written: `firebase.json` hosting (public `hosting`, `/i/**` → `/i.html`, `application/json` on assetlinks), `hosting/.well-known/assetlinks.json` (debug SHA-256 only, S7), `hosting/i.html` (S8: «Calendario de Sorpresas», the code as `K7P4·QX2M`, «Abrir invitación» through `intent://calendario-sorpresa.web.app/i/{code}#Intent;scheme=https;package=com.calendariosorpresas.app;S.browser_fallback_url=…;end`, «Si no se abre, escribe este código en la app.»; no Firestore read). The parent's own text for a path without a valid code: «Este enlace no trae un código de invitación.». Evidence: both JSON files parse; the page's script, run under node with a stubbed DOM, shows `K7P4·QX2M` for `/i/K7P4QX2M` and `/i/k7p4qx2m/`, and the no-code line for `/i/ILOU2345`, `/i/` and `/i/K7P4QX2`. Pending: the deploy (`firebase deploy --only hosting --project calendario-sorpresa`, which may first need the default Hosting site) and a phone check of the App Link once AO's intent filter exists. RDD is off globally (`gentle-ai review mode status`), so no native review runs.
- **L4** (2026-12-12) The independent verifier on `fc91baf..1474bf0`: no blockers; 176 PASS / 0 FAIL of its own probes on a fresh emulator; S2-S6 pass, S9 passes on the emulator (the seed's pairing replayed in 5 states, check:lock's 17 pairing and settings probes replayed) and its cloud run waits for the deploy. The rules cannot refuse a joiner already in a couple, as at the baseline: the app refuses it. Fixed from its advisories: (1) a couple whose code was deleted on its own and then made again by someone else could neither replace nor remove it; `changesInvite` now also accepts an old invite that names another couple (scratch probe RED on 1474bf0, GREEN after; 64 PASS / 0 FAIL); (2) check:lock's anniversaries-plus-debt probe now writes an amount other than the stored one. Kept as documented: the format-only date check (`--02-30` passes the rules), a member removing their own birthday, expired invites never deleted.
- **L5** (2026-12-12) AO asked for the seed's calendar ids (S10): the app now looks calendars up by `<yyyy-MM>-<uid>`, so `christmas-2026-test*` would give a seeded builder a second December. «Asistente UX y UI» proposed `memberEmails` and AO agreed (S11): after 75 A nothing shows the inviter who joined, and U3.9 needs «Tu pareja: <email>». The parent approved it on the user's delegation, making the entry required at create and at join so nobody joins unseen. Done: `scripts/cloud.mjs` exports `TEST_MONTH` and `testCalendarId(builderUid)` and `testPhotoPath(calendarId, day)`; the seed and check:lock learn both uids first (check:lock then signs out for its signed-out checks); the rules add `setsOwnEmail` to create, join and settings; the seed writes both entries; check:lock adds three email probes and writes the entry wherever an allowed or intended-reason probe needs it; README and the app's CLAUDE.md follow. Evidence: `npm run lint` clean; 77 PASS / 0 FAIL on a fresh local emulator (13 new email probes). The old `christmas-2026-test*` calendars stay in the cloud (no client may delete a non-scratch calendar): the user's wipe removes them.
- **L6** (2026-12-12) AO, verbatim: "Contract doc fix needed: ux-contract.md:70 says "check existence with a `get` by that id", and your own rules deny that get." The parent's answer was wrong: `firestore.rules:246` reads `resource.data.memberUids`, which errors on a missing calendar, so writer B's existence `get` was denied and no new month was created (AO's verifier caught it; AO fixed the app in ca97928 by deciding from the server's complete listing). No rule change: the line now says existence comes from the listing.
- **L7** (2026-12-13) The final independent verifier on `fc91baf..2328808`: no blockers; 214 PASS / 0 FAIL of its own probes on a fresh emulator. S2-S6, S8, S11 pass, S7 passes with the release fingerprint still missing, S10 passes on the emulator. The seed's pairing was replayed in 7 starting states, check:lock's 17 pairing and email probes replayed, and the Hosting emulator served `/i/{code}` and assetlinks as `application/json`. A token without an email fails closed. Fixed from its advisories: (1) `i.html` decodes the path inside a try, so a malformed escape (`/i/%`) shows the no-code line instead of a half-drawn page; (2) the intent names `calendario-sorpresa.web.app` instead of `location.host`, since the app's App Link filter declares only that host and the `firebaseapp.com` alias would reload the page; (3) the seed deletes the old code's invite only while it still names the test couple. Evidence: the page's script under node with a stubbed DOM, 6 paths on the alias host: 6 PASS after, 2 FAIL and a `URIError` before; `npm run lint` clean. Kept for before real use: `setsOwnEmail` trusts `token.email` without `email_verified`, and the Email/Password provider (the test accounts') lets anyone sign up with an address they don't own; the real accounts sign in with Google, so after the wipe either require `email_verified` or turn off Email/Password sign-up. Told AO: the app writes `FirebaseUser.email` exactly as it comes, since the check is case-sensitive.
- **L8** (2026-12-13) The user, verbatim: «Vale borralo». Before deleting, a read as the test builder found `christmas-2026-test` (its builder, 2 members, 29 surprises) and `christmas-2026-test-swapped`. Both were deleted with `firebase firestore:delete calendars/<id> --recursive --force --project calendario-sorpresa` (exit 0). Read afterwards, both are denied, which is how the read rule answers a missing calendar. Their photos stay in Storage until the user's full wipe.
- **L9** (2026-12-13) Deployed. feat/ux-contract was merged into main (a2ce504), and `firebase deploy --only firestore:rules,hosting --project calendario-sorpresa` released the rules and two Hosting files. `/i/K7P4QX2M` answers 200 `text/html` with the web.app intent, and `/.well-known/assetlinks.json` answers 200 `application/json`. `npm run seed` paired the test accounts and seeded `2026-12-<uid>` for both builders. Days 1 to 13 had already opened, so they stay empty for good.

  The first `npm run check:lock` gave 140 PASS / 8 FAIL. All 8 came from check:lock assuming every day up to 24 holds a surprise. That was true of the old calendar, made before December, and is false for one born on the 13th:
  - the recipient opening and marking day 1;
  - the conversation on day 13;
  - the download of day 1's photo.

  Fixed (S10, T3 reopened and closed):
  - check:lock learns the days with a surprise from the builder's listing.
  - It reads the first file of any unlocked day instead of day 1's photo.
  - Each of those parts prints SKIP while no such day exists.
  - `TEST_PHOTO_DAYS` is now `[24]`, and the README follows.

  Rerun: 122 PASS / 0 FAIL, exit 0, 14 SKIP, all waiting for a day with a surprise to open. Day 14 opens at the next midnight with its surprise already seeded, so a run after it proves the open side. No re-seed is needed before that midnight.
- **L10** (2026-12-14, after 00:17 Bogotá) Day 14 has opened. `npm run check:lock` returned exit 0: 147 PASS / 0 FAIL / 8 SKIP, against 122 / 0 / 14 on the 13th. Day 14's open-side probes now run. The 8 left SKIP for these reasons:
  - The builder's seen mark has no unmarked unlocked day left.
  - The deadline check's day (15) is a video.
  - The two voucher probes wait for day 22.
  - The conversation after its day needs a past day with a seen mark.
  - Joining by code is seed-only by design.
  - Filling a day left empty waits for the midnight job to mark one.
  - The challenge proof waits for day 23.

