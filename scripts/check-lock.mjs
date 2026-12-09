// Checks the security rules against the cloud Firestore with the test accounts:
// the date lock, the "seen" mark and the reactions, the surprise type, pairing,
// that clients cannot write the X or the debts, that a builder can create a
// calendar only for their partner, that only its owner reads and writes
// users/{uid}, that a day is filled before its midnight or never, and that its
// builder cannot choose that midnight. Run
// `npm run seed` right before: it settles the test accounts' debts, which the
// midnight job adds for the empty test days. Exits with 1 if any check fails.
// The recipient's payment account stays on the test couple, a new one each run.
// The lock, mark, reaction and type writes stay on the test calendar: each run
// marks one more unlocked day seen (until every unlocked day has a mark),
// rewrites the reaction of the first unlocked day and always ends it with the
// same 200-character text, and rewrites the type of a surprise not yet seen with
// the type it already has. The pairing and creation checks write a few documents
// and delete them at the end. The push ID checks write back the IDs they read
// from the recipient's users/{uid}. The empty-day checks delete the surprise they
// write. The new-day checks write a scratch calendar, deleted at the end, and
// leave one day document under it, out of sight (the rules deny deleting a
// day). The Storage section at the end only reads:
// the test photos the seed put in Storage follow the same lock.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  arrayUnion,
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore'
import { getBytes, getDownloadURL, getStorage, ref as storageRef } from 'firebase/storage'
import {
  TEST_CALENDAR_ID,
  TEST_COUPLE_ID,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
  TEST_SWAPPED_CALENDAR_ID,
  firebaseConfig,
  signInAs,
  storageBucket,
  testPhotoPath,
} from './cloud.mjs'

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
// Resolved before any check, so a missing FIREBASE_STORAGE_BUCKET stops the run
// before the first PASS or FAIL line.
const storage = getStorage(app, storageBucket())
const calendarPath = `calendars/${TEST_CALENDAR_ID}`
const couplePath = `couples/${TEST_COUPLE_ID}`
const results = []
const skipped = []

async function expectRead(label, path, expected) {
  try {
    await getDoc(doc(db, path))
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    if (error.code !== 'permission-denied') throw error
    results.push({ label, ok: expected === 'denied' })
  }
}

// Any failure other than a rules denial (such as not-found) fails the check.
async function expectWrite(label, write, expected) {
  try {
    await write()
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    const denied = error.code === 'permission-denied'
    results.push({ label: denied ? label : `${label} (${error.code})`, ok: denied && expected === 'denied' })
  }
}

// A query is judged like a write: only a rules denial counts as denied.
const expectQuery = (label, q, expected) => expectWrite(label, () => getDocs(q), expected)

// Cleanup only: a document a check should not have created may be left behind.
async function deleteIfAllowed(ref) {
  try {
    await deleteDoc(ref)
  } catch (error) {
    if (error.code !== 'permission-denied' && error.code !== 'not-found') throw error
  }
}

const userRef = (uid) => doc(db, 'users', uid)

// Records whether the signed-in user may read their own users/{uid}, and
// returns the push IDs (fcmIds) stored there so a later write can put them back.
async function readOwnPushIds(label) {
  try {
    const snapshot = await getDoc(userRef(auth.currentUser.uid))
    results.push({ label, ok: true })
    return snapshot.data()?.fcmIds ?? []
  } catch (error) {
    if (error.code !== 'permission-denied') throw error
    results.push({ label, ok: false })
    return []
  }
}

const opensRef = (day) => doc(db, calendarPath, 'opens', day.id)
const surpriseRef = (day) => doc(db, calendarPath, 'surprises', day.id)
const hasMark = async (day) => (await getDoc(opensRef(day))).exists()
const seenMark = () => ({ seenAt: serverTimestamp() })
const textReaction = (text) => ({ reaction: { text, at: serverTimestamp() } })
const emojiReaction = (emoji) => ({ reaction: { emoji, at: serverTimestamp() } })

