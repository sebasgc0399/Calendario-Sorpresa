// Checks the security rules against the cloud Firestore with the test accounts:
// the date lock, the "seen" mark, the day's conversation, the surprise type,
// pairing, that clients cannot write the X, the debts or the debt's amount, that
// a builder can create a calendar only for their partner and delete only a
// scratch one, that only its owner reads and writes users/{uid} and hints/{uid},
// that only a calendar's builder reads its AI lines and nobody writes them, that a day is
// filled before its midnight or never, that its builder cannot choose that
// midnight, and that a surprise opens with its day and cannot be deleted once
// that day has opened.
// Run `npm run seed` right before: it settles the test accounts' debts, which the
// midnight job adds for the empty test days. Exits with 1 if any check fails.
// The recipient's payment account stays on the test couple, a new one each run.
// The lock, mark, conversation and type writes stay on the test calendar: each
// run marks one more unlocked day seen (until every unlocked day has a mark),
// adds a few messages to today's conversation (messages are never deleted),
// rewrites the type of a surprise not yet seen with the type it already has, and
// ends a test photo day's photo list as the seed wrote it. The pairing checks
// write a one-member couple with its invites and delete them at the end, and put
// the test couple's birthday and anniversaries back as the seed left them. The push ID checks write back
// the IDs they read from the recipient's users/{uid}, and the hint checks put back
// the recipient's hints/{uid} (or delete it when it was missing). The empty-day checks delete
// the surprise they write. The two calendars a run writes in the test couple, the
// one the creation checks write and the one the new-day checks write with one day
// document under it, are scratch calendars (scratch: true): the app and the
// midnight job ignore them, and the rules let only their builder delete them. Each
// is deleted, days first, when its section ends, even if a check throws; the run
// ends with one LEFT line per calendar it could not delete, to remove from the
// Firebase console with its days. The Storage section reads the test photos the
// seed put in Storage, which follow the same lock, and adds and deletes one spare
// file. Last, the builder can neither mark the test calendar scratch nor delete it.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth, signOut } from 'firebase/auth'
import {
  Timestamp,
  addDoc,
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
  writeBatch,
} from 'firebase/firestore'
import { deleteObject, getBytes, getDownloadURL, getStorage, ref as storageRef, uploadBytes } from 'firebase/storage'
import {
  TEST_ANNIVERSARIES,
  TEST_BUILDER_BIRTHDAY,
  TEST_COUPLE_ID,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
  TEST_RECIPIENT_BIRTHDAY,
  firebaseConfig,
  inviterName,
  newInviteCode,
  signInAs,
  storageBucket,
  testCalendarId,
  testPhotoPath,
} from './cloud.mjs'

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
// Resolved before any check, so a missing FIREBASE_STORAGE_BUCKET stops the run
// before the first PASS or FAIL line.
const storage = getStorage(app, storageBucket())
// The test calendars are named by their builders' uids (testCalendarId), so the
// run learns both uids first, then signs out for the signed-out checks.
const builderUid = await signInAs(auth, 'TEST_BUILDER')
const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
await signOut(auth)
const TEST_CALENDAR_ID = testCalendarId(builderUid)
const TEST_SWAPPED_CALENDAR_ID = testCalendarId(recipientUid)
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

// The calendars this run writes, each with the test account that built it. They
// are all scratch calendars, which only their builder may delete:
// deleteScratchCalendars deletes the ones written so far, and leftCalendars keeps
// the ids it could not delete, printed at the end.
const scratchCalendars = []
const leftCalendars = []
const ROLE = { TEST_BUILDER: 'the builder', TEST_RECIPIENT: 'the recipient' }

// Only a write the rules allow gets here, so the signed-in user is the builder.
async function createCalendar(ref, data, account) {
  await setDoc(ref, data)
  scratchCalendars.push({ ref, account, uid: auth.currentUser.uid })
}

