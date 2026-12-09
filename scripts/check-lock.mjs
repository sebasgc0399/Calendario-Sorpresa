// Checks the date lock against the cloud Firestore with the test accounts.
// Run `npm run seed` first. Exits with 1 if any check fails.
// Its only writes go to the test calendar, on its first unlocked day: the
// recipient's "seen" mark (created once) and a text reaction that every run
// rewrites with the same text.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import {
  collection,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore'
import { TEST_CALENDAR_ID, TEST_LAST_SURPRISE_DAY, firebaseConfig, requireEnv } from './cloud.mjs'

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
const calendarPath = `calendars/${TEST_CALENDAR_ID}`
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

const opensRef = (day) => doc(db, calendarPath, 'opens', day.id)
const seenMark = () => ({ seenAt: serverTimestamp() })
const textReaction = (length) => ({ reaction: { text: 'a'.repeat(length), at: serverTimestamp() } })

await expectRead('without signing in, the calendar is denied', calendarPath, 'denied')

await signInWithEmailAndPassword(auth, requireEnv('TEST_RECIPIENT_EMAIL'), requireEnv('TEST_RECIPIENT_PASSWORD'))
const days = await getDocs(collection(db, calendarPath, 'days'))
const now = Date.now()
// Only the days that hold a surprise prove the lock: reading a missing surprise
// is denied to the recipient for another reason (it has no unlockAt).
const withSurprise = days.docs.filter((day) => day.data().number <= TEST_LAST_SURPRISE_DAY)
const openDays = withSurprise.filter((day) => day.data().unlockAt.toMillis() <= now)
const openDay = openDays[0]
const lockedDay = withSurprise.find((day) => day.data().unlockAt.toMillis() > now)
results.push({ label: `the recipient reads the grid (${days.size} days)`, ok: days.size > 0 })

if (openDay) {
  await expectRead(`the recipient opens day ${openDay.data().number}, already unlocked`, `${calendarPath}/surprises/${openDay.id}`, 'allowed')
}
if (lockedDay) {
  await expectRead(`the recipient cannot open day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'denied')
  await expectWrite(
    `the recipient cannot mark day ${lockedDay.data().number} seen before its date`,
    () => setDoc(opensRef(lockedDay), seenMark()),
    'denied',
  )
}
if (openDay) {
  const number = openDay.data().number
  // The mark is written once and never deleted, so only the first run can create it.
  if ((await getDoc(opensRef(openDay))).exists()) {
    skipped.push(`the recipient marks day ${number} seen: an earlier run already marked it`)
  } else {
    await expectWrite(`the recipient marks day ${number} seen`, () => setDoc(opensRef(openDay), seenMark()), 'allowed')
  }
  await expectWrite(
    `the recipient cannot react to day ${number} with a 99-character text`,
    () => updateDoc(opensRef(openDay), textReaction(99)),
    'denied',
  )
  await expectWrite(
    `the recipient cannot react to day ${number} with a 201-character text`,
    () => updateDoc(opensRef(openDay), textReaction(201)),
    'denied',
  )
  await expectWrite(
    `the recipient reacts to day ${number} with a 100-character text`,
    () => updateDoc(opensRef(openDay), textReaction(100)),
    'allowed',
  )
}

if (lockedDay || openDay) {
  await signOut(auth)
  await signInWithEmailAndPassword(auth, requireEnv('TEST_BUILDER_EMAIL'), requireEnv('TEST_BUILDER_PASSWORD'))
}
if (lockedDay) {
  await expectRead(`the builder opens day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'allowed')
}
if (openDay) {
  // The last unlocked day usually has no mark yet, so this tries a create.
  const builderDay = openDays.at(-1)
  await expectWrite(
    `the builder cannot mark day ${builderDay.data().number} seen`,
    () => setDoc(opensRef(builderDay), seenMark()),
    'denied',
  )
}

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
for (const label of skipped) console.log(`SKIP  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
