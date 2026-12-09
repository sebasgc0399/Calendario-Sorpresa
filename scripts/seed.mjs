// Pairs the two test accounts in TEST_COUPLE_ID and loads two test Christmas
// calendars for the whole December 2026 into the cloud Firestore, one in each
// direction: the test builder builds TEST_CALENDAR_ID for the test recipient,
// and the test recipient builds TEST_SWAPPED_CALENDAR_ID for the test builder.
// It signs in as each account and goes through the security rules like the app
// does, so it needs no admin credentials. Running it again overwrites what it
// wrote and leaves the couple as it is, except that it settles the test
// accounts' open debts ("Ya me pagó"); each test surprise of a day still ahead
// is deleted and written again, because the rules keep a stored type and freeze
// a seen surprise. A day already past stays as it is: the rules let no day get a
// surprise after its midnight, nor move or delete it.
// TEST_PHOTO_DAYS of TEST_CALENDAR_ID get a test photo in Storage.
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

// A member who owes their partner can neither fill nor open a day (answer 45),
// and the X come from the server alone, so the test accounts may owe each other
// for test days left empty. Each open debt is settled the way the app does it:
// the creditor taps "Ya me pagó", which removes the debt and sets the debtor's
// X back to 0. X below the third stay as they are: no client can change them.
async function settleTestDebts(builderUid, recipientUid) {
  const coupleRef = doc(db, 'couples', TEST_COUPLE_ID)
  const debts = (await getDoc(coupleRef)).data()?.debts ?? {}
  const creditors = [
    { debtor: recipientUid, creditorAccount: 'TEST_BUILDER' },
    { debtor: builderUid, creditorAccount: 'TEST_RECIPIENT' },
  ]
  for (const { debtor, creditorAccount } of creditors) {
    if (!(debtor in debts)) continue
    await signInAs(auth, creditorAccount)
    await updateDoc(coupleRef, { [`debts.${debtor}`]: deleteField(), [`xCounts.${debtor}`]: 0 })
    console.log(`Settled the open debt of ${debtor === builderUid ? 'the test builder' : 'the test recipient'}.`)
  }
}

const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, MONTH, day))

// The rules refuse to change a stored type or a seen surprise, so a test surprise
// is deleted first and written again as a new one.
async function writeSurprise(ref, data) {
  await deleteDoc(ref)
  await setDoc(ref, data)
}

// Vouchers and a challenge of TEST_CALENDAR_ID, with the date each one ends:
// day 22's voucher lasts until the end of 2027 and day 23's challenge is due by
// December 30. check:lock finds them by their type.
const AFTER_2027 = Timestamp.fromDate(new Date(YEAR + 2, 0, 1))
const TEST_VOUCHERS = { 22: AFTER_2027 }
const TEST_CHALLENGES = { 23: unlockAt(31) }
// The vouchers check:lock redeems must be open and seen, while the rules give a
// day a surprise only before its midnight and a stored surprise cannot be
// written again once its day has passed. So these two live on days still ahead
// (30 and 31, outside the days check:lock reads the lock on) and open early, on
// December 1: day 30's expired on December 2, day 31's lasts until the end of
// 2027. Each run writes them again, unredeemed, until those days come.
const EARLY_OPENING = unlockAt(1)
const TEST_OPEN_VOUCHERS = { 30: unlockAt(2), 31: AFTER_2027 }
const TEST_OPEN_VOUCHER_DAYS = Object.keys(TEST_OPEN_VOUCHERS).map(Number)

function testSurprise(day, photoDays, withDeadlines) {
  const text = { unlockAt: unlockAt(day), title: `Sorpresa del día ${day}` }
  if (withDeadlines && TEST_OPEN_VOUCHERS[day]) {
    return {
      ...text,
      unlockAt: EARLY_OPENING,
      type: 'voucher',
      body: `Vale de prueba del día ${day}, abierto desde el día 1.`,
      expiresAt: TEST_OPEN_VOUCHERS[day],
    }
  }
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

  // The rules freeze a stored day (its unlockAt is the deadline the midnight job
  // judges), keep the server's emptyAt, and refuse a day already past a new
  // surprise ("ese día queda vacío para siempre", answer 29). So only a missing
  // day is written, at its own midnight; a day already past keeps the surprise
  // it got on an earlier run, if any. The calendar's targetDate and timeZone are
  // frozen too: run the seed from a machine in the zone of its first run.
  const now = Date.now()
  const storedDays = new Map(
    (await getDocs(collection(db, 'calendars', id, 'days'))).docs.map((stored) => [stored.id, stored.data()]),
  )
  const keptPast = []
  const emptyPast = []
  for (let day = 1; day <= DAYS_IN_MONTH; day++) {
    const dayId = String(day).padStart(2, '0')
    const stored = storedDays.get(dayId)
    const past = [stored?.unlockAt, unlockAt(day)].some((at) => at && at.toMillis() <= now)
    // The day goes first: a surprise can be created only on a stored day still ahead.
    if (!stored) {
      await setDoc(doc(db, 'calendars', id, 'days', dayId), { number: day, unlockAt: unlockAt(day) })
    }
    if (!surpriseDays.includes(day)) continue
    const surprise = doc(db, 'calendars', id, 'surprises', dayId)
    if (!past) {
      await writeSurprise(surprise, testSurprise(day, photoDays, withDeadlines))
    } else if ((await getDoc(surprise)).exists()) {
      keptPast.push(day)
    } else {
      emptyPast.push(day)
    }
  }
  // storage.rules never overwrites a surprise file, and the test photo never
  // changes: upload it only when it is missing. A past day left without its
  // surprise gets no photo either: storage.rules reads the surprise's type.
  for (const day of photoDays.filter((photoDay) => !emptyPast.includes(photoDay))) {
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
      `${photoDays.length ? ` (photos on days ${photoDays.join(', ')})` : ''}, zone ${TIME_ZONE}.` +
      `${keptPast.length ? ` Days already past keep their surprise as it was: ${keptPast.join(', ')}.` : ''}` +
      `${emptyPast.length ? ` Days already past without a surprise stay empty: ${emptyPast.join(', ')}.` : ''}`,
  )
}

const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
const builderUid = await signInAs(auth, 'TEST_BUILDER')
await pairTestAccounts(builderUid, recipientUid)
await settleTestDebts(builderUid, recipientUid)

// The create rule requires builderUid == auth.uid and a complete couple of the
// builder and the recipient: write each calendar as its builder, after pairing.
await signInAs(auth, 'TEST_BUILDER')
await seedCalendar({
  id: TEST_CALENDAR_ID,
  title: `Navidad ${YEAR} (prueba)`,
  builderUid,
  recipientUid,
  surpriseDays: [...Array.from({ length: TEST_LAST_SURPRISE_DAY }, (_, index) => index + 1), ...TEST_OPEN_VOUCHER_DAYS],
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
