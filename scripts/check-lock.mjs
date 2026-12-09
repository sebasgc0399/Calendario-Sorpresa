// Checks the security rules against the cloud Firestore with the test accounts:
// the date lock, pairing, and that a builder can create a calendar only for
// their partner. Run `npm run seed` first. Exits with 1 if any check fails.
// The pairing and creation checks write a few documents and delete them at the end.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore'
import {
  TEST_CALENDAR_ID,
  TEST_COUPLE_ID,
  TEST_LAST_SURPRISE_DAY,
  firebaseConfig,
  signInAs,
} from './cloud.mjs'

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
const calendarPath = `calendars/${TEST_CALENDAR_ID}`
const couplePath = `couples/${TEST_COUPLE_ID}`
const results = []

async function expectAccess(label, action, expected) {
  try {
    await action()
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    if (error.code !== 'permission-denied') throw error
    results.push({ label, ok: expected === 'denied' })
  }
}

const expectRead = (label, path, expected) => expectAccess(label, () => getDoc(doc(db, path)), expected)

// Cleanup only: a document a check should not have created may be left behind.
async function deleteIfAllowed(ref) {
  try {
    await deleteDoc(ref)
  } catch (error) {
    if (error.code !== 'permission-denied' && error.code !== 'not-found') throw error
  }
}

// The lock.
await expectRead('without signing in, the calendar is denied', calendarPath, 'denied')
await expectRead('without signing in, the test couple is denied', couplePath, 'denied')

const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
const days = await getDocs(collection(db, calendarPath, 'days'))
const now = Date.now()
// Only the days that hold a surprise prove the lock: reading a missing surprise
// is denied to the recipient for another reason (it has no unlockAt).
const withSurprise = days.docs.filter((day) => day.data().number <= TEST_LAST_SURPRISE_DAY)
const openDay = withSurprise.find((day) => day.data().unlockAt.toMillis() <= now)
const lockedDay = withSurprise.find((day) => day.data().unlockAt.toMillis() > now)
results.push({ label: `the recipient reads the grid (${days.size} days)`, ok: days.size > 0 })

if (openDay) {
  await expectRead(`the recipient opens day ${openDay.data().number}, already unlocked`, `${calendarPath}/surprises/${openDay.id}`, 'allowed')
}
if (lockedDay) {
  await expectRead(`the recipient cannot open day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'denied')
}

// Pairing, as the test recipient: they joined the test couple in the seed.
await expectRead('the recipient reads their couple', couplePath, 'allowed')
await expectAccess(
  'the recipient cannot add a third member to their couple',
  () => updateDoc(doc(db, couplePath), { memberUids: arrayUnion('someone-else') }),
  'denied',
)

const builderUid = await signInAs(auth, 'TEST_BUILDER')
if (lockedDay) {
  await expectRead(`the builder opens day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'allowed')
}

// Pairing, as the test builder: an invitation to an address nobody has.
const pending = doc(collection(db, 'couples'))
const forged = doc(collection(db, 'couples'))
await expectAccess(
  'the builder invites an email',
  () => setDoc(pending, {
    memberUids: [builderUid],
    createdBy: builderUid,
    inviterEmail: auth.currentUser.email,
    invitedEmail: 'nadie@example.com',
    createdAt: serverTimestamp(),
  }),
  'allowed',
)
await expectAccess(
  'the builder cannot invite in the name of another email',
  () => setDoc(forged, {
    memberUids: [builderUid],
    createdBy: builderUid,
    inviterEmail: 'otra@example.com',
    invitedEmail: 'nadie@example.com',
  }),
  'denied',
)

await signInAs(auth, 'TEST_RECIPIENT')
await expectAccess('the recipient cannot read an invitation to another email', () => getDoc(pending), 'denied')
await expectAccess(
  'the recipient cannot join an invitation to another email',
  () => updateDoc(pending, { memberUids: arrayUnion(recipientUid) }),
  'denied',
)

// Creation, as the test recipient, who builds calendars for the test builder.
const created = []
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
  await expectAccess(label, () => setDoc(ref, data), expected)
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

for (const ref of created) await deleteIfAllowed(ref)
await signInAs(auth, 'TEST_BUILDER')
await deleteIfAllowed(pending)
await deleteIfAllowed(forged)

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
