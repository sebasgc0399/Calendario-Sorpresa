// Loads two test Christmas calendars for the whole December 2026 into the cloud
// Firestore, one in each direction: the test builder builds TEST_CALENDAR_ID for
// the test recipient, and the test recipient builds TEST_SWAPPED_CALENDAR_ID for
// the test builder. It signs in as the builder of each calendar and goes through
// the security rules like the app does, so it needs no admin credentials.
// Running it again overwrites what it wrote: each test surprise is deleted and
// written again, because the rules keep a stored type and freeze a seen surprise.
// TEST_PHOTO_DAYS of TEST_CALENDAR_ID get a test photo in Storage.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import { Timestamp, deleteDoc, doc, getFirestore, serverTimestamp, setDoc } from 'firebase/firestore'
import { getStorage, ref as storageRef, uploadBytes } from 'firebase/storage'
import {
  TEST_CALENDAR_ID,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
  TEST_SWAPPED_CALENDAR_ID,
  firebaseConfig,
  requireEnv,
  storageBucket,
  testPhotoPath,
} from './cloud.mjs'

const YEAR = 2026
const MONTH = 11 // December, zero-based like Date.
const DAYS_IN_MONTH = new Date(YEAR, MONTH + 1, 0).getDate()
// Each day unlocks at local midnight of the machine that runs the seed, so the
// calendars store that machine's zone with them.
const TIME_ZONE = Intl.DateTimeFormat().resolvedOptions().timeZone
// A 64x64 PNG in the app's brand color (#B3123A).
const TEST_PHOTO = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAIAAAAlC+aJAAAAT0lEQVR42u3PQQkAAAgEsMtgHGtb0Ai+hcEKLFP9WgQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQELgtJZPDibSgqywAAAABJRU5ErkJggg==',
  'base64',
)

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
const storage = getStorage(app, storageBucket())

async function signInAs(account) {
  await signOut(auth)
  const { user } = await signInWithEmailAndPassword(
    auth,
    requireEnv(`${account}_EMAIL`),
    requireEnv(`${account}_PASSWORD`),
  )
  return user.uid
}

const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, MONTH, day))

// The rules refuse to change a stored type or a seen surprise, so a test surprise
// is deleted first and written again as a new one.
async function writeSurprise(ref, data) {
  await deleteDoc(ref)
  await setDoc(ref, data)
}

function testSurprise(day, photoDays) {
  const text = { unlockAt: unlockAt(day), title: `Sorpresa del día ${day}` }
  if (!photoDays.includes(day)) {
    return { ...text, type: 'message', body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.` }
  }
  return {
    ...text,
    type: 'photo',
    body: `Foto de prueba del día ${day}.`,
    media: { path: testPhotoPath(day), contentType: 'image/png' },
  }
}

// Writes the calendar, a day document for every day of the month, and a test
// surprise for each day in surpriseDays; the other days stay empty. The days in
// photoDays get a photo surprise, and its file goes to Storage after the
// surprise exists (storage.rules reads the surprise's type).
async function seedCalendar({ id, title, builderUid, recipientUid, surpriseDays, photoDays = [] }) {
  // The calendar goes first: the rules for days and surprises read it.
  await setDoc(doc(db, 'calendars', id), {
    occasion: 'christmas',
    title,
    targetDate: Timestamp.fromDate(new Date(YEAR, MONTH, 25)),
    timeZone: TIME_ZONE,
    builderUid,
    recipientUid,
    memberUids: [builderUid, recipientUid],
    createdAt: serverTimestamp(),
  })

  for (let day = 1; day <= DAYS_IN_MONTH; day++) {
    const dayId = String(day).padStart(2, '0')
    const writes = [setDoc(doc(db, 'calendars', id, 'days', dayId), { number: day, unlockAt: unlockAt(day) })]
    if (surpriseDays.includes(day)) {
      writes.push(writeSurprise(doc(db, 'calendars', id, 'surprises', dayId), testSurprise(day, photoDays)))
    }
    await Promise.all(writes)
  }
  for (const day of photoDays) {
    await uploadBytes(storageRef(storage, testPhotoPath(day)), TEST_PHOTO, { contentType: 'image/png' })
  }
  console.log(
    `Seeded calendars/${id}: ${DAYS_IN_MONTH} days, ${surpriseDays.length} surprises` +
      `${photoDays.length ? ` (photos on days ${photoDays.join(', ')})` : ''}, zone ${TIME_ZONE}.`,
  )
}

const recipientUid = await signInAs('TEST_RECIPIENT')
const builderUid = await signInAs('TEST_BUILDER')

// The create rule requires builderUid == auth.uid: write each calendar as its builder.
await seedCalendar({
  id: TEST_CALENDAR_ID,
  title: `Navidad ${YEAR} (prueba)`,
  builderUid,
  recipientUid,
  surpriseDays: Array.from({ length: TEST_LAST_SURPRISE_DAY }, (_, index) => index + 1),
  photoDays: TEST_PHOTO_DAYS,
})

await signInAs('TEST_RECIPIENT')
await seedCalendar({
  id: TEST_SWAPPED_CALENDAR_ID,
  title: `Navidad ${YEAR}, de vuelta (prueba)`,
  builderUid: recipientUid,
  recipientUid: builderUid,
  surpriseDays: [1, 4, 8, 15, 24],
})

await deleteApp(app)
