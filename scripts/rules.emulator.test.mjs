// The couple's named dates (couples/{id}.anniversaryNames) against the local
// emulators, never the cloud: the cloud holds the couple's real data. Run
// `npm run test:rules` (it starts the Auth and Firestore emulators for a demo-
// project, which never reaches Firebase, and runs this file inside them).
// Each test writes its own one-member couple, so the tests share no state.
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { deleteApp, initializeApp } from 'firebase/app'
import { connectAuthEmulator, createUserWithEmailAndPassword, getAuth } from 'firebase/auth'
import {
  connectFirestoreEmulator,
  doc,
  getFirestore,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore'

const PROJECT = process.env.GCLOUD_PROJECT ?? 'demo-calendario-sorpresas'
if (!PROJECT.startsWith('demo-')) throw new Error(`Refusing to run against ${PROJECT}: only a demo- project.`)
const FIRESTORE = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8085').split(':')
const AUTH = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '127.0.0.1:9099'

const apps = []

async function signedInClient(name) {
  const app = initializeApp({ apiKey: 'demo-key', projectId: PROJECT }, name)
  apps.push(app)
  const auth = getAuth(app)
  connectAuthEmulator(auth, `http://${AUTH}`, { disableWarnings: true })
  const db = getFirestore(app)
  connectFirestoreEmulator(db, FIRESTORE[0], Number(FIRESTORE[1]))
  const email = `${name}-${Date.now()}@example.com`
  const { user } = await createUserWithEmailAndPassword(auth, email, 'demo-password')
  return { db, uid: user.uid, email }
}

let member
let outsider
let couples = 0

before(async () => {
  member = await signedInClient('member')
  outsider = await signedInClient('outsider')
})

after(async () => {
  await Promise.all(apps.map((app) => deleteApp(app)))
})

// A one-member couple of `member`, made the way the app makes it, then given
// `settings` through the settings rule.
async function coupleWith(settings) {
  const ref = doc(member.db, 'couples', `names-${Date.now()}-${couples++}`)
  await setDoc(ref, {
    memberUids: [member.uid],
    createdBy: member.uid,
    createdAt: serverTimestamp(),
    memberEmails: { [member.uid]: member.email },
  })
  if (settings) await updateDoc(ref, settings)
  return ref
}

async function allowed(write) {
  await assert.doesNotReject(write)
}

async function denied(write) {
  await assert.rejects(write, (error) => error.code === 'permission-denied')
}

const MET = '--03-15'
const WED = '--11-02'

test('a member stores the dates with a name for one of them', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { anniversaries: [MET, WED], anniversaryNames: { [MET]: 'El día que nos conocimos' } }))
})

test('a member renames a date without touching the dates', async () => {
  const ref = await coupleWith({ anniversaries: [MET], anniversaryNames: { [MET]: 'Nos conocimos' } })
  await allowed(updateDoc(ref, { anniversaryNames: { [MET]: 'El día que nos conocimos' } }))
})

test('a member clears every name', async () => {
  const ref = await coupleWith({ anniversaries: [MET], anniversaryNames: { [MET]: 'Nos conocimos' } })
  await allowed(updateDoc(ref, { anniversaryNames: {} }))
})

test('a name of 30 characters is stored, accents counted as one', async () => {
  const ref = await coupleWith({ anniversaries: [MET] })
  await allowed(updateDoc(ref, { anniversaryNames: { [MET]: 'á'.repeat(30) } }))
})

test('a name with a non-breaking space between words is stored', async () => {
  const ref = await coupleWith({ anniversaries: [MET] })
  await allowed(updateDoc(ref, { anniversaryNames: { [MET]: 'Nuestra boda' } }))
})

test('removing a named date removes its name in the same write', async () => {
  const ref = await coupleWith({ anniversaries: [MET, WED], anniversaryNames: { [MET]: 'Nos conocimos', [WED]: 'Boda' } })
  await allowed(updateDoc(ref, { anniversaries: [WED], anniversaryNames: { [WED]: 'Boda' } }))
})

test('a name for a date the couple does not have is refused', async () => {
  const ref = await coupleWith({ anniversaries: [MET] })
  await denied(updateDoc(ref, { anniversaryNames: { [WED]: 'Boda' } }))
})

test('removing a named date and keeping its name is refused (a 1.0.1 phone)', async () => {
  const ref = await coupleWith({ anniversaries: [MET, WED], anniversaryNames: { [MET]: 'Nos conocimos' } })
  await denied(updateDoc(ref, { anniversaries: [WED] }))
})