// The rules' size() counts "characters" without naming the unit. On these
// reactions code points, UTF-16 units and UTF-8 bytes disagree; all of them
// pass the app's own checks, so the rules must allow them too.
//   200 x U+00F1 (ñ):             200 code points, 200 UTF-16 units, 400 bytes
//   100 x U+1F600 (grinning face): 100 code points, 200 UTF-16 units, 400 bytes
//   the family emoji:               7 code points,  11 UTF-16 units,  25 bytes
const ENYE_TEXT = 'ñ'.repeat(200)
const EMOJI_TEXT = '\u{1F600}'.repeat(100)
const FAMILY_EMOJI = '\u{1F468}‍\u{1F469}‍\u{1F467}‍\u{1F466}'

// Signed out.
await expectRead('without signing in, the calendar is denied', calendarPath, 'denied')
await expectRead('without signing in, the test couple is denied', couplePath, 'denied')

// As the test recipient: the lock, the seen mark, the reactions, their couple.
const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
const days = await getDocs(collection(db, calendarPath, 'days'))
const now = Date.now()
// Only the days that hold a surprise prove the lock: reading a missing surprise
// is denied to the recipient for another reason (it has no unlockAt).
const withSurprise = days.docs.filter((day) => day.data().number <= TEST_LAST_SURPRISE_DAY)
const openDays = withSurprise.filter((day) => day.data().unlockAt.toMillis() <= now)
const openDay = openDays[0]
const lockedDay = withSurprise.find((day) => day.data().unlockAt.toMillis() > now)
const marked = await Promise.all(openDays.map(hasMark))
const unmarked = openDays.filter((_, index) => !marked[index])
results.push({ label: `the recipient reads the grid (${days.size} days)`, ok: days.size > 0 })