// As each calendar's builder: its days first (the rules for a day read its
// calendar), then the calendar. Recorded as checks; a calendar whose days or
// itself could not be deleted stays, and goes to leftCalendars.
async function deleteScratchCalendars() {
  for (const { ref, account, uid } of scratchCalendars.splice(0)) {
    const who = ROLE[account]
    try {
      if (auth.currentUser?.uid !== uid) await signInAs(auth, account)
      const days = await getDocs(collection(ref, 'days'))
      if (!days.empty) {
        await expectWrite(
          `${who} deletes the days of a scratch calendar they built`,
          () => Promise.all(days.docs.map((day) => deleteDoc(day.ref))),
          'allowed',
        )
      }
      if (days.empty || results.at(-1).ok) {
        await expectWrite(`${who} deletes a scratch calendar they built`, () => deleteDoc(ref), 'allowed')
      }
      if (!results.at(-1).ok) leftCalendars.push(ref.id)
    } catch (error) {
      results.push({ label: `${who} deletes a scratch calendar they built (${error.code ?? error.message})`, ok: false })
      leftCalendars.push(ref.id)
    }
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
const messagesOf = (day) => collection(db, calendarPath, 'opens', day.id, 'messages')
const hasMark = async (day) => (await getDoc(opensRef(day))).exists()
const seenMark = () => ({ seenAt: serverTimestamp() })
// The reaction the recipient used to write on opens/{dayId}, before the conversation.
const textReaction = (text) => ({ reaction: { text, at: serverTimestamp() } })
const message = (authorUid, text) => ({ authorUid, text, sentAt: serverTimestamp() })
// A day's conversation stays open for 24 hours from its unlockAt.
const DAY_MS = 24 * 60 * 60 * 1000
const HOUR_MS = 60 * 60 * 1000
// The end of a day's month, as the rules compute it (monthEndOf, answer 61): the
// days left in the month of the day's unlockAt, counted in UTC from twelve hours
// later, after that unlockAt.
function monthEndOf(unlockAtMillis) {
  const noon = new Date(unlockAtMillis + 12 * HOUR_MS)
  const lastDay = new Date(Date.UTC(noon.getUTCFullYear(), noon.getUTCMonth() + 1, 0)).getUTCDate()
  return unlockAtMillis + (lastDay - noon.getUTCDate() + 1) * DAY_MS
}

// The rules' size() counts "characters" without naming the unit. 1000 x U+00F1
// (ñ) is 1000 code points and 1000 UTF-16 units but 2000 UTF-8 bytes: the app
// allows it as a message, so the rules must too.
const ENYE_TEXT = 'ñ'.repeat(1000)

// Signed out.
await expectRead('without signing in, the calendar is denied', calendarPath, 'denied')
await expectRead('without signing in, the test couple is denied', couplePath, 'denied')

// The days that hold a surprise, as the builder lists them. The day's number
// does not say it: a test calendar first seeded mid-month keeps the days that
// had already opened empty for good (the rules refuse a surprise on a past day).
await signInAs(auth, 'TEST_BUILDER')
const surpriseIds = new Set((await getDocs(collection(db, calendarPath, 'surprises'))).docs.map((found) => found.id))

// As the test recipient: the lock, the seen mark, the reactions, their couple.
await signInAs(auth, 'TEST_RECIPIENT')
const days = await getDocs(collection(db, calendarPath, 'days'))
const now = Date.now()
// Only the days that hold a surprise prove the lock: reading a missing surprise
// is denied to the recipient for another reason (it has no unlockAt).
const withSurprise = days.docs.filter((day) => day.data().number <= TEST_LAST_SURPRISE_DAY && surpriseIds.has(day.id))
const openDays = withSurprise.filter((day) => day.data().unlockAt.toMillis() <= now)
const openDay = openDays[0]
const lockedDay = withSurprise.find((day) => day.data().unlockAt.toMillis() > now)
const marked = await Promise.all(openDays.map(hasMark))
const unmarked = openDays.filter((_, index) => !marked[index])
results.push({ label: `the recipient reads the grid (${days.size} days)`, ok: days.size > 0 })

if (openDay) {
  await expectRead(`the recipient opens day ${openDay.data().number}, already unlocked`, `${calendarPath}/surprises/${openDay.id}`, 'allowed')
} else {
  skipped.push('the recipient opens a day and marks it seen: no day with a surprise has opened yet')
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
  // The first unlocked day got its mark on the first run. The reaction gave way
  // to the day's conversation: opens/{dayId} never changes after its create.
  await expectWrite(
    `the recipient cannot add a reaction to day ${openDay.data().number} any more`,
    () => updateDoc(opensRef(openDay), textReaction('a'.repeat(100))),
    'denied',
  )
}

// Pairing: the test recipient joined the test couple in the seed.
await expectRead('the recipient reads their couple', couplePath, 'allowed')
// The query the app runs to find its couple. A denial would read as "not paired".
await expectQuery(
  'the recipient finds their couple with the app\'s query',
  query(collection(db, 'couples'), where('memberUids', 'array-contains', recipientUid)),
  'allowed',
)
await expectWrite(
  'the recipient cannot add a third member to their couple',
  () => updateDoc(doc(db, couplePath), { memberUids: arrayUnion('someone-else') }),
  'denied',
)
await expectWrite(
  'the recipient cannot put an invite code on their complete couple',
  () => updateDoc(doc(db, couplePath), { inviteCode: newInviteCode() }),
  'denied',
)

// Birthdays and anniversaries («Tu cuenta», U2.1 and U2.6): each member writes
// only their own birthday, either member the couple's 0 to 2 anniversaries,
// distinct and ascending. Each allowed change is put back as the seed left it.
{
  const coupleRef = doc(db, couplePath)
  const stored = (await getDoc(coupleRef)).data()
  const partnerUid = stored.memberUids.find((uid) => uid !== recipientUid)
  const ownBirthday = `birthdays.${recipientUid}`
  await expectWrite('the recipient changes their own birthday', () => updateDoc(coupleRef, { [ownBirthday]: '--02-29' }), 'allowed')
  await expectWrite('the recipient puts their birthday back', () => updateDoc(coupleRef, { [ownBirthday]: TEST_RECIPIENT_BIRTHDAY }), 'allowed')
  await expectWrite(
    'the recipient cannot change their partner\'s birthday',
    () => updateDoc(coupleRef, { [`birthdays.${partnerUid}`]: '--01-01' }),
    'denied',
  )
  // memberEmails: «Tu pareja: <email>» shows who joined, so each entry is its
  // member's token email, which nobody else changes and nobody removes.
  await expectWrite(
    'the recipient cannot change their partner\'s email',
    () => updateDoc(coupleRef, { [`memberEmails.${partnerUid}`]: 'otra@example.com' }),
    'denied',
  )
  await expectWrite(
    'the recipient cannot store another email as their own',
    () => updateDoc(coupleRef, { [`memberEmails.${recipientUid}`]: 'otra@example.com' }),
    'denied',
  )
  await expectWrite(
    'the recipient cannot remove their own email',
    () => updateDoc(coupleRef, { [`memberEmails.${recipientUid}`]: deleteField() }),
    'denied',
  )
  for (const birthday of ['04-07', '--13-07', '--04-32', '--4-7']) {
    await expectWrite(
      `the recipient cannot store a birthday as "${birthday}"`,
      () => updateDoc(coupleRef, { [ownBirthday]: birthday }),
      'denied',
    )
  }
  await expectWrite('the recipient changes the anniversaries', () => updateDoc(coupleRef, { anniversaries: ['--01-01'] }), 'allowed')
  await expectWrite('the recipient clears the anniversaries', () => updateDoc(coupleRef, { anniversaries: [] }), 'allowed')
  await expectWrite('the recipient puts the anniversaries back', () => updateDoc(coupleRef, { anniversaries: TEST_ANNIVERSARIES }), 'allowed')
  for (const [label, anniversaries] of [
    ['three anniversaries', ['--01-01', '--02-02', '--03-03']],
    ['the same anniversary twice', ['--07-09', '--07-09']],
    ['anniversaries out of order', ['--12-04', '--07-09']],
    ['an anniversary as "7-9"', ['7-9']],
  ]) {
    await expectWrite(`the recipient cannot store ${label}`, () => updateDoc(coupleRef, { anniversaries }), 'denied')
  }
  await expectWrite(
    'the recipient cannot change the anniversaries and the debt\'s amount together',
    // An amount other than the stored one, so the write is a real change.
    () => updateDoc(coupleRef, { anniversaries: ['--01-01'], debtAmount: stored.debtAmount === 1 ? 2 : 1 }),
    'denied',
  )
}

// The debt of the third X. Only the server writes X and debts, and no Admin SDK
// key is at hand, so no debt can be opened here: these probes show that a
// client cannot write either one, nor the debt's amount (only the developer sets
// it, from the console). The block itself (a debtor cannot open an unseen day,
// nor fill or change a surprise of the calendar they build, redeeming a voucher
// aside; seen days stay readable) and "only the creditor clears" are read in
// firestore.rules (owesDebt, mayOpenDay, clearsPartnerDebt) and proved on the
// local emulators. The builder probes below, made without a debt, are the
// allowed side of the building block.
// An update that changes nothing touches no field, so the rules let it through
// whatever it names: each probe reads the couple first and writes values that
// differ from the stored ones. A missing key is not a stored 0: writing 0 adds
// the key, which is a change.
const coupleRef = doc(db, couplePath)
const couple = (await getDoc(coupleRef)).data()
const partnerUid = couple.memberUids.find((uid) => uid !== recipientUid)
const storedX = (uid) => couple.xCounts?.[uid]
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
// "No lo pondré yo" (answer 43): only the developer sets the amount, from the
// console. A valid amount other than the stored one, so only the key can refuse it.
await expectWrite(
  'the recipient cannot set the debt amount',
  () => updateDoc(coupleRef, { debtAmount: couple.debtAmount === 50000 ? 60000 : 50000 }),
  'denied',
)
// "Ya me pagó" needs an open debt of the partner: with none, it is denied. With
// a debt it would be allowed; with a stored 0 X and no debt it would change
// nothing. A partner without an X key gets one from this write: a real change.
if (partnerUid in (couple.debts ?? {})) {
  skipped.push('clearing a debt the partner does not have: the partner has an open debt')
} else if (storedX(partnerUid) === 0) {
  skipped.push('clearing a debt the partner does not have: the partner has a stored 0 X and no debt, so the write would change nothing')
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

// The AI (functions/ai.js): only its owner reads and writes hints/{uid}, a text
// of at most 1000 characters and the register "tu" or "usted"; only a calendar's
// builder reads its lines (ideas/{dayId}); nobody reads the daily caps
// (aiUsage/{uid}). The last write puts the recipient's hints back as they were.
const hintsRef = (uid) => doc(db, 'hints', uid)
const ideasPath = (calendarId, dayId) => `calendars/${calendarId}/ideas/${dayId}`
const firstDayId = days.docs[0].id
await expectRead('the recipient reads its own hints', `hints/${recipientUid}`, 'allowed')
const recipientHints = await getDoc(hintsRef(recipientUid)).then((snapshot) => snapshot.data() ?? null, () => null)
await expectWrite('the recipient writes its own hints', () => setDoc(hintsRef(recipientUid), { text: 'Le gusta el café', register: 'usted' }), 'allowed')
await expectWrite('the recipient cannot store hints of 1001 characters', () => setDoc(hintsRef(recipientUid), { text: 'ñ'.repeat(1001) }), 'denied')
await expectWrite('the recipient cannot store the register "vos"', () => setDoc(hintsRef(recipientUid), { register: 'vos' }), 'denied')
await expectWrite('the recipient cannot add another field to its hints', () => setDoc(hintsRef(recipientUid), { text: 'Le gusta el mar', other: true }), 'denied')
await expectWrite(
  'the recipient puts its hints back',
  () => (recipientHints ? setDoc(hintsRef(recipientUid), recipientHints) : deleteDoc(hintsRef(recipientUid))),
  'allowed',
)
await expectRead("the recipient cannot read the builder's AI lines for a day", ideasPath(TEST_CALENDAR_ID, firstDayId), 'denied')
await expectRead('the recipient reads the AI lines of the calendar it builds', ideasPath(TEST_SWAPPED_CALENDAR_ID, firstDayId), 'allowed')
await expectRead('the recipient cannot read its AI usage', `aiUsage/${recipientUid}`, 'denied')

// As the test builder: the lock, who may write the mark, the type, invitations,
// and someone else's push IDs.
await signInAs(auth, 'TEST_BUILDER')
// The same document and value the recipient was just allowed: only the identity differs.
await expectRead("the builder cannot read the recipient's push IDs", `users/${recipientUid}`, 'denied')
await expectWrite(
  "the builder cannot write the recipient's push IDs",
  () => setDoc(userRef(recipientUid), { fcmIds: recipientPushIds }),
  'denied',
)
await expectRead("the builder cannot read the recipient's hints", `hints/${recipientUid}`, 'denied')
await expectWrite("the builder cannot write the recipient's hints", () => setDoc(hintsRef(recipientUid), { register: 'tu' }), 'denied')
await expectRead('the builder reads the AI lines for a day', ideasPath(TEST_CALENDAR_ID, firstDayId), 'allowed')
await expectWrite(
  'the builder cannot write the AI lines for a day: only the server does',
  () => setDoc(doc(db, ideasPath(TEST_CALENDAR_ID, firstDayId)), { types: {} }),
  'denied',
)
if (lockedDay) {
  await expectRead(`the builder opens day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'allowed')
}
if (openDay) {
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
// Photos: a photo surprise lists 1 to 15 Storage paths, each in its own day's
// folder of its own calendar, none twice. Only on a photo day still ahead and
// not seen (the rules freeze a surprise's content once its day opens); the last
// write puts back the seed's test photo.
let photoDay
const photoDaysAhead = withSurprise.filter((found) => TEST_PHOTO_DAYS.includes(found.data().number) && found.data().unlockAt.toMillis() > now)
for (const day of photoDaysAhead) {
  if (!(await hasMark(day))) {
    photoDay = day
    break
  }
}
if (photoDay) {
  const number = photoDay.data().number
  const folder = `${calendarPath}/surprises/${photoDay.id}`
  const paths = (count) => Array.from({ length: count }, (_, index) => `${folder}/check-lock-${index}.jpg`)
  const otherDayId = photoDay.id === '01' ? '02' : '01'
  const setPhotos = (label, photos, expected) =>
    expectWrite(`the builder ${label} day ${number}`, () => updateDoc(surpriseRef(photoDay), { photos }), expected)
  await setPhotos('puts 15 photos in', paths(15), 'allowed')
  await setPhotos('cannot put 16 photos in', paths(16), 'denied')
  await setPhotos('cannot leave an empty photo list in', [], 'denied')
  await setPhotos('cannot put the same photo twice in', [paths(1)[0], paths(1)[0]], 'denied')
  await setPhotos("cannot put another day's photo in", [`${calendarPath}/surprises/${otherDayId}/check-lock-0.jpg`], 'denied')
  await setPhotos('cannot put a photo of another calendar in', [`calendars/another/surprises/${photoDay.id}/check-lock-0.jpg`], 'denied')
  await setPhotos('cannot put a photo that is not a path in', [{ path: paths(1)[0] }], 'denied')
  await setPhotos('puts back the test photo of', [testPhotoPath(TEST_CALENDAR_ID, number)], 'allowed')
} else {
  skipped.push('the photo list: no test photo day is still ahead without a seen mark')
}
// Only a photo surprise holds photos.
if (typedDay) {
  const stored = (await getDoc(surpriseRef(typedDay))).data()?.type
  if (stored !== 'photo') {
    await expectWrite(
      `the builder cannot put photos in day ${typedDay.data().number} (${stored})`,
      () => updateDoc(surpriseRef(typedDay), { photos: [`${calendarPath}/surprises/${typedDay.id}/check-lock-0.jpg`] }),
      'denied',
    )
  } else {
    skipped.push(`photos on a surprise of another type: the day these checks use (${typedDay.data().number}) is a photo`)
  }
}

// Deadlines: a voucher's expiresAt and a challenge's dueAt, each a timestamp
// after the day's unlockAt, each only on its own type. The seed writes vouchers
// and a challenge; they are found by their type, on a day still ahead (the rules
// freeze a surprise's content once its day opens). Each allowed change writes
// back the value it found.
const surprisesNow = (await getDocs(collection(db, calendarPath, 'surprises'))).docs
const marks = new Map(await Promise.all(surprisesNow.map(async (found) => [found.id, await hasMark(found)])))
const ofType = (type) => surprisesNow.filter((found) => found.data().type === type)
const isAhead = (found) => found.data().unlockAt.toMillis() > now
const unseenVoucher = ofType('voucher').find((found) => isAhead(found) && !marks.get(found.id))
const unseenChallenge = ofType('challenge').find((found) => isAhead(found) && !marks.get(found.id))
// Day ids are the zero-padded day number.
const dayLabel = (found) => `day ${Number.parseInt(found.id, 10)}`
async function checkDeadline(found, field) {
  const label = dayLabel(found)
  const stored = found.data()[field]
  const opensAt = found.data().unlockAt
  const set = (value) => () => updateDoc(found.ref, { [field]: value })
  await expectWrite(`the builder sets the ${field} of ${label} a month after it opens`, set(Timestamp.fromMillis(opensAt.toMillis() + 30 * DAY_MS)), 'allowed')
  await expectWrite(`the builder cannot set the ${field} of ${label} before it opens`, set(Timestamp.fromMillis(opensAt.toMillis() - DAY_MS)), 'denied')
  await expectWrite(`the builder cannot set the ${field} of ${label} as text`, set('31 de diciembre'), 'denied')
  if (stored) await expectWrite(`the builder writes back the ${field} of ${label}`, set(stored), 'allowed')
}
if (unseenVoucher) await checkDeadline(unseenVoucher, 'expiresAt')
else skipped.push('the expiry of a voucher: no test voucher still ahead without a seen mark')
if (unseenChallenge) await checkDeadline(unseenChallenge, 'dueAt')
else skipped.push('the deadline of a challenge: no test challenge still ahead without a seen mark')
const typedDayType = typedDay && (await getDoc(surpriseRef(typedDay))).data()?.type
if (typedDayType === 'message') {
  const later = Timestamp.fromMillis(typedDay.data().unlockAt.toMillis() + 30 * DAY_MS)
  await expectWrite(`the builder cannot give message day ${typedDay.data().number} an expiry`, () => updateDoc(surpriseRef(typedDay), { expiresAt: later }), 'denied')
  await expectWrite(`the builder cannot give message day ${typedDay.data().number} a deadline`, () => updateDoc(surpriseRef(typedDay), { dueAt: later }), 'denied')
} else if (typedDay) {
  skipped.push(`a deadline on a message: the day these checks use (${typedDay.data().number}) is a ${typedDayType}`)
}

// Redeeming: never after the voucher expired. Both kinds need the seen mark,
// which the recipient writes here when it is missing (they are unlocked). A
// voucher opens with its day (firestore.rules), and the seed can write only the
// days still ahead, so these probes wait for the seed's test vouchers to open:
// day 22's (it lasts past 2027), day 30's (it expires when day 31 opens) and day
// 31's. Before December 22 they skip; a voucher redeemed on an earlier run stays
// redeemed once its day has passed.
const VOUCHERS_NOT_OPEN = 'no test voucher has opened yet: a voucher opens with its day, and the seed writes them on days 22, 30 and 31'
const openVouchers = ofType('voucher').filter((found) => found.data().unlockAt.toMillis() <= now)
const expiredVoucher = openVouchers.find((found) => found.data().expiresAt?.toMillis() <= now && !found.data().redeemedAt)
// An unredeemed one first: a voucher of a day already past keeps the redemption
// of an earlier run. A voucher that expires within a day (day 30's, on December
// 30) is left unredeemed for the expired probe of the next day.
const notExpired = openVouchers.filter((found) => found.data().expiresAt?.toMillis() > now + DAY_MS)
const validVoucher = notExpired.find((found) => !found.data().redeemedAt) ?? notExpired[0]
const toMark = [expiredVoucher, validVoucher].filter((found) => found && !marks.get(found.id))
if (toMark.length > 0) {
  await signInAs(auth, 'TEST_RECIPIENT')
  for (const found of toMark) {
    await expectWrite(`the recipient marks voucher ${dayLabel(found)} seen`, () => setDoc(doc(db, calendarPath, 'opens', found.id), seenMark()), 'allowed')
  }
  await signInAs(auth, 'TEST_BUILDER')
}
const redeem = (found) => () => updateDoc(found.ref, { redeemedAt: serverTimestamp() })
if (expiredVoucher) {
  await expectWrite(`the builder cannot redeem voucher ${dayLabel(expiredVoucher)}, already expired`, redeem(expiredVoucher), 'denied')
} else if (openVouchers.length === 0) {
  skipped.push(`redeeming an expired voucher: ${VOUCHERS_NOT_OPEN}`)
} else {
  skipped.push("redeeming an expired voucher: no open test voucher has expired yet (day 30's expires when day 31 opens)")
}
if (validVoucher && !validVoucher.data().redeemedAt && monthEndOf(validVoucher.data().unlockAt.toMillis()) <= now) {
  // Answer 61: the month closes everything, a voucher not expired included.
  await expectWrite(`the builder cannot redeem voucher ${dayLabel(validVoucher)}, its month has ended (answer 61)`, redeem(validVoucher), 'denied')
} else if (validVoucher && !validVoucher.data().redeemedAt) {
  await expectWrite(`the builder redeems voucher ${dayLabel(validVoucher)}, not expired`, redeem(validVoucher), 'allowed')
} else if (validVoucher) {
  // Redeemed on an earlier run; its day has passed, so the seed cannot write it again.
  await expectWrite(`the builder cannot redeem voucher ${dayLabel(validVoucher)} twice`, redeem(validVoucher), 'denied')
  skipped.push(`redeeming a voucher not expired: ${dayLabel(validVoucher)} was redeemed on an earlier run`)
} else if (openVouchers.length === 0) {
  skipped.push(`redeeming a voucher not expired: ${VOUCHERS_NOT_OPEN}`)
} else {
  skipped.push('redeeming a voucher not expired: every open test voucher has expired or expires within a day')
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

// The day's conversation (opens/{dayId}/messages): both write, only on that day
// (24 hours from its unlockAt) and only once the recipient has opened it; the
// recipient's first reply (id firstReply) has 100 to 200 characters. Messages
// are never changed or deleted, so each run adds two short messages and one of
// 1000 ñ to today's day, and the first run of each day adds its first reply.
// Still signed in as the test builder.
const talkDay = withSurprise.find((day) => {
  const opensAt = day.data().unlockAt.toMillis()
  return opensAt <= now && now < opensAt + DAY_MS
})
if (talkDay) {
  const number = talkDay.data().number
  const firstReply = doc(messagesOf(talkDay), 'firstReply')
  if (!(await hasMark(talkDay))) {
    await expectWrite(
      `the builder cannot write in day ${number} before the recipient opens it`,
      () => addDoc(messagesOf(talkDay), message(builderUid, 'Hola')),
      'denied',
    )
    await signInAs(auth, 'TEST_RECIPIENT')
    await expectWrite(`the recipient marks day ${number} seen, which opens its conversation`, () => setDoc(opensRef(talkDay), seenMark()), 'allowed')
    await signInAs(auth, 'TEST_BUILDER')
  }
  const hadFirstReply = (await getDoc(firstReply)).exists()
  if (!hadFirstReply) {
    await expectWrite(
      `the builder cannot write the recipient's first reply in day ${number}`,
      () => setDoc(firstReply, message(builderUid, 'a'.repeat(100))),
      'denied',
    )
  }
  await expectWrite(`the builder writes in day ${number}`, () => addDoc(messagesOf(talkDay), message(builderUid, 'Mensaje de check:lock')), 'allowed')
  await expectWrite(
    `the builder cannot write in day ${number} in the recipient's name`,
    () => addDoc(messagesOf(talkDay), message(recipientUid, 'Hola')),
    'denied',
  )

  await signInAs(auth, 'TEST_RECIPIENT')
  const write = (label, data, expected) =>
    expectWrite(`the recipient ${label} in day ${number}`, () => addDoc(messagesOf(talkDay), data), expected)
  if (!hadFirstReply) {
    await write('cannot write another message before the first reply', message(recipientUid, 'Hola'), 'denied')
    await expectWrite(`the recipient cannot send a first reply of 99 characters in day ${number}`, () => setDoc(firstReply, message(recipientUid, 'a'.repeat(99))), 'denied')
    await expectWrite(`the recipient cannot send a first reply of 201 characters in day ${number}`, () => setDoc(firstReply, message(recipientUid, 'a'.repeat(201))), 'denied')
    await expectWrite(`the recipient sends a first reply of 100 characters in day ${number}`, () => setDoc(firstReply, message(recipientUid, 'a'.repeat(100))), 'allowed')
  } else {
    skipped.push(`the first reply's length: day ${number} already has one`)
  }
  await expectWrite(
    `the recipient cannot rewrite the first reply in day ${number}`,
    () => setDoc(firstReply, message(recipientUid, 'b'.repeat(100))),
    'denied',
  )
  const sent = doc(messagesOf(talkDay))
  await expectWrite(`the recipient writes a short message in day ${number}`, () => setDoc(sent, message(recipientUid, '¡Gracias!')), 'allowed')
  await write('writes 1000 ñ (2000 UTF-8 bytes)', message(recipientUid, ENYE_TEXT), 'allowed')
  await write('cannot write 1001 characters', message(recipientUid, 'a'.repeat(1001)), 'denied')
  await write('cannot write an empty message', message(recipientUid, ''), 'denied')
  await write("cannot date a message with the phone's clock", { authorUid: recipientUid, text: 'Hola', sentAt: Timestamp.now() }, 'denied')
  await write('cannot add another field to a message', { ...message(recipientUid, 'Hola'), extra: true }, 'denied')
  await expectWrite(`the recipient cannot change a sent message in day ${number}`, () => updateDoc(sent, { text: 'Cambiado' }), 'denied')
  await expectWrite(`the recipient cannot delete a sent message in day ${number}`, () => deleteDoc(sent), 'denied')
  await signInAs(auth, 'TEST_BUILDER')
} else {
  skipped.push('the conversation: no day with a surprise is open today')
}
// After its day, or before its date, nobody writes. The builder needs no first
// reply, so only the time can refuse these.
const pastDay = openDays.find((day) => day.data().unlockAt.toMillis() + DAY_MS <= now)
if (pastDay && (await hasMark(pastDay))) {
  await expectWrite(
    `the builder cannot write in day ${pastDay.data().number} after that day`,
    () => addDoc(messagesOf(pastDay), message(builderUid, 'Tarde')),
    'denied',
  )
  // Answer 59: a day opened late can no longer be answered. A first reply of a
  // valid length, so only the time can refuse it.
  const lateReply = doc(messagesOf(pastDay), 'firstReply')
  if ((await getDoc(lateReply)).exists()) {
    skipped.push(`the recipient's first reply after its day: day ${pastDay.data().number} already has one`)
  } else {
    await signInAs(auth, 'TEST_RECIPIENT')
    await expectWrite(
      `the recipient cannot answer day ${pastDay.data().number} after that day (answer 59)`,
      () => setDoc(lateReply, message(recipientUid, 'a'.repeat(120))),
      'denied',
    )
    await signInAs(auth, 'TEST_BUILDER')
  }
} else {
  skipped.push('the conversation after its day: no past day with a seen mark')
}
if (lockedDay) {
  await expectWrite(
    `the builder cannot write in day ${lockedDay.data().number} before its date`,
    () => addDoc(messagesOf(lockedDay), message(builderUid, 'Pronto')),
    'denied',
  )
}

// Pairing by code (U3): the builder invites with a one-member couple and its
// code, made in one batch, then replaces the code («Crear otra invitación»). The
// recipient, already in the test couple, reads the invite but is never let in:
// a complete couple can be neither changed nor deleted, so no run joins one.
const pending = doc(collection(db, 'couples'))
const forged = doc(collection(db, 'couples'))
const inviteRef = (code) => doc(db, 'invites', code)
const firstCode = newInviteCode()
const secondCode = newInviteCode()
const invite = (coupleRef, overrides = {}) => ({
  coupleId: coupleRef.id,
  inviterUid: builderUid,
  inviterName: inviterName(auth),
  createdAt: serverTimestamp(),
  ...overrides,
})
const pendingCouple = (code, overrides = {}) => ({
  memberUids: [builderUid],
  createdBy: builderUid,
  createdAt: serverTimestamp(),
  memberEmails: { [builderUid]: auth.currentUser.email },
  birthdays: { [builderUid]: TEST_BUILDER_BIRTHDAY },
  inviteCode: code,
  ...overrides,
})
// Writes the batch that write(batch) fills in.
const inBatch = (write) => () => {
  const batch = writeBatch(db)
  write(batch)
  return batch.commit()
}
try {
  await expectWrite(
    'the builder invites with a code, the couple and its invite in one batch',
    inBatch((batch) => batch.set(pending, pendingCouple(firstCode)).set(inviteRef(firstCode), invite(pending))),
    'allowed',
  )
  await expectWrite(
    'the builder cannot make an invite in someone else\'s name',
    inBatch((batch) => {
      const code = newInviteCode()
      batch.set(forged, pendingCouple(code)).set(inviteRef(code), invite(forged, { inviterName: 'Otra persona' }))
    }),
    'denied',
  )
  await expectWrite(
    'the builder cannot make an invite its couple does not name',
    () => setDoc(inviteRef(newInviteCode()), invite(pending)),
    'denied',
  )
  await expectWrite(
    'the builder cannot make a code with letters outside the alphabet (I, L, O, U)',
    inBatch((batch) => {
      const code = 'ILOU2345'
      batch.set(forged, pendingCouple(code)).set(inviteRef(code), invite(forged))
    }),
    'denied',
  )
  await expectWrite(
    'the builder cannot create a couple with their partner\'s birthday',
    () => setDoc(forged, {
      memberUids: [builderUid],
      createdBy: builderUid,
      createdAt: serverTimestamp(),
      memberEmails: { [builderUid]: auth.currentUser.email },
      birthdays: { [recipientUid]: TEST_RECIPIENT_BIRTHDAY },
    }),
    'denied',
  )
  await expectQuery('the builder cannot list the invites', collection(db, 'invites'), 'denied')
  await expectWrite(
    'the builder cannot change the code and keep the old invite',
    inBatch((batch) => batch.set(inviteRef(secondCode), invite(pending)).update(pending, { inviteCode: secondCode })),
    'denied',
  )
  await expectWrite(
    'the builder makes a new code, and the old invite goes in the same batch',
    inBatch((batch) =>
      batch
        .delete(inviteRef(firstCode))
        .set(inviteRef(secondCode), invite(pending))
        .update(pending, { inviteCode: secondCode }),
    ),
    'allowed',
  )

  // As the test recipient again: the invite, joining, and creating calendars.
  await signInAs(auth, 'TEST_RECIPIENT')
  await expectRead('the recipient reads an invite by its code', `invites/${secondCode}`, 'allowed')
  results.push({
    label: 'the replaced code is gone',
    ok: !(await getDoc(inviteRef(firstCode))).exists(),
  })
  await expectRead('the recipient cannot read a couple they have not joined', `couples/${pending.id}`, 'denied')
  const join = (couple) => ({
    memberUids: arrayUnion(recipientUid),
    [`memberEmails.${recipientUid}`]: auth.currentUser.email,
    inviteCode: deleteField(),
    ...couple,
  })
  await expectWrite(
    'the recipient cannot join without deleting the invite',
    () => updateDoc(pending, join()),
    'denied',
  )
  await expectWrite(
    'the recipient cannot join and keep the code on the couple',
    inBatch((batch) => batch.update(pending, join({ inviteCode: secondCode })).delete(inviteRef(secondCode))),
    'denied',
  )
  await expectWrite(
    'the recipient cannot set the inviter\'s birthday while joining',
    inBatch((batch) =>
      batch.update(pending, join({ [`birthdays.${builderUid}`]: '--01-01' })).delete(inviteRef(secondCode)),
    ),
    'denied',
  )
  await expectWrite(
    'the recipient cannot delete someone else\'s invite outside a join',
    () => deleteDoc(inviteRef(secondCode)),
    'denied',
  )
  skipped.push(
    'the recipient joins with a code: a complete couple can be neither changed nor deleted, so only the seed ' +
      'joins (on an empty database); an expired code needs a backdated invite, which no client can write',
  )

  // Creation: the test recipient builds scratch calendars for the test builder.
  // The one the rules allow is deleted in the finally below.
  const calendarFor = (recipient, coupleId) => ({
    occasion: 'christmas',
    title: 'check:lock',
    targetDate: Timestamp.now(),
    builderUid: recipientUid,
    recipientUid: recipient,
    memberUids: [recipientUid, recipient],
    ...(coupleId ? { coupleId } : {}),
    scratch: true,
  })
  async function expectCreate(label, data, expected) {
    // A denied creation that went through is deleted too, with the rest.
    await expectWrite(label, () => createCalendar(doc(collection(db, 'calendars')), data, 'TEST_RECIPIENT'), expected)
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
  // Cleanup, even when a check above throws: the recipient deletes the scratch
  // calendars they built, and the inviter deletes the invites and the couples.
  await deleteScratchCalendars()
  await signInAs(auth, 'TEST_BUILDER')
  await deleteIfAllowed(inviteRef(firstCode))
  await deleteIfAllowed(inviteRef(secondCode))
  await deleteIfAllowed(pending)
  await deleteIfAllowed(forged)
}

// Empty days (answer 29, requirement 10): only the server marks a day empty
// (emptyAt), a day gets its surprise before its midnight or never, and its
// builder can neither move nor delete a stored day, before or after its
// midnight. A surprise opens with its day, and once that day has opened its
// builder cannot delete it. As the test builder on the test calendar, then as
// the test recipient on the calendar they build. A surprise a check writes is
// deleted at the end, and a day a check should not have deleted is written back.
// A past surprise a check should not have deleted cannot be written back (the
// rules give no day a surprise after its midnight): the seed's swapped calendar
// would keep that day empty.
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
  const openFilledDay = swappedDays.docs.find((day) => filledIds.has(day.id) && day.data().unlockAt.toMillis() <= now)
  if (openFilledDay) {
    await expectWrite(
      `the recipient cannot delete the surprise of day ${openFilledDay.data().number} of the calendar they build, already open`,
      () => deleteDoc(surpriseOf(TEST_SWAPPED_CALENDAR_ID, openFilledDay)),
      'denied',
    )
  } else {
    skipped.push('deleting a surprise whose day has opened: no day of the swapped calendar with a surprise has opened yet')
  }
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
    const number = earlyDay.data().number
    const early = Timestamp.fromMillis(now - HOUR_MS)
    filledSurprise = surpriseOf(TEST_SWAPPED_CALENDAR_ID, earlyDay)
    // Before its day, and opening an hour ago: the recipient could read it now.
    await expectWrite(
      `the recipient cannot fill day ${number} of the calendar they build with a surprise that opens before its day`,
      () => setDoc(filledSurprise, { ...testSurprise(earlyDay), unlockAt: early }),
      'denied',
    )
    await expectWrite(
      `the recipient fills day ${number} of the calendar they build before its midnight`,
      () => setDoc(filledSurprise, testSurprise(earlyDay)),
      'allowed',
    )
    await expectWrite(
      `the recipient cannot move the surprise of day ${number} of the calendar they build to open before its day`,
      () => updateDoc(filledSurprise, { unlockAt: early }),
      'denied',
    )
    await expectWrite(
      `the recipient deletes the surprise of day ${number} of the calendar they build, still ahead`,
      () => deleteDoc(filledSurprise),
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
// and the calendar's dates, which the midnight job reads, are frozen, and so is
// its scratch mark. As the test builder, on a scratch calendar whose date T began
// 30 minutes ago; the test recipient, its other member, cannot delete it. Its
// builder deletes it, with its day document, in the finally below.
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
    () => createCalendar(scratch, {
      occasion: 'christmas',
      title: 'check:lock',
      targetDate: Timestamp.fromMillis(target),
      timeZone: 'America/Bogota',
      builderUid,
      recipientUid,
      memberUids: [builderUid, recipientUid],
      coupleId: TEST_COUPLE_ID,
      scratch: true,
    }, 'TEST_BUILDER'),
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
  await expectWrite('the builder cannot remove the scratch mark of a calendar', () => updateDoc(scratch, { scratch: deleteField() }), 'denied')
  await signInAs(auth, 'TEST_RECIPIENT')
  await expectWrite('the recipient cannot delete a scratch calendar they do not build', () => deleteDoc(scratch), 'denied')
} catch (error) {
  // The checks above already recorded the failed creation; the rest of the run goes on.
  skipped.push(`the new-day and calendar-date checks: ${error.message}`)
} finally {
  // Cleanup, even when a check above throws: the builder deletes the scratch
  // calendar and its day.
  await deleteScratchCalendars()
}

// Storage: a day's files follow the same lock (storage.rules). This section
// reads a file of an unlocked day and the test photo behind TEST_PHOTO_DAYS,
// and the builder adds and deletes one spare file.
async function expectDownload(label, download, expected) {
  try {
    await download()
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    const denied = error.code === 'storage/unauthorized'
    results.push({ label: denied ? label : `${label} (${error.code})`, ok: denied && expected === 'denied' })
  }
}

// As the test recipient: the first file of an unlocked day, whatever its type,
// and the locked test photo with both ways the app reads a file.
await signInAs(auth, 'TEST_RECIPIENT')
let openFile
for (const day of openDays) {
  const surprise = (await getDoc(doc(db, calendarPath, 'surprises', day.id))).data()
  const path = surprise?.photos?.[0] ?? surprise?.media?.path
  if (path) {
    openFile = { number: day.data().number, ref: storageRef(storage, path) }
    break
  }
}
const photoDays = []
for (const number of TEST_PHOTO_DAYS) {
  const day = await getDoc(doc(db, calendarPath, 'days', String(number).padStart(2, '0')))
  photoDays.push({ number, photo: storageRef(storage, testPhotoPath(TEST_CALENDAR_ID, number)), locked: day.data().unlockAt.toMillis() > Date.now() })
}
const lockedPhoto = photoDays.find((day) => day.locked)
if (openFile) {
  await expectDownload(`the recipient downloads the file of day ${openFile.number}, already unlocked`, () => getBytes(openFile.ref), 'allowed')
} else {
  skipped.push('the Storage lock after a date: no unlocked day holds a file yet')
}
if (lockedPhoto) {
  const number = lockedPhoto.number
  await expectDownload(`the recipient cannot download the photo of day ${number} before its date`, () => getBytes(lockedPhoto.photo), 'denied')
  // The app streams video and audio from a download link, so the link is locked too.
  await expectDownload(`the recipient cannot get a link to the photo of day ${number} before its date`, () => getDownloadURL(lockedPhoto.photo), 'denied')
  // As the test builder: their own file, before its date.
  await signInAs(auth, 'TEST_BUILDER')
  await expectDownload(`the builder downloads the photo of day ${number} before its date`, () => getBytes(lockedPhoto.photo), 'allowed')
  // The photo list protects its files: the one the surprise names stays, and a
  // new one the surprise does not name can go. (If a denial ever let the first
  // delete through, the next `npm run seed` uploads the test photo again.)
  await expectDownload(`the builder cannot delete the photo day ${number} lists`, () => deleteObject(lockedPhoto.photo), 'denied')
  const spare = storageRef(storage, `${calendarPath}/surprises/${String(number).padStart(2, '0')}/check-lock-${Date.now()}.png`)
  await expectDownload(`the builder adds another photo to day ${number}`, () => uploadBytes(spare, new Uint8Array([0]), { contentType: 'image/png' }), 'allowed')
  await expectDownload(`the builder deletes a photo day ${number} does not list`, () => deleteObject(spare), 'allowed')
} else {
  skipped.push('the Storage lock before a date: no test photo day is still locked')
}

// The proof of a challenge (storage.rules, canSendProof), as the test recipient:
// sent before its deadline, refused after it (answer 51) and refused once its
// month has ended (answer 61). The seed's challenge opens on day 23 and is due
// by December 30; an allowed probe replaces its proof with a one-byte PNG.
const openChallenges = ofType('challenge').filter((found) => found.data().unlockAt.toMillis() <= now)
if (openChallenges.length === 0) skipped.push("the proof of a challenge: the seed's challenge has not opened yet (day 23)")
for (const found of openChallenges) {
  const { unlockAt: opensAt, dueAt } = found.data()
  const send = () => uploadBytes(storageRef(storage, `${calendarPath}/proofs/${found.id}/proof`), new Uint8Array([0]), { contentType: 'image/png' })
  const label = `the proof of challenge ${dayLabel(found)}`
  if (auth.currentUser?.uid !== recipientUid) await signInAs(auth, 'TEST_RECIPIENT')
  if (monthEndOf(opensAt.toMillis()) <= now) {
    await expectDownload(`the recipient cannot send ${label}, its month has ended (answer 61)`, send, 'denied')
  } else if (dueAt && dueAt.toMillis() <= now) {
    await expectDownload(`the recipient cannot send ${label} after its deadline (answer 51)`, send, 'denied')
  } else {
    await expectDownload(`the recipient sends ${label} before its deadline`, send, 'allowed')
  }
}

// As the test builder, last: a calendar that is not scratch can be neither deleted
// nor marked scratch. Last, because the checks above read the test calendar.
// These two checks never leave the test calendar marked: under rules that let
// the mark through (the old ones, or new ones not applied yet), a delete would
// then be real, and the freeze would keep `npm run seed` from removing the mark.
// So the delete goes first, a mark that gets through is removed at once, and a
// test calendar that already carries one skips both checks.
if (auth.currentUser?.uid !== builderUid) await signInAs(auth, 'TEST_BUILDER')
const testCalendar = doc(db, calendarPath)
const isMarked = async () => (await getDoc(testCalendar)).get('scratch') === true
const markLeft = `the test calendar is marked scratch: remove its scratch field in the Firebase console (calendars/${TEST_CALENDAR_ID}) before the next check:lock, or its delete check deletes it`
if (await isMarked()) {
  results.push({ label: markLeft, ok: false })
} else {
  await expectWrite('the builder cannot delete a calendar that is not scratch', () => deleteDoc(testCalendar), 'denied')
  await expectWrite('the builder cannot mark a calendar that is not scratch as scratch', () => updateDoc(testCalendar, { scratch: true }), 'denied')
  if (await isMarked()) {
    try {
      await updateDoc(testCalendar, { scratch: deleteField() })
    } catch (error) {
      if (error.code !== 'permission-denied') throw error
    }
    if (await isMarked()) results.push({ label: markLeft, ok: false })
  }
}

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
for (const label of skipped) console.log(`SKIP  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
for (const id of leftCalendars) {
  console.log(`LEFT  calendars/${id} (a scratch calendar check:lock could not delete: delete it, with its days, from the Firebase console)`)
}
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
