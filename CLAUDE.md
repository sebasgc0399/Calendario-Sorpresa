# Calendario de Sorpresas

A private gift calendar for a couple. Each one builds a calendar for the other
and opens the one the other built: one surprise per day, and each day stays
locked until its date.

## People and scope

- The user is the developer. The idea and the requirements come from their
  partner, who acts as the "client": questions for her go in a playful
  client/developer format.
- Two users only, for now ("solo para nosotros dos por ahora"): not public, not
  multi-tenant. Do not design for many users, but do not close that door.
- Both phones are Android ("No se va usar en iphone").
- Occasions: Christmas, the two birthdays, the two anniversaries and
  Valentine's Day; their dates are in requirement 2 (answer 20).
- The idea comes from Tuadviento.es (named by the partner in writing), which
  charged after 3-4 free days. Build our own app; do not copy its look.
- Sources, in `docs/sources/` and ignored by git: the founding conversation
  `WhatsApp Video 2026-12-08 at 4.26.09 PM_deepgram.txt`, the partner's voice
  note `WhatsApp Ptt 2026-12-08 at 5.39.03 PM_deepgram.txt` (answers 1-3), each
  with its original media and Deepgram JSON, and three WhatsApp screenshots
  with answers 4-9, 10-19 and 20-26 (summarized below; not stored in the repo).

## Requirements from the partner (2026-12-08)

Quotes are hers, verbatim; the number in parentheses is the question.
"Interpretation" marks what is inferred, not said.

1. **Both build, both open.** "Ambos se preparan uno al otro" (1): each one is
   the builder of one calendar and the recipient of the other.
   - Except in birthday months: "Meses de cumpleaños solo arma el creador y no
     el receptor, en las otras fechas deben ser ambos (receptor y creador)"
     (21). Interpretation: a birthday month has one calendar, built for the
     person whose birthday it is; every other occasion month has two.
   - When a day is opened, the builder gets a notification "que diga que ya lo ha visto".
   - The recipient reacts "igual que WhatsApp": "se podrá responder con
     cualquier emoji o mensaje de cierto número de caracteres" (16). A text
     reply has "máximo 200 / Mínimo 100" characters (23).
2. **A roulette picks what goes behind each day**, so it is "algo diferente y
   que no siempre sea lo mismo" (2). Types: written message ("todo cuenta",
   11), photo, video, voucher ("vale"), audio and challenge ("reto").
   - "Lo que sale es ley" (10). The exception: "el único día en que se podrá
     elegir es el 3 de noviembre, 4 de diciembre, 24 de diciembre, 7 de abril,
     14 de febrero, etc... solos los días festivos/importantes para el receptor
     y el creador". Interpretation: on these special days the builder picks
     the type by hand.
   - The special days (20), verbatim: "3 noviembre su cumpleaños", "7 abril mi
     cumpleaños", "14 febrero san valentin", "24 diciembre navidad", "4
     diciembre aniversario", "9 julio aniversario". Interpretation: "su" is
     the developer (she writes to the developer as "usted") and "mi" is her;
     December holds two special days (the 4th and the 24th) in one calendar.
   - A voucher can be marked as redeemed, and a challenge asks for proof
     (photo or video) that it was done ("ambos", 17). Only the builder marks
     a voucher as redeemed ("solo el creador", 26).
   - Media length (24): "vídeo 1 a 10 minutos. Audio 5 a 15 minutos."
     Interpretation: minimum and maximum per item; a 10-minute phone video is
     large, so it is compressed before going to Storage.
3. **A calendar covers the whole month of its occasion** ("es todo el mes",
   14): "si es diciembre 31 días, si es febrero 28 o 29 días, si es noviembre
   30 días" (4).
4. **The builder is reminded to fill it early:** "la cuenta empieza desde 15
   días antes de que inicie el mes"; "en noviembre para diciembre, se daría
   desde octubre un aviso para completar ambos meses" (4). The reminder goes
   to the builder (confirmed in 19: "exacto").