if (openDay) {
  await expectRead(`the recipient opens day ${openDay.data().number}, already unlocked`, `${calendarPath}/surprises/${openDay.id}`, 'allowed')
}
if (lockedDay) {
  const number = lockedDay.data().number
  await expectRead(`the recipient cannot open day ${number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'denied')
  // A mark here would mean a wrong create got through on an earlier run.
  results.push({ label: `day ${number} has no seen mark before its date`, ok: !(await hasMark(lockedDay)) })
  await expectWrite(`the recipient cannot mark day ${number} seen before its date`, () => setDoc(opensRef(lockedDay), seenMark()), 'denied')
}
// The mark is written once and never deleted, so each run creates a new one.
const seenDay = unmarked[0]
if (seenDay) {
  await expectWrite(`the recipient marks day ${seenDay.data().number} seen`, () => setDoc(opensRef(seenDay), seenMark()), 'allowed')
} else if (openDay) {
  skipped.push('the recipient marks a day seen: every unlocked day already has a mark')
}
if (openDay) {
  // The first unlocked day got its mark on the first run.
  const number = openDay.data().number
  const react = (label, reaction, expected) =>
    expectWrite(`the recipient ${label} day ${number}`, () => updateDoc(opensRef(openDay), reaction), expected)
  await react('cannot send a 99-character text to', textReaction('a'.repeat(99)), 'denied')
  await react('cannot send a 201-character text to', textReaction('a'.repeat(201)), 'denied')
  await react('sends 200 ñ (400 UTF-8 bytes) to', textReaction(ENYE_TEXT), 'allowed')
  await react('sends 100 emoji (200 UTF-16 units) to', textReaction(EMOJI_TEXT), 'allowed')
  await react('sends the family emoji (25 UTF-8 bytes) to', emojiReaction(FAMILY_EMOJI), 'allowed')
  await react('sends a 100-character text to', textReaction('a'.repeat(100)), 'allowed')
  // Last and fixed, so the reaction ends the same on every run.
  await react('sends a 200-character text to', textReaction('a'.repeat(200)), 'allowed')
}

// Pairing: the test recipient joined the test couple in the seed.
await expectRead('the recipient reads their couple', couplePath, 'allowed')
// The query the app runs to find an invitation (CoupleRepository.invitesFor).
// The app reads a denial as "no invitation", so a denial would stall pairing.
await expectQuery(
  'the recipient finds the invitations to their email with the app\'s query',
  query(collection(db, 'couples'), where('invitedEmail', '==', auth.currentUser.email.toLowerCase())),
  'allowed',
)
await expectWrite(
  'the recipient cannot add a third member to their couple',
  () => updateDoc(doc(db, couplePath), { memberUids: arrayUnion('someone-else') }),
  'denied',
)

// The debt of the third X. Only the server writes X and debts, and no Admin SDK
// key is at hand, so no debt can be opened here: these probes show that a
// client cannot write either one. The block itself (a debtor cannot open an
// unseen day, nor fill or change a surprise of the calendar they build; seen
// days stay readable) and "only the creditor clears" are read in
// firestore.rules (owesDebt, mayOpenDay, clearsPartnerDebt). The builder probes
// below, made without a debt, are the allowed side of the building block.
// An update that changes nothing touches no field, so the rules let it through
// whatever it names: each probe reads the couple first and writes values that
// differ from the stored ones.
const coupleRef = doc(db, couplePath)
const couple = (await getDoc(coupleRef)).data()
const partnerUid = couple.memberUids.find((uid) => uid !== recipientUid)
const storedX = (uid) => couple.xCounts?.[uid] ?? 0
// The control: a couple update the rules allow, so the denials below do not
// come from a couple that refuses every write. A fresh account each run, so it
// is a real change; it leaves this account there.
await expectWrite(
  'the recipient saves their own payment account',
  () => updateDoc(coupleRef, { [`payAccounts.${recipientUid}`]: `Nequi 3000000000 (prueba ${Date.now()})` }),
  'allowed',
)
await expectWrite(
  'the recipient cannot write their own X',
  () => updateDoc(coupleRef, { [`xCounts.${recipientUid}`]: storedX(recipientUid) > 0 ? 0 : 1 }),
  'denied',
)
await expectWrite(
  'the recipient cannot open a debt for their partner',
  () => updateDoc(coupleRef, { [`debts.${partnerUid}`]: { amount: 1, since: serverTimestamp() } }),
  'denied',
)
// "Ya me pagó" needs an open debt of the partner: with none, it is denied. With
// a debt it would be allowed, and with no X either it would change nothing.
if (partnerUid in (couple.debts ?? {})) {
  skipped.push('clearing a debt the partner does not have: the partner has an open debt')
} else if (storedX(partnerUid) === 0) {
  skipped.push('clearing a debt the partner does not have: the partner has no X, so the write would change nothing')
} else {
  await expectWrite(
    'the recipient cannot clear a debt their partner does not have',
    () => updateDoc(coupleRef, { [`debts.${partnerUid}`]: deleteField(), [`xCounts.${partnerUid}`]: 0 }),
    'denied',
  )
}

// Push IDs: only the owner reads and writes users/{uid}. The denied writes go
// first and the allowed one last: if a denial ever let a write through, the last
// write still restores the IDs the app registered.
const recipientPushIds = await readOwnPushIds('the recipient reads its own push IDs')
const elevenPushIds = Array.from({ length: 11 }, (_, index) => `check-lock-${index}`)
await expectWrite('the recipient cannot store 11 push IDs', () => setDoc(userRef(recipientUid), { fcmIds: elevenPushIds }), 'denied')
await expectWrite(
  'the recipient cannot add another field to its user document',
  () => setDoc(userRef(recipientUid), { other: true }, { merge: true }),
  'denied',
)
await expectWrite('the recipient writes back its own push IDs', () => setDoc(userRef(recipientUid), { fcmIds: recipientPushIds }), 'allowed')

// As the test builder: the lock, who may write the mark, the type, invitations,
// and someone else's push IDs.
const builderUid = await signInAs(auth, 'TEST_BUILDER')
// The same document and value the recipient was just allowed: only the identity differs.
await expectRead("the builder cannot read the recipient's push IDs", `users/${recipientUid}`, 'denied')
await expectWrite(
  "the builder cannot write the recipient's push IDs",
  () => setDoc(userRef(recipientUid), { fcmIds: recipientPushIds }),
  'denied',
)
if (lockedDay) {
  await expectRead(`the builder opens day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'allowed')
}
if (openDay) {
  // The same write the recipient was just allowed: only the identity differs.
  await expectWrite(
    `the builder cannot send a 100-character text to day ${openDay.data().number}`,
    () => updateDoc(opensRef(openDay), textReaction('a'.repeat(100))),
    'denied',
  )
  // A create the recipient would be allowed: unlocked, with a surprise, no mark yet.
  const builderDay = unmarked[1]
  if (builderDay) {
    await expectWrite(`the builder cannot mark day ${builderDay.data().number} seen`, () => setDoc(opensRef(builderDay), seenMark()), 'denied')
  } else {
    skipped.push('the builder marks a day seen: no unlocked day without a mark is left to try')
  }
}
// "Lo que sale es ley": the stored type can be written again, never changed. The
// day must not be seen, or the freeze below would deny the change on its own:
// the locked day (checked above to have no mark), else an unlocked day still
// without one.
const typedDay = lockedDay ?? unmarked.find((day) => day !== seenDay)
if (typedDay) {
  const number = typedDay.data().number
  const stored = (await getDoc(surpriseRef(typedDay))).data()?.type
  const other = stored === 'photo' ? 'video' : 'photo'
  await expectWrite(`the builder rewrites day ${number}, not seen, with its own type (${stored})`, () => updateDoc(surpriseRef(typedDay), { type: stored }), 'allowed')
  await expectWrite(`the builder cannot change the type of day ${number}, not seen, to ${other}`, () => updateDoc(surpriseRef(typedDay), { type: other }), 'denied')
} else {
  skipped.push('the surprise type: no day without a seen mark is left to try')
}
// Once the recipient has seen a surprise, the builder may only redeem it.
if (openDay && (await hasMark(openDay))) {
  const number = openDay.data().number
  await expectWrite(
    `the builder cannot change the title of day ${number}, already seen`,
    () => updateDoc(surpriseRef(openDay), { title: 'Cambiado por check:lock' }),
    'denied',
  )
} else if (openDay) {
  skipped.push(`the freeze of a seen surprise: day ${openDay.data().number} has no seen mark`)
}

