import { readFileSync } from 'node:fs'
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from '@firebase/rules-unit-testing'
import { Timestamp, collection, doc, getDoc, getDocs, query, setDoc, where } from 'firebase/firestore'
import { afterAll, beforeAll, beforeEach, describe, it } from 'vitest'

const BUILDER = 'builder-uid'
const RECIPIENT = 'recipient-uid'
const STRANGER = 'stranger-uid'
const CALENDAR = 'calendars/christmas-2026'
const HOUR = 60 * 60 * 1000

let env: RulesTestEnvironment

beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-calendario-sorpresas',
    firestore: { rules: readFileSync('firestore.rules', 'utf8') },
  })
})

afterAll(async () => {
  await env.cleanup()
})

beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore()
    const opened = Timestamp.fromMillis(Date.now() - HOUR)
    const locked = Timestamp.fromMillis(Date.now() + 24 * HOUR)
    await setDoc(doc(db, CALENDAR), {
      occasion: 'christmas',
      title: 'Navidad 2026',
      builderUid: BUILDER,
      recipientUid: RECIPIENT,
      memberUids: [BUILDER, RECIPIENT],
    })
    await setDoc(doc(db, `${CALENDAR}/days/01`), { number: 1, unlockAt: opened })
    await setDoc(doc(db, `${CALENDAR}/days/24`), { number: 24, unlockAt: locked })
    await setDoc(doc(db, `${CALENDAR}/surprises/01`), { unlockAt: opened, type: 'message', title: 'Uno', body: '...' })
    await setDoc(doc(db, `${CALENDAR}/surprises/24`), { unlockAt: locked, type: 'message', title: 'Veinticuatro', body: '...' })
  })
})

const as = (uid: string) => env.authenticatedContext(uid).firestore()

describe('surprise lock', () => {
  it('lets the recipient read a surprise once its unlockAt has passed', async () => {
    await assertSucceeds(getDoc(doc(as(RECIPIENT), `${CALENDAR}/surprises/01`)))
  })

  it('denies the recipient a surprise before its unlockAt', async () => {
    await assertFails(getDoc(doc(as(RECIPIENT), `${CALENDAR}/surprises/24`)))
  })

  it('lets the builder read a locked surprise', async () => {
    await assertSucceeds(getDoc(doc(as(BUILDER), `${CALENDAR}/surprises/24`)))
  })

  it('denies the recipient writing a surprise', async () => {
    await assertFails(setDoc(doc(as(RECIPIENT), `${CALENDAR}/surprises/24`), { body: 'spoiler' }, { merge: true }))
  })
})

describe('calendar access', () => {
  it('lets a member list their calendars and read every day of the grid', async () => {
    const db = as(RECIPIENT)
    await assertSucceeds(getDocs(query(collection(db, 'calendars'), where('memberUids', 'array-contains', RECIPIENT))))
    await assertSucceeds(getDocs(collection(db, `${CALENDAR}/days`)))
  })

  it('denies anyone outside the calendar, signed in or not', async () => {
    await assertFails(getDoc(doc(as(STRANGER), CALENDAR)))
    await assertFails(getDocs(collection(as(STRANGER), `${CALENDAR}/days`)))
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), CALENDAR)))
  })
})