5. **Locked until its date** (5). Each day opens "a las 12 de la noche" (13).
6. **Used from a phone, as an installed app** ("prefiero una app instalada", 6).
7. **Two notices** (7): a notification that a surprise is waiting, and a
   half-screen window inside the app when it is opened (option C in 12: not a
   system overlay).
8. **The builder chooses the colors** ("quien arma es quien elige el color",
   18), for example "en tonos rosas o azules" (8); the recipient sees them.
9. **No deadline:** "sin fecha exacta de entrega, sin prisa" (9).
10. **Quick suggestions and a penalty for empty days** (15, confirmed in 22):
    "sí, la app tendrá 5 respuestas/mensajes rápidas. Si llegan las 12 y el día
    está vacío se acumulan "X" al tener 3 automáticamente deberá pagar a la
    cuenta del otro cierta cantidad." Interpretation: the builder gets 5 ready
    messages to fill a day; each day still empty at midnight adds an X to the
    builder, and the third X means the builder owes the other an amount.
11. **The calendar stays as an album** after its month: "Queda como álbum de
    recuerdos" (25).

### Ticket #4 answers (2026-12-08)

Her answers to questions 27-42, verbatim, with the question in brackets.

- **27** [what the third X costs, and whether the app only counts]: "no lo sé
  La app se bloquea hasta que pague la deuda a una cuenta vinculada con el
  banco, si tarda en pagar tendrá que pagar el mes siguiente." The amount is
  still open. How "blocks" and "a bank-linked account" are built is the
  developer's decision (see Still open).
- **28** [X back to zero after paying; per month or carried over]: "sí,
  vuelven a cero una vez se pague." Interpretation: the X reset to zero on
  payment, and an unpaid debt carries over to the next month (27).
- **29** [an empty day at midnight]: "ese día queda vacío para siempre y se le
  envía una notificación al receptor que el creador tiene una X entonces así
  el creador no esperará el "regalo" de ese día." Interpretation: the day
  stays empty for good, the builder gets an X, and the recipient is notified
  so they don't wait for that day's gift ("creador" there reads as the
  recipient).
- **30** [the 100-character minimum]: "no se puede responder solo con emoji,
  debe tener más del 60% de texto." Interpretation: a reply cannot be emoji
  only; more than 60% of it is text. The 100-200 limits (23) stand.
- **31** [one reaction or a conversation]: "una conversación con varios
  mensajes". Interpretation: each opened day holds a thread of messages
  between the two.
- **32** [is the media minimum real]: "no, no vale un audio de 30 segundos".
  The minimums stand: video 1-10 min, audio 5-15 min (24).
- **33** [photos per day]: "varias" (a mini album per day).
- **34** [challenge proof]: "basta con subirla" (no approval).
- **35** [vouchers]: "Tiene fecha de vencimiento, depende del creador"
  (the builder sets the expiry date).
- **36** [changing a seen surprise]: "A" (no, once seen it is final).
- **37** [the type picked by hand on a special day]: "A" (it cannot change).
- **38** [a countdown to the anniversary on the 4th too]: "en este caso se
  puede empezar desde que funcione la app". Interpretation: yes, special
  days get a countdown too, starting now.
- **39** [the 6 palettes]: "quitar ambos rosa / Agregar colores oscuros negro,
  verde, gris, rojo". Rosa and Rosa palo go; black, green, gray and red come
  in as dark palettes.
- **40** [the fill reminder]: "todos los días entre 6 y 7 pm / Un aviso cada
  dos semanas". Interpretation: the daily reminder fires between 18:00 and
  19:00; the early heads-up before an occasion month (4) is every two weeks.
- **41** [midnight notice: sound or silent]: "ambas opciones a elegir por el
  creador" (the builder chooses).
- **42** [the half-screen window]: "B" ("¡Tienes una sorpresa!" with a button).

Decided by the developer (2026-12-08, "Sí, hazlo así") for 27-29: no bank
integration and no real payments in the app.
- Each one stores the account where they get paid (for example Nequi or a bank
  account number).