// Pairing: an invitation to an address no account can prove, so nobody can
// claim it during a run (.invalid, reserved by RFC 2606, gets no mail to verify,
// and it is not one of the example.com test addresses), and one in someone
// else's name.
const NOBODY_EMAIL = 'nadie@example.invalid'
const pending = doc(collection(db, 'couples'))
const forged = doc(collection(db, 'couples'))
// The calendars the creation checks may write, deleted at the end.
const created = []
try {
  await expectWrite(
    'the builder invites an email',
    () => setDoc(pending, {
      memberUids: [builderUid],
      createdBy: builderUid,
      inviterEmail: auth.currentUser.email,
      invitedEmail: NOBODY_EMAIL,
      createdAt: serverTimestamp(),
    }),
    'allowed',
  )
  await expectWrite(
    'the builder cannot invite in the name of another email',
    () => setDoc(forged, {
      memberUids: [builderUid],
      createdBy: builderUid,
      inviterEmail: 'otra@example.com',
      invitedEmail: NOBODY_EMAIL,
    }),
    'denied',
  )

  // As the test recipient again: someone else's invitation, and creating calendars.
  await signInAs(auth, 'TEST_RECIPIENT')
  await expectRead('the recipient cannot read an invitation to another email', `couples/${pending.id}`, 'denied')
  await expectWrite(
    'the recipient cannot join an invitation to another email',
    () => updateDoc(pending, { memberUids: arrayUnion(recipientUid) }),
    'denied',
  )

  // Creation: the test recipient builds calendars for the test builder.
  const calendarFor = (recipient, coupleId) => ({
    occasion: 'christmas',
    title: 'check:lock',
    targetDate: Timestamp.now(),
    builderUid: recipientUid,
    recipientUid: recipient,
    memberUids: [recipientUid, recipient],
    ...(coupleId ? { coupleId } : {}),
  })
  async function expectCreate(label, data, expected) {
    const ref = doc(collection(db, 'calendars'))
    created.push(ref)
    await expectWrite(label, () => setDoc(ref, data), expected)
  }
  await expectCreate('the recipient cannot create a calendar without a couple', calendarFor(builderUid), 'denied')
  await expectCreate('the recipient cannot create a calendar for someone else', calendarFor('not-a-partner', TEST_COUPLE_ID), 'denied')
  await expectCreate('the recipient cannot create a calendar for themself', calendarFor(recipientUid, TEST_COUPLE_ID), 'denied')
  await expectCreate(
    'the recipient cannot create a calendar through a couple their partner has not joined',
    calendarFor(builderUid, pending.id),
    'denied',
  )
  await expectCreate('the recipient creates a calendar for their partner', calendarFor(builderUid, TEST_COUPLE_ID), 'allowed')
} finally {
  // Cleanup, even when a check above throws: a calendar left behind would show
  // in the test accounts' month. Each temporary document is deleted by the
  // account that may delete it.
  if (auth.currentUser?.uid !== recipientUid) await signInAs(auth, 'TEST_RECIPIENT')
  for (const ref of created) await deleteIfAllowed(ref)
  await signInAs(auth, 'TEST_BUILDER')
  await deleteIfAllowed(pending)
  await deleteIfAllowed(forged)
}

