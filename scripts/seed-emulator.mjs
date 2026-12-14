// Seeds the local emulators, never the cloud (the cloud holds the couple's real
// data), for screen checks of an emulator-mode build (see the README): two
// Email/Password accounts in the Auth emulator, paired in the Firestore emulator
// as the app pairs them, with each member's birthday, two anniversaries and a
// name for one of them. Start the emulators first (`npm run emulators`), then
// run `npm run seed:emulator`. It reads no .env.local and holds no real
// credential: the accounts and their passwords exist only in the emulators,
// which keep nothing once stopped, so run it after every start. Running it again
// on the same emulators leaves the couple as it is.
// It goes through firestore.rules like the app does, signed in as each account.
import { deleteApp, initializeApp } from 'firebase/app'
import {
  connectAuthEmulator,
  createUserWithEmailAndPassword,
  getAuth,
  signInWithEmailAndPassword,
  signOut,
} from 'firebase/auth'
import {
  arrayUnion,
  collection,
  connectFirestoreEmulator,
  deleteField,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  query,
  serverTimestamp,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore'
import { randomInt } from 'node:crypto'

// The same guard as scripts/rules.emulator.test.mjs: a demo- project exists
// nowhere, so nothing here can reach a real one.
const PROJECT = process.env.GCLOUD_PROJECT ?? 'demo-calendario-sorpresas'
if (!PROJECT.startsWith('demo-')) throw new Error(`Refusing to run against ${PROJECT}: only a demo- project.`)
const FIRESTORE = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8085').split(':')
const AUTH = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '127.0.0.1:9099'

// The local demo accounts: the builder invites, the recipient joins.
const EMULATOR_ACCOUNTS = {
  builder: { email: 'builder@example.com', password: 'demo-password' },
  recipient: { email: 'recipient@example.com', password: 'demo-password' },
}
const EMULATOR_COUPLE_ID = 'test-couple'
// Each member's own birthday and the couple's anniversaries ("--MM-DD", as
// java.time.MonthDay writes them; 0 to 2 dates, distinct and ascending). One
// date has a name and the other none, which reads «Aniversario».
const BUILDER_BIRTHDAY = '--11-03'
const RECIPIENT_BIRTHDAY = '--04-07'
const ANNIVERSARIES = ['--07-09', '--12-04']
const ANNIVERSARY_NAMES = { '--12-04': 'Nuestra primera cita' }

const app = initializeApp({ apiKey: 'demo-key', projectId: PROJECT })
const auth = getAuth(app)
connectAuthEmulator(auth, `http://${AUTH}`, { disableWarnings: true })
const db = getFirestore(app)
connectFirestoreEmulator(db, FIRESTORE[0], Number(FIRESTORE[1]))

// Signs in as [account], creating it on the first run, and returns its uid.
async function signInAs(account) {
  const { email, password } = EMULATOR_ACCOUNTS[account]
  await signOut(auth)
  try {
    return (await createUserWithEmailAndPassword(auth, email, password)).user.uid
  } catch (error) {
    if (error.code !== 'auth/email-already-in-use') throw error
    return (await signInWithEmailAndPassword(auth, email, password)).user.uid
  }
}

// An invite code, as the app makes one: 8 characters of Crockford's base32.
const INVITE_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'
const newInviteCode = () => Array.from({ length: 8 }, () => INVITE_ALPHABET[randomInt(INVITE_ALPHABET.length)]).join('')

// Pairs the accounts the way the app does (call sequences 1 and 4): the
// builder makes the couple and its invite in one batch, then the recipient
// reads the invite by its code and joins in one batch that deletes it. Each
// writes their own email and birthday on the way. A couple left with only the
// builder gets a new code first; a complete one stays as it is.
async function pair(builderUid, recipientUid) {
  await signInAs('builder')
  const coupleRef = doc(db, 'couples', EMULATOR_COUPLE_ID)
  const mine = await getDocs(query(collection(db, 'couples'), where('memberUids', 'array-contains', builderUid)))
  const couple = mine.docs.find((found) => found.id === EMULATOR_COUPLE_ID)?.data()
  if (couple?.memberUids.includes(recipientUid)) return false

  const code = newInviteCode()
  const invite = writeBatch(db)
  if (!couple) {
    invite.set(coupleRef, {
      memberUids: [builderUid],
      createdBy: builderUid,
      createdAt: serverTimestamp(),
      memberEmails: { [builderUid]: auth.currentUser.email },
      birthdays: { [builderUid]: BUILDER_BIRTHDAY },
      inviteCode: code,
    })
  } else {
    const oldCode = couple.inviteCode
    const old = oldCode ? await getDoc(doc(db, 'invites', oldCode)) : null
    if (old?.exists() && old.data().coupleId === EMULATOR_COUPLE_ID) invite.delete(doc(db, 'invites', oldCode))
    invite.update(coupleRef, { inviteCode: code })
  }
  // The rules want the token's name, or its email when it has none, as here.
  invite.set(doc(db, 'invites', code), {
    coupleId: EMULATOR_COUPLE_ID,
    inviterUid: builderUid,
    inviterName: auth.currentUser.displayName ?? auth.currentUser.email,
    createdAt: serverTimestamp(),
  })
  await invite.commit()

  await signInAs('recipient')
  const stored = await getDoc(doc(db, 'invites', code))
  const join = writeBatch(db)
  join.update(doc(db, 'couples', stored.data().coupleId), {
    memberUids: arrayUnion(recipientUid),
    [`memberEmails.${recipientUid}`]: auth.currentUser.email,
    [`birthdays.${recipientUid}`]: RECIPIENT_BIRTHDAY,
    inviteCode: deleteField(),
  })
  join.delete(doc(db, 'invites', code))
  await join.commit()
  return true
}

// From «Tu cuenta»: either member stores the anniversaries and their names in one write.
async function setDates() {
  await signInAs('builder')
  const coupleRef = doc(db, 'couples', EMULATOR_COUPLE_ID)
  const stored = (await getDoc(coupleRef)).data()
  const same = (a, b) => JSON.stringify(a) === JSON.stringify(b)
  if (same(stored.anniversaries ?? [], ANNIVERSARIES) && same(stored.anniversaryNames ?? {}, ANNIVERSARY_NAMES)) return
  await updateDoc(coupleRef, { anniversaries: ANNIVERSARIES, anniversaryNames: ANNIVERSARY_NAMES })
}

const recipientUid = await signInAs('recipient')
const builderUid = await signInAs('builder')
const paired = await pair(builderUid, recipientUid)
await setDates()
await deleteApp(app)

console.log(
  `${paired ? 'Paired' : 'Kept'} couples/${EMULATOR_COUPLE_ID} in ${PROJECT}: ` +
    `${EMULATOR_ACCOUNTS.builder.email} (birthday ${BUILDER_BIRTHDAY}) and ` +
    `${EMULATOR_ACCOUNTS.recipient.email} (birthday ${RECIPIENT_BIRTHDAY}), password ` +
    `${EMULATOR_ACCOUNTS.builder.password}; anniversaries ${ANNIVERSARIES.join(' and ')}, ` +
    `${Object.entries(ANNIVERSARY_NAMES)
      .map(([date, name]) => `${date} named «${name}»`)
      .join(', ')}.`,
)
