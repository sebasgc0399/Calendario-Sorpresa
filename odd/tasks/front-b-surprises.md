# Front B: surprises

Objective: front B of the working agreement in `CLAUDE.md`: what goes behind each day, the roulette, the six types, the "seen" mark and reactions, and AI points 1 and 3.
Branch: `feat/surprises` (worktree `../calendario-sorpresas-b`). Delivery: the parent merges each task into `main` once it works and brings the other fronts up to date.
Test runner: Gradle from `android/` (`./gradlew :app:assembleDebug`, `:app:testDebugUnitTest`); the lock is proven with `npm run check:lock` against the cloud, only with the user's OK.

## Specs

- **S1** Front B, verbatim from the working agreement: "B, surprises: the roulette, the six types, voucher redemption, challenge proof, reactions and the "seen" mark (Storage for media), and the AI points 1 and 3 (see AI above)."
- **S2** Requirement 2: a roulette, so it is "algo diferente y que no siempre sea lo mismo" (2). Types: written message ("todo cuenta", 11), photo, video, voucher ("vale"), audio and challenge ("reto"). "Lo que sale es ley" (10). The exception, verbatim: "el único día en que se podrá elegir es el 3 de noviembre, 4 de diciembre, 24 de diciembre, 7 de abril, 14 de febrero, etc... solos los días festivos/importantes para el receptor y el creador". Interpretation (`CLAUDE.md`): on these special days the builder picks the type by hand.
- **S3** Requirement 2: "A voucher can be marked as redeemed, and a challenge asks for proof (photo or video) that it was done ("ambos", 17). Only the builder marks a voucher as redeemed ("solo el creador", 26)."
- **S4** Media length (24), verbatim: "vídeo 1 a 10 minutos. Audio 5 a 15 minutos." Interpretation (`CLAUDE.md`): minimum and maximum per item; a video is compressed before it goes to Storage.
- **S5** Requirement 1: when a day is opened, the builder learns "que diga que ya lo ha visto". The recipient reacts "igual que WhatsApp": "se podrá responder con cualquier emoji o mensaje de cierto número de caracteres" (16). A text reply has "máximo 200 / Mínimo 100" characters (23); the minimum is still to be confirmed with the partner. This front writes the "seen" mark and the reactions; the notices to the builder belong to front C.
- **S6** AI, verbatim from `CLAUDE.md`: "1. Ideas for empty days, in the background, with Claude Opus 5.5 (`claude-opus-5-5`): while the builder fills the month, a function prepares the 5 quick messages (requirement 10) for each empty day and stores them in Firestore, so they are ready when the day is tapped." and "3. During the roulette spin, with Claude Sonnet 5.5 (`claude-sonnet-5-5`) without thinking: the result is decided when the wheel starts, the request goes out then, and the ideas stream in as the wheel stops." Constraints, verbatim: "Never for the roulette draw (random: "lo que sale es ley"), the lock or the midnight opening, or photos, videos and audio. The function checks that the caller is the builder of that calendar and caps requests per user per day; only the occasion, type, date and the builder's hints go to Anthropic." The key is in Secret Manager, set by the user.
- **S7** The lock: "the recipient reads a surprise only when `request.time >= unlockAt`, with the server clock". Media in Storage stays behind the same lock: `storage.rules` reads the surprise's `unlockAt` from Firestore.
- **S8** Data contract shared with front C (parent decision): the recipient writes `calendars/{calendarId}/opens/{dayId}` with `seenAt` (server timestamp) when it opens a day, and adds `reaction` (`emoji` or `text`, with `at`) to that document. Only the calendar's recipient writes it, only from the surprise's `unlockAt`; both members read it. Front C's Cloud Functions trigger on its create ("seen") and update (reaction).

## Tasks

| ID | Specs | Route | Status | Commit / evidence |
|---|---|---|---|---|
| T1 | S2, S5, S7, S8 | delegated (writer B; three parallel fronts) | open | |
| T2 | S2, S3, S4, S7 | delegated (writer B) | open | |
| T3 | S6 | delegated (writer B) | open; needs the user's secret and a deploy OK | |

- **T1**: end to end with a written message: the builder taps an empty day, the roulette decides the type when it starts spinning (on special days the builder picks it), the builder writes and saves; the recipient opens it, the "seen" mark is written and the recipient reacts with an emoji or a 100-200 character text. Changes `firestore.rules`: independent verifier and an extended `check-lock.mjs`.
- **T2**: the other five types: photo, video, audio (Storage, compression, length limits, `storage.rules` behind the lock), voucher redemption by the builder, challenge proof.
- **T3**: `functions/` (JavaScript ESM, like `scripts/`) with AI points 1 and 3.

## Log

- **L1** (2026-12-08) User request, verbatim: "Siguiente: los tres frentes en paralelo, como dice el acuerdo de trabajo de CLAUDE.md: - A, calendario. B, sorpresas, con los puntos 1 y 3 de IA. C, aspecto y avisos, con el punto 2 de IA. - Un worktree y una rama por frente, y un subagente por frente. Integra en main cuando cada frente funcione y pon al día a los demás. [...] Reglas: pregúntame solo las decisiones que son mías, de a una y con tu propuesta. Las técnicas las tomas tú y me las cuentas en una línea. Tests, los mínimos: lo que hay que probar es el candado. Desplegar, sembrar o correr check:lock necesita mi OK."
- **L2** (2026-12-08) Plan approved by the user ("Si"). Parent decisions: media behind the same lock through `storage.rules`; new libraries inside the decided stack (Firebase Storage and Functions, Media3); functions in JavaScript ESM; the `opens/{dayId}` contract in S8. Front A is rewriting `CalendarScreen.kt`: this front touches it only at the `SurpriseDialog` call site.