// Empty days (answer 29, requirement 10): only the server marks a day empty
// (emptyAt), a day gets its surprise before its midnight or never, and its
// builder can neither move nor delete a stored day, before or after its
// midnight. As the test builder on the test calendar, then as the test recipient
// on the calendar they build. A surprise a check writes is deleted at the end,
// and a day a check should not have deleted is written back.
const YEAR_MS = 365 * 24 * 60 * 60 * 1000
const dayRefOf = (calendarId, day) => doc(db, 'calendars', calendarId, 'days', day.id)
const surpriseOf = (calendarId, day) => doc(db, 'calendars', calendarId, 'surprises', day.id)
const testSurprise = (day) => ({ unlockAt: day.data().unlockAt, type: 'message', title: 'check:lock', body: 'Prueba de check:lock.' })
const futureDay = days.docs.find((day) => day.data().unlockAt.toMillis() > now)
const swappedPath = `calendars/${TEST_SWAPPED_CALENDAR_ID}`
let restoreDay = null
let filledSurprise = null
let lateSurprise = null
try {
  if (openDay) {
    const { number, unlockAt } = openDay.data()
    await expectWrite(
      `the builder rewrites day ${number}, already unlocked, as it is`,
      () => setDoc(dayRefOf(TEST_CALENDAR_ID, openDay), { number, unlockAt }, { merge: true }),
      'allowed',
    )
    await expectWrite(
      `the builder cannot move day ${number}, already unlocked, to a later date`,
      () => updateDoc(dayRefOf(TEST_CALENDAR_ID, openDay), { unlockAt: Timestamp.fromMillis(now + YEAR_MS) }),
      'denied',
    )
    await expectWrite(`the builder cannot delete day ${number}, already unlocked`, () => deleteDoc(dayRefOf(TEST_CALENDAR_ID, openDay)), 'denied')
  }
  if (futureDay) {
    const { number, unlockAt } = futureDay.data()
    await expectWrite(
      `the builder cannot mark day ${number} empty`,
      () => updateDoc(dayRefOf(TEST_CALENDAR_ID, futureDay), { emptyAt: serverTimestamp() }),
      'denied',
    )
    // Before its midnight too, the builder cannot push the deadline the job judges.
    await expectWrite(
      `the builder cannot move day ${number}, still ahead, to a later date`,
      () => updateDoc(dayRefOf(TEST_CALENDAR_ID, futureDay), { unlockAt: Timestamp.fromMillis(now + YEAR_MS) }),
      'denied',
    )
    // Should the delete go through, the finally below writes the day back.
    restoreDay = { ref: dayRefOf(TEST_CALENDAR_ID, futureDay), data: { number, unlockAt } }
    await expectWrite(`the builder cannot delete day ${number}, still ahead`, () => deleteDoc(restoreDay.ref), 'denied')
  } else {
    skipped.push('marking, moving and deleting a day before its date: no day of the test calendar is still ahead')
  }
  const emptyDay = days.docs.find((day) => day.data().emptyAt)
  if (emptyDay) {
    await expectWrite(
      `the builder cannot fill day ${emptyDay.data().number}, left empty`,
      () => setDoc(surpriseOf(TEST_CALENDAR_ID, emptyDay), testSurprise(emptyDay)),
      'denied',
    )
  } else {
    skipped.push('filling a day left empty: the midnight job has marked no day of the test calendar empty yet')
  }

  // As the test recipient, the builder of the swapped calendar: its days
  // without a surprise, before and after their midnight.
  await signInAs(auth, 'TEST_RECIPIENT')
  const swappedDays = await getDocs(collection(db, swappedPath, 'days'))
  const filledIds = new Set((await getDocs(collection(db, swappedPath, 'surprises'))).docs.map((surprise) => surprise.id))
  const unfilled = swappedDays.docs.filter((day) => !filledIds.has(day.id))
  const lateDay = unfilled.find((day) => day.data().unlockAt.toMillis() <= now)
  const earlyDay = unfilled.find((day) => day.data().unlockAt.toMillis() > now)
  if (lateDay) {
    lateSurprise = surpriseOf(TEST_SWAPPED_CALENDAR_ID, lateDay)
    await expectWrite(
      `the recipient cannot fill day ${lateDay.data().number} of the calendar they build after its midnight`,
      () => setDoc(lateSurprise, testSurprise(lateDay)),
      'denied',
    )
  } else {
    skipped.push('filling a day after its midnight: every past day of the swapped calendar has a surprise')
  }
  if (earlyDay) {
    filledSurprise = surpriseOf(TEST_SWAPPED_CALENDAR_ID, earlyDay)
    await expectWrite(
      `the recipient fills day ${earlyDay.data().number} of the calendar they build before its midnight`,
      () => setDoc(filledSurprise, testSurprise(earlyDay)),
      'allowed',
    )
  } else {
    skipped.push('filling a day before its midnight: no day of the swapped calendar is still ahead and empty')
  }
} finally {
  // Cleanup, even when a check above throws: each write is undone by the
  // account that made it. The deleted day is written back with its own values
  // whatever happened (a merge of equal values changes nothing).
  if (auth.currentUser?.uid !== recipientUid) await signInAs(auth, 'TEST_RECIPIENT')
  if (filledSurprise) await deleteIfAllowed(filledSurprise)
  if (lateSurprise) await deleteIfAllowed(lateSurprise)
  await signInAs(auth, 'TEST_BUILDER')
  if (restoreDay) await setDoc(restoreDay.ref, restoreDay.data, { merge: true })
}

