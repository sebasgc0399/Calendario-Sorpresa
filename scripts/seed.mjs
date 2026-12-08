// Loads a 24-day test Christmas calendar into the cloud Firestore.
// It signs in as the test builder and goes through the security rules like the
// app does, so it needs no admin credentials. Running it again overwrites it.
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import { Timestamp, doc, getFirestore, serverTimestamp, setDoc } from 'firebase/firestore'
import { TEST_CALENDAR_ID, firebaseConfig, requireEnv } from './cloud.mjs'

const YEAR = 2026
const DAYS = 24

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)

const recipient = await signInWithEmailAndPassword(
  auth,
  requireEnv('TEST_RECIPIENT_EMAIL'),
  requireEnv('TEST_RECIPIENT_PASSWORD'),
)
await signOut(auth)
const builder = await signInWithEmailAndPassword(auth, requireEnv('TEST_BUILDER_EMAIL'), requireEnv('TEST_BUILDER_PASSWORD'))
const builderUid = builder.user.uid
const recipientUid = recipient.user.uid

// Each day unlocks at local midnight of the machine that runs the seed.
const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, 11, day))

// The calendar goes first: the rules for days and surprises read it.
await setDoc(doc(db, 'calendars', TEST_CALENDAR_ID), {
  occasion: 'christmas',
  title: `Navidad ${YEAR} (prueba)`,
  targetDate: Timestamp.fromDate(new Date(YEAR, 11, 25)),
  builderUid,
  recipientUid,
  memberUids: [builderUid, recipientUid],
  createdAt: serverTimestamp(),
})

for (let day = 1; day <= DAYS; day++) {
  const dayId = String(day).padStart(2, '0')
  await Promise.all([
    setDoc(doc(db, 'calendars', TEST_CALENDAR_ID, 'days', dayId), { number: day, unlockAt: unlockAt(day) }),
    setDoc(doc(db, 'calendars', TEST_CALENDAR_ID, 'surprises', dayId), {
      unlockAt: unlockAt(day),
      type: 'message',
      title: `Sorpresa del día ${day}`,
      body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.`,
    }),
  ])
}

console.log(`Seeded calendars/${TEST_CALENDAR_ID} with ${DAYS} days.`)
await deleteApp(app)
