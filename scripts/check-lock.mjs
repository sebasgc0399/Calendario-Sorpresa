// Checks the date lock against the cloud Firestore with the test accounts.
// Run `npm run seed` first. Exits with 1 if any check fails.
// Its writes stay on the test calendar: each run marks one more unlocked day
// seen (until every unlocked day has a mark), rewrites the reaction of the
// first unlocked day and always ends it with the same 200-character text, and
// rewrites the type of the first surprise with the type it already has. The
// Storage section at the end only reads.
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
import { getBytes, getDownloadURL, getStorage, ref as storageRef } from 'firebase/storage'
import { TEST_PHOTO_DAYS, storageBucket, testPhotoPath } from './cloud.mjs'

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

if (lockedDay || openDay) {
  await signOut(auth)
  await signInWithEmailAndPassword(auth, requireEnv('TEST_BUILDER_EMAIL'), requireEnv('TEST_BUILDER_PASSWORD'))
}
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
const typedDay = withSurprise[0]
if (typedDay) {
  // "Lo que sale es ley": the stored type can be written again, never changed.
  const number = typedDay.data().number
  const stored = (await getDoc(surpriseRef(typedDay))).data()?.type
  const other = stored === 'photo' ? 'video' : 'photo'
  await expectWrite(`the builder rewrites day ${number} with its own type (${stored})`, () => updateDoc(surpriseRef(typedDay), { type: stored }), 'allowed')
  await expectWrite(`the builder cannot change the type of day ${number} to ${other}`, () => updateDoc(surpriseRef(typedDay), { type: other }), 'denied')
}

// Storage: a day's files follow the same lock (storage.rules). The seed puts a
// test photo behind TEST_PHOTO_DAYS; this section only reads.
const storage = getStorage(app, storageBucket())

async function expectDownload(label, download, expected) {
  try {
    await download()
    results.push({ label, ok: expected === 'allowed' })
  } catch (error) {
    const denied = error.code === 'storage/unauthorized'
    results.push({ label: denied ? label : `${label} (${error.code})`, ok: denied && expected === 'denied' })
  }
}

async function signInAs(account) {
  await signOut(auth)
  await signInWithEmailAndPassword(auth, requireEnv(`${account}_EMAIL`), requireEnv(`${account}_PASSWORD`))
}

await signInAs('TEST_RECIPIENT')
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
  await signInAs('TEST_BUILDER')
  await expectDownload(`the builder downloads the photo of day ${number} before its date`, () => getBytes(lockedPhoto.photo), 'allowed')
} else {
  skipped.push('the Storage lock before a date: no test photo day is still locked')
}

for (const { label, ok } of results) console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}`)
for (const label of skipped) console.log(`SKIP  ${label}`)
if (!openDay || !lockedDay) console.log('SKIP  the seeded dates leave no open or no locked day to compare')
await deleteApp(app)
process.exitCode = results.every(({ ok }) => ok) ? 0 : 1
