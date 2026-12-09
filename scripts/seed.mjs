// Pairs the two test accounts in TEST_COUPLE_ID and loads two test Christmas
// calendars for the whole December 2026 into the cloud Firestore, one in each
// direction: the test builder builds TEST_CALENDAR_ID for the test recipient,
// and the test recipient builds TEST_SWAPPED_CALENDAR_ID for the test builder.
// It signs in as each account and goes through the security rules like the app
// does, so it needs no admin credentials. Running it again overwrites what it
// wrote and leaves the couple as it is.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  arrayUnion,
  collection,
  doc,
  getDocs,
  getFirestore,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore'
import {
  CHRISTMAS_DAY,
  TEST_CALENDAR_ID,
  TEST_COUPLE_ID,
  TEST_INVITER_BIRTHDAY,
  TEST_LAST_SURPRISE_DAY,
  TEST_SWAPPED_CALENDAR_ID,
  firebaseConfig,
  requireEnv,
  signInAs,
} from './cloud.mjs'

const YEAR = 2026
const MONTH = 11 // December, zero-based like Date.
const DAYS_IN_MONTH = new Date(YEAR, MONTH + 1, 0).getDate()
// Each day unlocks at local midnight of the machine that runs the seed, so the
// calendars store that machine's zone with them.
const TIME_ZONE = Intl.DateTimeFormat().resolvedOptions().timeZone

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)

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

// Writes the calendar, a day document for every day of the month, and a test
// surprise for each day in surpriseDays; the other days stay empty.
async function seedCalendar({ id, title, builderUid, recipientUid, surpriseDays }) {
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
      writes.push(
        setDoc(doc(db, 'calendars', id, 'surprises', dayId), {
          unlockAt: unlockAt(day),
          type: 'message',
          title: `Sorpresa del día ${day}`,
          body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.`,
        }),
      )
    }
    await Promise.all(writes)
  }
  console.log(`Seeded calendars/${id}: ${DAYS_IN_MONTH} days, ${surpriseDays.length} surprises, zone ${TIME_ZONE}.`)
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