- At the third X, the debtor sees "Le debes $X a tu pareja" with that account,
  and cannot open new days until then.
- The creditor taps "Ya me pagó": the X go back to zero and the block lifts.
- A debt unpaid at the end of the month carries over to the next one.
- The amount is set by the couple in the app.

### Ticket #5 answers (2026-12-08)

Her answers to questions 43-55, verbatim, with each question in brackets. She
did not answer 56 (countdowns for every special day) or 57 (empty days in the
album).

- **43** [the amount of the third X]: "no lo pondré yo". The developer sets
  it in the app.
- **44** [whether the X keep adding while a debt is unpaid]: "se van sumando".
  Interpretation: every three more X add another debt of the same amount.
- **45** [whether the debtor can still build]: "no puede armar ni abrir, hasta
  pagar". Interpretation: a debtor's days stay empty, so they keep adding X
  (44) until the debt is paid.
- **46** [who writes in the day's conversation]: "los dos".
- **47** [the 100-character minimum in the conversation]: "B". Only the first
  reply needs it. Later messages are free, with more than 60% text (30).
- **48** [how long the conversation stays open]: "solo eso día" (only that
  day).
- **49** [how many photos per day]: "límite de 15".
- **50** [a warning before a voucher expires]: "B" (no warning).
- **51** [the deadline for a challenge]: "El plazo lo pone el creador". She
  did not say what happens when it is missed.
- **52** [the 5 quick replies]: "creador y receptor pueden utilizarlos. / No
  voy a decir todo, coopere". Both can use them. The developer writes them.
- **53** [downloading photos and videos]: "existen las dos opciones, dejarlas
  solo en la app o descargarlas". Interpretation: they stay in the app, and
  the recipient can also download them.
- **54** [when the 6-7 pm reminder starts]: "15 días antes" (every day from 15
  days before the month).
- **55** [who chooses sound or silence at midnight]: "B". Each one decides on
  their own phone. This replaces 41.

### Ticket #6 answers (2026-12-09)

Her answers to questions 58-65 and to 51, 56 and 57, left open in Ticket #5,
verbatim, with each question in brackets.

- **58** [a calendar created less than 15 days before its month, or with the
  month already started: do its empty days add X?]: "A". The first month is a
  grace month: its empty days add no X.
- **59** [a day opened late, for example because of a debt: can its
  conversation still be answered?]: "B". No: a day opened late can no longer
  be answered.
- **60** [the 5 quick replies the developer wrote]: "No son respuestas que
  daríamos nosotros". The user: "las respuesta 60, ya lo solucionamos
  nosotros". The developer's five lines are not used.
- **61** [a voucher not yet expired, or a challenge still within its deadline,
  when its month moves to the album]: "B". The month closes everything: no
  redeeming and no proof from the album.
- **62** [a very soft roulette spin]: "B". It counts anyway: whatever comes
  out.
- **63** [one vibration, with no touch, when a special day's gold circle is
  drawn]: "A". Yes. This overrides the developer's answer to Video Studio of
  the same day (no vibration on the circle).
- **64** [the dark palettes Negro, Verde, Gris and Rojo]: "A". They stay as
  they are.
- **65** [new phrases on the canvas, such as "A la tercera, se paga", "Tú lo
  armas", "A TIEMPO" and "FUERA DE PLAZO"]: "me parecen bien".
- **51** [proof that arrives after a challenge's deadline]: "B". It is no
  longer accepted.
- **56** [the month's big countdown on top and the next ones small below]:
  "B". Only the month's countdown.
- **57** [empty days in the album]: "A". They show with their ✕ and say whose
  X it was.

Nothing of hers is open. The developer sets `debtAmount` from the console
(S19 of `odd/tasks/front-a-calendar.md`).

### Ticket #7 answers (2026-12-12)

The partner did not answer these. The user handed them to Claude, verbatim:
"Sabes que mi pareja esta saturada de preguntas, ayudame con las
recomendaciones y decisiones de todas las preguntas, que cofia en tu criterio
que en el peor de los cambios si ella nota algo que no le gusta lo dira y se
cambia". Each answer below is Claude's decision, with each question in
brackets. She can change any of them later.

- **66** [the texts of the AI ideas when building a day: «Otras ideas»,
  «Escribiendo…», «Escribe aquí, o toca una idea.», «No llegaron ideas nuevas.
  Revisa tu conexión.», «Solo llegaron 2 ideas nuevas. Revisa tu conexión.» /
  «Solo llegó 1 idea nueva…», «Por hoy no hay más ideas nuevas. Mañana
  vuelven.»]: A. They stay as they are.
- **67** [the night reminder for a day still to fill, with an idea, hidden
  from the lock screen: «El día 5 se abre a medianoche y aún está por llenar.
  Una idea: "…"»]: A. It stays as it is.
- **68** was a note, not a question. The user: "Sobre la pregunta 68 si va
  haber respuestas rapidas con la IA, si, eso no cambia, entendido".
- **69** [the grace month on the debt card: «Si el calendario se crea a menos
  de 15 días de su mes, o con el mes ya empezado, ese primer mes es de gracia:
  sus días vacíos no suman X.»]: A. It stays as it is.
- **70** [the debt sentence: «Mientras tanto, cada día que quede vacío te suma
  otra X (salvo en un mes de gracia), y cada tres X la deuda crece.»]: A.
- **71** [an empty day in a grace month: «Este día quedó vacío. Era el mes de
  gracia: no costó X.»]: A.
- **72** [the builder's own empty day: «Te costó una X.», and the partner's
  «A tu pareja le costó una X.»]: A.
- **73** [a special day in the album: «Día 7 · Navidad» or only «Día 7»]: A.
  With the name.
- **74** (TalkBack labels of the players) was decided by the parent before:
  they stay as they are.
- **75** [the invite by email]: A. It goes: only the link, the QR and the code.
- **76** [the couple's own dates]: B. The anniversaries (up to two) are chosen
  with the same picker as the birthdays, so another couple can use the app.
  The user's own reason for the birthdays applies: "si esta app la usa alguien
  mas deberiamos de una vez permitir escoger cualquier fecha".
- **77** [the app's sounds]: A. On by default, with a switch.
- **78** [the invite's texts]: A on screen: «Tu invitación»; «Compártela con tu
  pareja o muéstrale el código.»; «Compartir enlace» and «Copiar código»;
  «Esperando a tu pareja…»; «Crear otra invitación». The shared message takes
  B's, because it carries the code when the link does not open the app:
  «¿Armamos calendarios de sorpresas? Únete aquí: {enlace} (código {código})».
- **79** [the code's texts]: A: «Tengo una invitación»; «Escribe el código»;
  «Ese código no sirve. Pídele a tu pareja uno nuevo.»; «Esa invitación es
  tuya. Compártela con tu pareja.»
- **80** [joining and the date picker]: A: «{Nombre} te invitó a armar
  calendarios juntos.»; «¿Cuál es tu cumpleaños?»; «¿En qué mes?» / «¿Qué
  día?» / «Cambiar»; «Unirme».
- **81** [the joined couple, the switch and the account row]: A: «¡Ya están
  juntos!»; «Sonidos de la app» (it tells it apart from the midnight sound);
  «Tu cumpleaños», like «Tu cuenta».
- **82** [the special days' circle]: A. No sound; the reward is the note when
  that day opens.
- **83** [a 29 February birthday in other years]: A. On 28 February, inside
  the same month.
- **84** [the link's page when the phone does not open the app]: B: «Abrir
  invitación» and «Si no se abre, escribe este código en la app.», because the
  page shows exactly when the app did not open.
- **85** [the row that adds an anniversary in «Tu cuenta»]: A: «Agregar
  aniversario», like the «Aniversario» label the app already uses. Replaced by
  103 in 1.1.0.
- **86** [the button that deletes an anniversary, on the picker's result
  sheet]: A: «Quitar», short, next to «Cambiar».
- **87** [P2's line when the code no longer works: expired, revoked or used]:
  «Esta invitación ya no sirve.»; the «Crear otra invitación» button below says
  what to do, and it keeps 79 A's «no sirve».
- **88** [already in a couple: P3, P4, or a link opened by someone who is]:
  «Ya tienes pareja en la app.», closed with «Listo»; it matches «No se pudo
  comprobar si ya tienes pareja.».
- **89** [P3 cannot check the code, offline, with «Reintentar»]: «No se pudo
  comprobar el código. Revisa tu conexión e inténtalo de nuevo.», like the
  app's other connection errors.
- **90** [the login screen's line when a link brought a code]: «Entra para
  aceptar la invitación.», the same verb as «Entrar con Google» below it.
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
  buttons «Quitar» and «Cancelar». Replaced by 106 in 1.1.0.
- **97** [the question before removing a photo]: «¿Quitar esta foto?», buttons
  «Quitar» and «Cancelar». Its TalkBack label for each ✕, «Quitar la foto 2 de
  3», is unused: the user left TalkBack out on 2026-12-13.
- **98** [the action on a locked or still-preparing day]: «Volver al
  calendario».
- **99** [TalkBack's action on an idea row]: «Usar esta idea». Unused: the user
  left TalkBack out on 2026-12-13.
- **100** [«¡Girar!» while it works, if the code has no such label yet]:
  «Girando…».
- **101** [the day editor's placeholder while no idea line shows, as on a day
  that already holds its surprise]: «Escribe aquí.». The approved «Escribe
  aquí, o toca una idea.» comes back as soon as one idea line shows or starts
  being written, so it doesn't flicker during «Otras ideas».
- **102** [the couple's own dates have a name, from 1.1.0; decided by Claude
  under the standing delegation, after the user's «no todos los dias
  especiales son aniversarios»; `odd/tasks/special-day-names.md`]: each of the
  two dates of 76 carries a name the couple writes (1 to 30 characters, one
  line); with none it is «Aniversario». It works as an anniversary did.
- **103** [the row that adds a date in «Tu cuenta»; replaces 85]: «Agregar
  fecha especial».
- **104** [the name page, before the day when adding, and for a rename]: title
  «Fecha especial», question «¿Cómo se llama esta fecha?», placeholder
  «Aniversario», helper «Si lo dejas vacío, será «Aniversario».», counter
  «N/30». Adding: «Elegir el día». Renaming: «Guardar» and «Cancelar».
- **105** [the date's page]: its title is the name; buttons «Quitar»,
  «Cambiar nombre» and «Cambiar fecha» (which replaces the bare «Cambiar»).
- **106** [the question before removing a date; replaces 96]: «¿Quitar esta
  fecha especial?», «Tu pareja también deja de verla.», buttons «Quitar» and
  «Cancelar».
- **107** [the countdown with a name]: the name in running text, with its first
  word lowercased when it is an article or a possessive (el, la, los, las, lo,
  un, una, unos, unas, mi, mis, tu, tus, su, sus, nuestro, nuestra, nuestros,
  nuestras): «Faltan 17 días para el día que nos conocimos», «Falta 1 día para
  nuestra boda». No name: «el aniversario», as before.
- **108** [a calendar's title for a named date]: «{name} {year}», as typed
  («El día que nos conocimos 2027»). It follows a rename until the calendar's
  month ends; after that it stays, as the album's record.
- **109** [Amor y Amistad, from 1.1.0; the user: «Si la fecha o fechas que son
  para colombia y mexico»]: Colombia's Día del Amor y la Amistad, the third
  Saturday of September, is a fixed special day for every couple, like
  Christmas and Valentine's Day (Mexico's is 14 February, already San
  Valentín). Title «Amor y Amistad»; countdown with no article, like
  «Navidad»: «Faltan 17 días para Amor y Amistad», «¡Hoy es Amor y Amistad!»;
  calendar title «Amor y Amistad 2027»; the same special mark on the grid.
- **110** [the personal days, from 1.1.0; the user: «Tambien agrega el dia del
  hombre y la mujer y dia del ingeniero», «Y tambien el dia de la madre»]: each
  member marks the days they celebrate; the app never infers them. In «Tu
  cuenta», the row «Días que celebras» under «Tu cumpleaños», its summary the
  marked names joined by «, ». Its page: header «Días que celebras», intro
  «Marca los que celebras. Cada uno será un día especial en el calendario que
  te arma tu pareja.», question «¿De qué país son tus fechas?» with «Colombia»
  and «México», then the switches «Día de la Mujer» («8 de marzo»), «Día del
  Hombre» («19 de marzo» / «19 de noviembre»), «Día de la Madre» («Segundo
  domingo de mayo» / «10 de mayo») and «Día del Ingeniero» («17 de agosto» /
  «1 de julio»), each date by the chosen country, and «Listo». The partner's
  marked days are not listed there: they show where they act.
- **111** [a personal day's names]: titles «Día de la Mujer», «Día del Hombre»,
  «Día de la Madre», «Día del Ingeniero»; in the countdown with «el»: «Faltan
  17 días para el Día de la Madre», «¡Hoy es el Día de la Madre!»; calendar
  title «Día de la Madre 2027». The album dialog: «Día 10 · Día de la Madre».
- **112** [the cap on the couple's own dates, from 1.1.0]: still two (S1 of
  `odd/tasks/special-day-names.md`). Once the couple has two, the row
  «Agregar fecha especial» gives way to a muted line, not a button: «Pueden
  tener hasta 2 fechas especiales.» Removing one brings the row back.

## Stack

The user chooses the stack: propose changes, never make them on your own.

- Frontend: a native Android app in Kotlin with Jetpack Compose, in `android/`
  (decided 2026-12-08: "si, pasemos el frontend a Kotlin"). The web frontend
  (Vite, React, PWA) was removed in T5 of `odd/tasks/kotlin-frontend.md`; it
  stays in git history.
- Backend: Firebase. Auth and Firestore; Storage and Cloud Functions when a
  feature needs them (the project is on the Blaze plan).
- Notifications (requirements 1, 4 and 7), decided 2026-12-08 ("vale hagamoslo
  asi"):
  - The phone itself schedules the time-based notices as local notifications:
    "a surprise is waiting" at midnight (to the recipient) and the reminder to
    fill the month (to the builder). Android 12+ may deliver an inexact alarm
    about 10 minutes late; an exact one needs a permission the user grants by
    hand. A late notice reveals nothing early: the server clock keeps the lock.
  - The notices that start on the other phone, "seen" and reactions (to the
    builder), go through Firebase Cloud Messaging, sent by Cloud Functions
    triggered by Firestore writes. No scheduled Cloud Functions for notices.
  - One exception, decided 2026-12-08 for answer 29 (the empty day and its X):
    an hourly scheduled function marks the days left empty at midnight, adds
    the builder's X and notifies the recipient. Only the server may count X
    (a client could skip its own), so it cannot be a local notification.
- AI, decided 2026-12-08 ("si vamos con esos 3 puntos"; "ruleta con sonnet
  esta bien"; cost is not a concern: "no importa el gasto"): Claude through the
  Anthropic API, called only from Cloud Functions. The API key lives in Secret
  Manager, set by the user (`firebase functions:secrets:set ANTHROPIC_API_KEY`),
  never in the app or the chat. Re-planned 2026-12-09 after the design. The
  user: "es mejor usar la IA, y de alguna manera personalizar esos 5 mensajes
  rapidos no vale pena tener mensajes genericos"; "Me parece bien lo que
  propones"; "Si manda el texto, pero se puede sanatizar". Four points:
  1. Quick messages and ideas, in the background, with Claude Opus 5.5
     (`claude-opus-5-5`): while the builder fills the month, a function
     prepares for each empty day the 5 quick messages (requirement 10, answer
     52), personalized, and ideas for the other five types, from the occasion,
     the date, the special day and the builder's hints. It stores them in
     Firestore, readable only by that builder. Each line is written in the
     sender's own register (tú or usted) and checked on the server to be
     sendable (more than 60% text, answer 30). When the AI fails or the cap
     is hit, the person sees no suggestions and writes their own: the fixed
     lines in `QuickMessages.kt` go (answer 60, "No son respuestas que
     daríamos nosotros"; the user, 2026-12-09: "Déjalo así").
     The AI suggests; the message itself is written by the person.
  2. The rescue before midnight: the 18-19 h reminder (answer 40) reads the
     same stored ideas; it makes no call of its own.
  3. "Otras ideas" in the editor, with Claude Sonnet 5.5
     (`claude-sonnet-5-5`) without thinking: it replaces the day's ideas live.
     The function streams from Anthropic and writes each finished idea to
     Firestore; the app draws each one in pencil as it arrives (boards
     Armar-Mensaje and Armar-Ideas; the motion is with Video Studio). The
     roulette has no AI: it spins, the type flies to "Por llenar" and the
     editor opens.
  4. Quick replies in the conversation, for both (answer 52), personalized
     from the text of the message being answered. Interpretation of
     "se puede sanatizar": before the call the function replaces both names
     with placeholders (and puts them back in the reply) and removes emails,
     phone numbers, links and numbers of six or more digits (accounts,
     cards); only the message being answered goes, never the history, and the
     function does not log it. Model: Claude Opus 5.5 at effort low, for speed;
     measure its latency on the first real request.

  The builder's hints: a "pistas" field in the account sheet (likes, inside
  jokes, places, tú or usted). Never for the roulette draw (random: "lo que
  sale es ley"), the lock or the midnight opening, or photos, videos and
  audio. The function checks that the caller is a member of that calendar
  (its builder for points 1 and 3, either one for point 4) and caps requests
  per user per day: 100 prepared days, 40 "Otras ideas" and 60 quick-reply
  requests (approved 2026-12-09, with 5 lines per type). Measure the two
  models on a real 5-ideas request before tuning speed.

  Sexual content, added 2026-12-09. The user: "sobre cosas eroticas o subidas
  de tono, o sexuales no se, tambien, para evitar respuestas de antropic
  diciendo algo que no se que no responda lo que se necesite sino que empiece
  a responder como a responder otra cosa"; then "Sí, agrégalo así al plan".
  Anthropic's Usage Policy (in force since 2026-12-08) forbids "Engage in
  erotic chats" and "Depict or request sexual intercourse or sex acts";
  romance and flirting are not in it. Removing the words would change the
  meaning, so explicit text is not sent at all. Three layers, in every
  function that sends text (the message being answered in point 4, the
  builder's hints in points 1 and 3):
  1. Before the call: a list of explicit Spanish words and emojis. A message
     that matches is not sent to Anthropic; a hint that matches is left out
     of the call.
  2. In the call: the prompt allows romance and playful flirting. For a
     sexual message the model returns only a skip flag, in a fixed JSON
     format, never an explanation.
  3. After the call: a skip flag, `stop_reason: "refusal"`, or a suggestion
     that sounds like an assistant ("lo siento", "no puedo", "como IA") is
     discarded.
  When a layer stops a point, the person sees no suggestions and writes their
  own; "Otras ideas" shows its error line. Nobody ever sees a lecture. The
  list misses innuendo; layers 2 and 3 cover it. Words with an everyday
  meaning in Colombia (coger, polvo, caliente, chimba, paja, mamada) stay out
  of the list (approved 2026-12-09); layers 2 and 3 catch their sexual use.
- No emulators: development, the seed and the lock check run against the cloud
  project.
- Build: Android Studio 2026.1 is installed with its JDK 21 (`jbr`) and the
  Android SDK (platforms 36 and 37). Gradle uses that JDK.

## Architecture

- `android/`: the Kotlin app (Gradle). The repo root holds the Firebase backend:
  `firestore.rules`, `firebase.json` and the Node scripts in `scripts/`.
- Data model and rules: see `README.md` and `firestore.rules`. The model already
  allows two calendars with swapped `builderUid` and `recipientUid`.
- The lock lives in `firestore.rules`: the recipient reads a surprise only when
  `request.time >= unlockAt`, with the server clock. Days (the grid) and
  surprises (the content) are separate collections because rules are not
  filters. The lock check in the UI is cosmetic; never move the lock to the client.
- Sign-in: Google for the two real users; Email/Password only for the test
  accounts, whose form shows only in debug builds.
- `npm run seed` loads `calendars/2026-12-<test builder's uid>` (the whole
  December: surprises on days 1-24, days 25-31 empty) and
  `calendars/2026-12-<test recipient's uid>` (the same month with the roles
  swapped), named like the app's calendars (`<yyyy>-<MM>-<builderUid>`), and
  `npm run check:lock` proves the lock. Both use
  the Firebase JS SDK through the rules, with a web app config (`FIREBASE_*`)
  and the `TEST_*` accounts in `.env.local`.

## Working agreement

- Fast vibecoding. odd-ws runs in the sibling instance `../calendario-sorpresas-ws`
  (`controles` profile: guards, rules per layer and the doctor; no tickets, no
  formal reviews). Only the user can type odd-ws commands; propose turning a
  repeated correction into a rule with `/odd-ws:graduar`.
- Order: the Kotlin migration of the skeleton (`odd/tasks/kotlin-frontend.md`),
  then three fronts in parallel, one git worktree and branch each:
  - A, calendar: a month grid of 28 to 31 days, the lock until midnight of each
    day, a countdown per occasion, both calendars of each user, the special days.
  - B, surprises: the roulette, the six types, voucher redemption, challenge
    proof, reactions and the "seen" mark (Storage for media), and the AI
    points 1, 3 and 4 (see AI above).
  - C, look and notices: colors chosen by the builder, the "surprise waiting"
    notification, the half-screen window in the app, the "seen" and reaction
    notices, and the reminder to fill the month (see Notifications above),
    with the AI rescue ideas (AI point 2).

  Declare each front's files before launching it, one subagent per front.
  Merge into main as each front works and bring the others up to date.
- Questions: only the decisions that belong to the user, one at a time, each
  with a proposal. Technical decisions are yours: make them and report each in one line.
- Tests: the minimum. The lock is what must be proven.

## Conventions

- UI copy in Spanish; code, comments and docs in English.
- Conventional commits.
- Claude cannot write `.env*` files: the user writes `.env.local` (template in `README.md`).
- Deploying, seeding and `check:lock` touch the cloud project: each needs the
  user's explicit OK for the project and their Firebase CLI session.
- Firebase Admin SDK service account keys (`*-firebase-adminsdk-*.json`) never
  enter the repo; `.gitignore` blocks them. The app does not need one, and the
  scripts use the client SDK through the rules on purpose.
- Stage files by explicit path, never a whole folder.
- Source material from the partner (videos, voice notes, transcripts) goes in
  `docs/sources/`, ignored by git; never in the repo root.

## Status (2026-12-08)

- Commits: `a69ca7f` (web skeleton), `1514b43` (cloud instead of emulators),
  `8f7867f` (this file), `c85416a` (Google sign-in on the web), `a85e7ec`
  (answers 1-9), `0006d3e` (answers 10-19), `5c6dc7e` (Android scaffold),
  `40c4925` and `6b350a9` (Android sign-in), `000ce87` (notifications),
  `3af2ec2` (Android grid and surprise dialog).
- Firebase project `calendario-sorpresa`: the Android app and a web app (for
  the scripts) are registered, Google and Email/Password are enabled, and the
  two test accounts exist. The rules are deployed (the deploy also created the
  Firestore database), the seed loaded the test calendar, and `check:lock`
  passed its 5 checks on 2026-12-09. The debug app ran on the user's phone:
  Google sign-in, both test accounts, the lock and the surprise dialog work.
  The web frontend is gone (T5).
- The partner answered questions 1-26; two points remain open (see above).
