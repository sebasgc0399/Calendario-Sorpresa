// Checks the date lock against the cloud Firestore with the test accounts.
// Run `npm run seed` first. Exits with 1 if any check fails.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import { collection, doc, getDoc, getDocs, getFirestore } from 'firebase/firestore'
import { TEST_CALENDAR_ID, TEST_LAST_SURPRISE_DAY, firebaseConfig, requireEnv } from './cloud.mjs'

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
const calendarPath = `calendars/${TEST_CALENDAR_ID}`
const results = []

async function expectRead(label, path, expected) {
  try {
    await getDoc(doc(db, path))
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    if (error.code !== 'permission-denied') throw error
    results.push({ label, ok: expected === 'denied' })
  }
}

await expectRead('without signing in, the calendar is denied', calendarPath, 'denied')

await signInWithEmailAndPassword(auth, requireEnv('TEST_RECIPIENT_EMAIL'), requireEnv('TEST_RECIPIENT_PASSWORD'))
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
  await signOut(auth)
  await signInWithEmailAndPassword(auth, requireEnv('TEST_BUILDER_EMAIL'), requireEnv('TEST_BUILDER_PASSWORD'))
  await expectRead(`the builder opens day ${lockedDay.data().number} before its date`, `${calendarPath}/surprises/${lockedDay.id}`, 'allowed')
}

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
