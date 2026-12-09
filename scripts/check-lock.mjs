// Checks the security rules against the cloud Firestore with the test accounts:
// the date lock, the "seen" mark, the day's conversation, the surprise type,
// pairing, that a builder can create a calendar only for their partner, and that
// only its owner reads and writes users/{uid}. Run `npm run seed` first. Exits
// with 1 if any check fails.
// The lock, mark, conversation and type writes stay on the test calendar: each
// run marks one more unlocked day seen (until every unlocked day has a mark),
// adds a few messages to today's conversation (messages are never deleted),
// rewrites the type of a surprise not yet seen with the type it already has, and
// ends a test photo day's photo list as the seed wrote it. The pairing and
// creation checks write a few documents and delete them at the end. The push ID
// checks write back the IDs they read from the recipient's users/{uid}. The
// Storage section at the end reads the test photos the seed put in Storage, which
// follow the same lock, and adds and deletes one spare file.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  addDoc,
  arrayUnion,
  collection,
  deleteDoc,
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
import { deleteObject, getBytes, getDownloadURL, getStorage, ref as storageRef, uploadBytes } from 'firebase/storage'
import {
  TEST_CALENDAR_ID,
  TEST_COUPLE_ID,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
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
const messagesOf = (day) => collection(db, calendarPath, 'opens', day.id, 'messages')
const hasMark = async (day) => (await getDoc(opensRef(day))).exists()
const seenMark = () => ({ seenAt: serverTimestamp() })
// The reaction the recipient used to write on opens/{dayId}, before the conversation.
const textReaction = (text) => ({ reaction: { text, at: serverTimestamp() } })
const message = (authorUid, text) => ({ authorUid, text, sentAt: serverTimestamp() })
// A day's conversation stays open for 24 hours from its unlockAt.
const DAY_MS = 24 * 60 * 60 * 1000

// The rules' size() counts "characters" without naming the unit. 1000 x U+00F1
// (ñ) is 1000 code points and 1000 UTF-16 units but 2000 UTF-8 bytes: the app
// allows it as a message, so the rules must too.
const ENYE_TEXT = 'ñ'.repeat(1000)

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
// folder of its own calendar, none twice. Only on a photo day not seen yet (the
// freeze would deny any change); the last write puts back the seed's test photo.
let photoDay
for (const day of withSurprise.filter((found) => TEST_PHOTO_DAYS.includes(found.data().number))) {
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
  await setPhotos('puts back the test photo of', [testPhotoPath(number)], 'allowed')
} else {
  skipped.push('the photo list: every test photo day already has a seen mark')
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
  }
}

// Deadlines: a voucher's expiresAt and a challenge's dueAt, each a timestamp
// after the day's unlockAt, each only on its own type. The seed writes vouchers
// (one already expired) and a challenge; they are found by their type. Each
// allowed change writes back the value it found.
const surprisesNow = (await getDocs(collection(db, calendarPath, 'surprises'))).docs
const marks = new Map(await Promise.all(surprisesNow.map(async (found) => [found.id, await hasMark(found)])))
const ofType = (type) => surprisesNow.filter((found) => found.data().type === type)
const unseenVoucher = ofType('voucher').find((found) => !marks.get(found.id))
const unseenChallenge = ofType('challenge').find((found) => !marks.get(found.id))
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
else skipped.push('the expiry of a voucher: no test voucher without a seen mark')
if (unseenChallenge) await checkDeadline(unseenChallenge, 'dueAt')
else skipped.push('the deadline of a challenge: no test challenge without a seen mark')
if (typedDay && (await getDoc(surpriseRef(typedDay))).data()?.type === 'message') {
  const later = Timestamp.fromMillis(typedDay.data().unlockAt.toMillis() + 30 * DAY_MS)
  await expectWrite(`the builder cannot give message day ${typedDay.data().number} an expiry`, () => updateDoc(surpriseRef(typedDay), { expiresAt: later }), 'denied')
  await expectWrite(`the builder cannot give message day ${typedDay.data().number} a deadline`, () => updateDoc(surpriseRef(typedDay), { dueAt: later }), 'denied')
}

// Redeeming: never after the voucher expired. Both kinds need the seen mark,
// which the recipient writes here when it is missing (they are unlocked).
const openVouchers = ofType('voucher').filter((found) => found.data().unlockAt.toMillis() <= now)
const expiredVoucher = openVouchers.find((found) => found.data().expiresAt?.toMillis() <= now && !found.data().redeemedAt)
const validVoucher = openVouchers.find((found) => found.data().expiresAt?.toMillis() > now)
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
} else {
  skipped.push('redeeming an expired voucher: no open test voucher has expired')
}
if (validVoucher && !validVoucher.data().redeemedAt) {
  await expectWrite(`the builder redeems voucher ${dayLabel(validVoucher)}, not expired`, redeem(validVoucher), 'allowed')
} else if (validVoucher) {
  // Redeemed on an earlier run; `npm run seed` writes it again unredeemed.
  await expectWrite(`the builder cannot redeem voucher ${dayLabel(validVoucher)} twice`, redeem(validVoucher), 'denied')
  skipped.push(`redeeming a voucher not expired: ${dayLabel(validVoucher)} was redeemed on an earlier run`)
} else {
  skipped.push('redeeming a voucher not expired: no open test voucher')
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

// Storage: a day's files follow the same lock (storage.rules). The seed puts a
// test photo behind TEST_PHOTO_DAYS; this section reads them, and the builder
// adds and deletes one spare file.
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

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
for (const label of skipped) console.log(`SKIP  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
