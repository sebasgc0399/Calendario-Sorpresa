// Seeds the local emulators with two test users and a Christmas calendar.
import { initializeApp } from 'firebase-admin/app'
import { getAuth } from 'firebase-admin/auth'
import { Timestamp, getFirestore } from 'firebase-admin/firestore'

// It can only reach the emulators: the emulator hosts are always set (here or
// by `firebase emulators:exec`) before the SDK is initialized, and the project
// ID is a demo-* one, which Firebase never maps to a real project.
process.env.FIRESTORE_EMULATOR_HOST ??= '127.0.0.1:8080'
process.env.FIREBASE_AUTH_EMULATOR_HOST ??= '127.0.0.1:9099'

const PROJECT_ID = 'demo-calendario-sorpresas'
const PASSWORD = 'sorpresa123'
const YEAR = 2026
const DAYS = 24

const builder = { uid: 'builder', email: 'arma@sorpresas.test', displayName: 'Quien arma' }
const recipient = { uid: 'recipient', email: 'abre@sorpresas.test', displayName: 'Quien abre' }

initializeApp({ projectId: PROJECT_ID })
const auth = getAuth()
const db = getFirestore()

async function upsertUser(user) {
  try {
    await auth.createUser({ ...user, password: PASSWORD })
  } catch (error) {
    if (error.code !== 'auth/uid-already-exists') throw error
    await auth.updateUser(user.uid, { email: user.email, displayName: user.displayName, password: PASSWORD })
  }
}

await upsertUser(builder)
await upsertUser(recipient)

// Each day unlocks at local midnight of the machine that runs the seed.
const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, 11, day))

const calendarRef = db.doc(`calendars/christmas-${YEAR}`)
const batch = db.batch()
batch.set(calendarRef, {
  occasion: 'christmas',
  title: `Navidad ${YEAR}`,
  targetDate: Timestamp.fromDate(new Date(YEAR, 11, 25)),
  builderUid: builder.uid,
  recipientUid: recipient.uid,
  memberUids: [builder.uid, recipient.uid],
  createdAt: Timestamp.now(),
})
for (let day = 1; day <= DAYS; day++) {
  const dayId = String(day).padStart(2, '0')
  batch.set(calendarRef.collection('days').doc(dayId), { number: day, unlockAt: unlockAt(day) })
  batch.set(calendarRef.collection('surprises').doc(dayId), {
    unlockAt: unlockAt(day),
    type: 'message',
    title: `Sorpresa del día ${day}`,
    body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.`,
  })
}
await batch.commit()

console.log(`Seeded ${calendarRef.path} with ${DAYS} days.`)
console.log(`Users (password "${PASSWORD}"): ${builder.email} builds, ${recipient.email} opens.`)
