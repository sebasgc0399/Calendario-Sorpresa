// Pairs the two test accounts in TEST_COUPLE_ID and loads two test Christmas
// calendars for the whole December 2026 into the cloud Firestore, one in each
// direction: the test builder builds TEST_CALENDAR_ID for the test recipient,
// and the test recipient builds TEST_SWAPPED_CALENDAR_ID for the test builder.
// It signs in as each account and goes through the security rules like the app
// does, so it needs no admin credentials. Running it again overwrites what it
// wrote and leaves the couple as it is; each test surprise is deleted and
// written again, because the rules keep a stored type and freeze a seen surprise.
// TEST_PHOTO_DAYS of TEST_CALENDAR_ID get a test photo in Storage.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDocs,
  getFirestore,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore'
import { getMetadata, getStorage, ref as storageRef, uploadBytes } from 'firebase/storage'
import {
  CHRISTMAS_DAY,
  TEST_CALENDAR_ID,
  TEST_COUPLE_ID,
  TEST_INVITER_BIRTHDAY,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
  TEST_SWAPPED_CALENDAR_ID,
  firebaseConfig,
  requireEnv,
  signInAs,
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

// Pairs the test accounts the way the app does: the test builder, signed in,
// invites the test recipient's email, and the test recipient joins. A couple
// that is already complete stays as it is.
async function pairTestAccounts(builderUid, recipientUid) {
  const coupleRef = doc(db, 'couples', TEST_COUPLE_ID)
  const builderCouples = await getDocs(
    query(collection(db, 'couples'), where('memberUids', 'array-contains', builderUid)),
  )
  const couple = builderCouples.docs.find((found) => found.id === TEST_COUPLE_ID)
  if (!couple) {
    await setDoc(coupleRef, {
      memberUids: [builderUid],
      createdBy: builderUid,
      inviterEmail: auth.currentUser.email,
      invitedEmail: requireEnv('TEST_RECIPIENT_EMAIL').toLowerCase(),
      inviterBirthday: TEST_INVITER_BIRTHDAY,
      createdAt: serverTimestamp(),
    })
  }
  if (!couple?.data().memberUids.includes(recipientUid)) {
    await signInAs(auth, 'TEST_RECIPIENT')
    await updateDoc(coupleRef, { memberUids: arrayUnion(recipientUid) })
  }
  console.log(`Paired the test accounts in couples/${TEST_COUPLE_ID}.`)
}

const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, MONTH, day))

// The rules refuse to change a stored type or a seen surprise, so a test surprise
// is deleted first and written again as a new one.
async function writeSurprise(ref, data) {
  await deleteDoc(ref)
  await setDoc(ref, data)
}

// Vouchers and a challenge of TEST_CALENDAR_ID, with the date each one ends:
// day 2's voucher expired on December 2, day 3's and day 22's last until the end
// of 2027, and day 23's challenge is due by December 30. check:lock finds them
// by their type.
const AFTER_2027 = Timestamp.fromDate(new Date(YEAR + 2, 0, 1))
const TEST_VOUCHERS = { 2: unlockAt(3), 3: AFTER_2027, 22: AFTER_2027 }
const TEST_CHALLENGES = { 23: unlockAt(31) }

function testSurprise(day, photoDays, withDeadlines) {
  const text = { unlockAt: unlockAt(day), title: `Sorpresa del día ${day}` }
  if (withDeadlines && TEST_VOUCHERS[day]) {
    return { ...text, type: 'voucher', body: `Vale de prueba del día ${day}.`, expiresAt: TEST_VOUCHERS[day] }
  }
  if (withDeadlines && TEST_CHALLENGES[day]) {
    return { ...text, type: 'challenge', body: `Reto de prueba del día ${day}.`, dueAt: TEST_CHALLENGES[day] }
  }
  if (!photoDays.includes(day)) {
    return { ...text, type: 'message', body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.` }
  }
  return {
    ...text,
    type: 'photo',
    body: `Foto de prueba del día ${day}.`,
    // A photo surprise lists up to 15 photos; the test one holds a single photo.
    photos: [testPhotoPath(day)],
  }
}

// Writes the calendar, a day document for every day of the month, and a test
// surprise for each day in surpriseDays; the other days stay empty. The days in
// photoDays get a photo surprise, and its file goes to Storage after the
// surprise exists (storage.rules reads the surprise's type). withDeadlines adds
// the test vouchers and challenge.
async function seedCalendar({ id, title, builderUid, recipientUid, surpriseDays, photoDays = [], withDeadlines = false }) {
  // The calendar goes first: the rules for days and surprises read it.
  await setDoc(doc(db, 'calendars', id), {
    occasion: 'christmas',
    title,
    targetDate: Timestamp.fromDate(new Date(YEAR, MONTH, CHRISTMAS_DAY)),
    timeZone: TIME_ZONE,
    builderUid,
    recipientUid,
    memberUids: [builderUid, recipientUid],
    coupleId: TEST_COUPLE_ID,
    createdAt: serverTimestamp(),
  })

  for (let day = 1; day <= DAYS_IN_MONTH; day++) {
    const dayId = String(day).padStart(2, '0')
    const writes = [setDoc(doc(db, 'calendars', id, 'days', dayId), { number: day, unlockAt: unlockAt(day) })]
    if (surpriseDays.includes(day)) {
      writes.push(writeSurprise(doc(db, 'calendars', id, 'surprises', dayId), testSurprise(day, photoDays, withDeadlines)))
    }
    await Promise.all(writes)
  }
  // storage.rules never overwrites a surprise file, and the test photo never
  // changes: upload it only when it is missing.
  for (const day of photoDays) {
    const photo = storageRef(storage, testPhotoPath(day))
    const exists = await getMetadata(photo).then(
      () => true,
      (error) => {
        if (error.code === 'storage/object-not-found') return false
        throw error
      },
    )
    if (!exists) await uploadBytes(photo, TEST_PHOTO, { contentType: 'image/png' })
  }
  console.log(
    `Seeded calendars/${id}: ${DAYS_IN_MONTH} days, ${surpriseDays.length} surprises` +
      `${photoDays.length ? ` (photos on days ${photoDays.join(', ')})` : ''}, zone ${TIME_ZONE}.`,
  )
}

const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
const builderUid = await signInAs(auth, 'TEST_BUILDER')
await pairTestAccounts(builderUid, recipientUid)

// The create rule requires builderUid == auth.uid and a complete couple of the
// builder and the recipient: write each calendar as its builder, after pairing.
await signInAs(auth, 'TEST_BUILDER')
await seedCalendar({
  id: TEST_CALENDAR_ID,
  title: `Navidad ${YEAR} (prueba)`,
  builderUid,
  recipientUid,
  surpriseDays: Array.from({ length: TEST_LAST_SURPRISE_DAY }, (_, index) => index + 1),
  photoDays: TEST_PHOTO_DAYS,
  withDeadlines: true,
})

await signInAs(auth, 'TEST_RECIPIENT')
await seedCalendar({
  id: TEST_SWAPPED_CALENDAR_ID,
  title: `Navidad ${YEAR}, de vuelta (prueba)`,
  builderUid: recipientUid,
  recipientUid: builderUid,
  surpriseDays: [1, 4, 8, 15, 24],
})

await deleteApp(app)