// A new day opens at its own midnight (firestore.rules, opensAtItsMidnight), so
// a day written late, or with a later date, cannot give its builder more time;
// and the calendar's dates, which the midnight job reads, are frozen. As the test
// builder, on a scratch calendar whose date T began 30 minutes ago, deleted at
// the end. Its day documents stay behind, out of sight: the rules deny deleting
// a day, and without its calendar nobody can read it.
const HOUR_MS = 60 * 60 * 1000
const DAY_MS = 24 * HOUR_MS
// The rules' reading of a targetDate, local midnight of its date T: before noon
// UTC, T is its UTC date; from noon on, the next one.
function localDayOf(millis) {
  const at = new Date(millis)
  const utcDate = Date.UTC(at.getUTCFullYear(), at.getUTCMonth(), at.getUTCDate())
  return new Date(millis - utcDate < 12 * HOUR_MS ? utcDate : utcDate + DAY_MS).getUTCDate()
}
const scratch = doc(collection(db, 'calendars'))
try {
  await signInAs(auth, 'TEST_BUILDER')
  const target = Date.now() - HOUR_MS / 2
  await expectWrite(
    'the builder creates a calendar for their partner',
    () => setDoc(scratch, {
      occasion: 'christmas',
      title: 'check:lock',
      targetDate: Timestamp.fromMillis(target),
      timeZone: 'America/Bogota',
      builderUid,
      recipientUid,
      memberUids: [builderUid, recipientUid],
      coupleId: TEST_COUPLE_ID,
    }),
    'allowed',
  )
  if (!results.at(-1).ok) throw new Error('the scratch calendar for the new-day checks could not be created')
  const number = localDayOf(target)
  const dayT = doc(db, 'calendars', scratch.id, 'days', String(number).padStart(2, '0'))
  await expectWrite(
    `the builder cannot write day ${number} to open a year after its date`,
    () => setDoc(dayT, { number, unlockAt: Timestamp.fromMillis(target + YEAR_MS) }),
    'denied',
  )
  // Within the hour the rules allow for a daylight saving change, but after the
  // day's midnight: a day written late cannot open in the future.
  await expectWrite(
    `the builder cannot write day ${number}, after its midnight, to open later`,
    () => setDoc(dayT, { number, unlockAt: Timestamp.fromMillis(target + 50 * 60 * 1000) }),
    'denied',
  )
  await expectWrite(
    `the builder cannot write a new day ${number} already marked empty`,
    () => setDoc(dayT, { number, unlockAt: Timestamp.fromMillis(target), emptyAt: serverTimestamp() }),
    'denied',
  )
  // The control: the same missing day at its own midnight, the way the app repairs it.
  await expectWrite(
    `the builder writes the missing day ${number} at its own midnight`,
    () => setDoc(dayT, { number, unlockAt: Timestamp.fromMillis(target) }),
    'allowed',
  )
  await expectWrite('the builder saves the colors of a calendar', () => updateDoc(scratch, { palette: 'check-lock' }), 'allowed')
  await expectWrite(
    "the builder cannot move a calendar's date",
    () => updateDoc(scratch, { targetDate: Timestamp.fromMillis(target + YEAR_MS) }),
    'denied',
  )
  await expectWrite("the builder cannot change a calendar's time zone", () => updateDoc(scratch, { timeZone: 'Europe/Madrid' }), 'denied')
} catch (error) {
  // The checks above already recorded the failed creation; the rest of the run goes on.
  skipped.push(`the new-day and calendar-date checks: ${error.message}`)
} finally {
  if (auth.currentUser?.uid !== builderUid) await signInAs(auth, 'TEST_BUILDER')
  await deleteIfAllowed(scratch)
}