for (const [label, name] of [
  ['a name of 31 characters', 'a'.repeat(31)],
  ['an empty name', ''],
  ['a name of spaces only', '   '],
  ['a name with a line break', 'Nos\nconocimos'],
  ['a name with two line breaks', 'a\nb\nc'],
  ['a name with a carriage return', 'Nos\rconocimos'],
  ['a name with a Unicode line separator', 'Nos conocimos'],
  ['a name with a next-line character', 'Nos\u0085conocimos'],
  ['a name with a vertical tab', 'Nos\u000Bconocimos'],
  ['a name of non-breaking spaces only', '   '],
  ['a name that is not a string', 7],
]) {
  test(`${label} is refused`, async () => {
    const ref = await coupleWith({ anniversaries: [MET] })
    await denied(updateDoc(ref, { anniversaryNames: { [MET]: name } }))
  })
}

test('names that are not a map are refused', async () => {
  const ref = await coupleWith({ anniversaries: [MET] })
  await denied(updateDoc(ref, { anniversaryNames: ['Nos conocimos'] }))
})

test('someone outside the couple cannot name its dates', async () => {
  const ref = await coupleWith({ anniversaries: [MET] })
  await denied(updateDoc(doc(outsider.db, ref.path), { anniversaryNames: { [MET]: 'Nos conocimos' } }))
})

// The dates alone behave as before the names (U2.6).
test('a member still stores and clears the dates alone', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { anniversaries: [MET, WED] }))
  await allowed(updateDoc(ref, { anniversaries: [] }))
})

test('the dates with an empty name map are stored, also on a couple that never had names', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { anniversaries: [MET], anniversaryNames: {} }))
})

// Personal days (couples/{id}.personalDays { uid: [id] }): each member marks the
// general days they celebrate as their own, and writes only their own entry.
const PERSONAL = ['womens-day', 'mens-day-co', 'mens-day-mx', 'engineers-day-co', 'engineers-day-mx', 'mothers-day-co', 'mothers-day-mx']

test('a member marks their own personal days, changes them and clears them', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { personalDays: { [member.uid]: ['womens-day', 'mothers-day-co'] } }))
  await allowed(updateDoc(ref, { personalDays: { [member.uid]: ['engineers-day-mx'] } }))
  await allowed(updateDoc(ref, { personalDays: { [member.uid]: [] } }))
  await allowed(updateDoc(ref, { personalDays: {} }))
})

test('a member marks every personal day there is', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { personalDays: { [member.uid]: PERSONAL } }))
})

for (const [label, days] of [
  ['a day that does not exist', ['fathers-day']],
  ['the same day twice', ['womens-day', 'womens-day']],
  ['a list that is not a list', 'womens-day'],
]) {
  test(`${label} is refused as a personal day`, async () => {
    const ref = await coupleWith()
    await denied(updateDoc(ref, { personalDays: { [member.uid]: days } }))
  })
}

test("a member cannot mark another person's personal days", async () => {
  const ref = await coupleWith()
  await denied(updateDoc(ref, { personalDays: { [outsider.uid]: ['womens-day'] } }))
})

test('personal days that are not a map are refused', async () => {
  const ref = await coupleWith()
  await denied(updateDoc(ref, { personalDays: ['womens-day'] }))
})

test('someone outside the couple cannot mark personal days on it', async () => {
  const ref = await coupleWith()
  await denied(updateDoc(doc(outsider.db, ref.path), { personalDays: { [outsider.uid]: ['womens-day'] } }))
})

// The settings the personal days sit beside behave as before.
test('a member still writes their own birthday and pay account, and not the other one', async () => {
  const ref = await coupleWith()
  await allowed(updateDoc(ref, { birthdays: { [member.uid]: '--11-03' } }))
  await allowed(updateDoc(ref, { payAccounts: { [member.uid]: 'Nequi 300 000 0000' } }))
  await denied(updateDoc(ref, { birthdays: { [outsider.uid]: '--11-03' } }))
})

for (const [label, anniversaries] of [
  ['three dates', ['--01-01', '--02-02', '--03-03']],
  ['the same date twice', [MET, MET]],
  ['dates out of order', [WED, MET]],
  ['a date as "3-15"', ['3-15']],
]) {
  test(`${label} are still refused`, async () => {
    const ref = await coupleWith()
    await denied(updateDoc(ref, { anniversaries }))
  })
}