// Storage: a day's files follow the same lock (storage.rules). The seed puts a
// test photo behind TEST_PHOTO_DAYS; this section only reads.
async function expectDownload(label, download, expected) {
  try {
    await download()
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    const denied = error.code === 'storage/unauthorized'
    results.push({ label: denied ? label : `${label} (${error.code})`, ok: denied && expected === 'denied' })
  }
}

// As the test recipient: the open photo, and the locked one with both ways the app reads a file.
await signInAs(auth, 'TEST_RECIPIENT')
const photoDays = []
for (const number of TEST_PHOTO_DAYS) {
  const day = await getDoc(doc(db, calendarPath, 'days', String(number).padStart(2, '0')))
  photoDays.push({ number, photo: storageRef(storage, testPhotoPath(number)), locked: day.data().unlockAt.toMillis() > Date.now() })
}
const openPhoto = photoDays.find((day) => !day.locked)
const lockedPhoto = photoDays.find((day) => day.locked)
if (openPhoto) {
  await expectDownload(`the recipient downloads the photo of day ${openPhoto.number}, already unlocked`, () => getBytes(openPhoto.photo), 'allowed')
}
if (lockedPhoto) {
  const number = lockedPhoto.number
  await expectDownload(`the recipient cannot download the photo of day ${number} before its date`, () => getBytes(lockedPhoto.photo), 'denied')
  // The app streams video and audio from a download link, so the link is locked too.
  await expectDownload(`the recipient cannot get a link to the photo of day ${number} before its date`, () => getDownloadURL(lockedPhoto.photo), 'denied')
  // As the test builder: their own file, before its date.
  await signInAs(auth, 'TEST_BUILDER')
  await expectDownload(`the builder downloads the photo of day ${number} before its date`, () => getBytes(lockedPhoto.photo), 'allowed')
} else {
  skipped.push('the Storage lock before a date: no test photo day is still locked')
}

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
for (const label of skipped) console.log(`SKIP  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
