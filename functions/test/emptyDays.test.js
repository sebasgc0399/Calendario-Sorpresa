// The pure part of the midnight job (emptyDays.js): which days are due, and the
// X to debt math of requirement 10 and answer 44. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { addX, emptyDayNotice, isDue, isFilled, isScratch } from '../emptyDays.js'

const DAY_MS = 24 * 60 * 60 * 1000
// Midnight of 10 December 2026 in Bogotá, and the job's run one minute later.
const MIDNIGHT = Date.UTC(2026, 11, 10, 5, 0)
const RUN = MIDNIGHT + 60 * 1000

/** The ledger after one more X for [uid], written the way the job writes it. */
function withX(ledger, uid, now) {
  const { x, debt } = addX(ledger, uid, now)
  return {
    ...ledger,
    xCounts: { ...ledger.xCounts, [uid]: x },
    debts: debt ? { ...ledger.debts, [uid]: debt } : ledger.debts,
  }
}

/** [count] more X for [uid], the n-th at time n. */
function addXs(ledger, uid, count) {
  let next = ledger
  for (let n = 1; n <= count; n++) next = withX(next, uid, n)
  return next
}

test('a day is due once its midnight passed, if it existed before then and is not marked empty', () => {
  const day = { unlockAt: MIDNIGHT, createdAt: MIDNIGHT - 20 * DAY_MS }
  assert.equal(isDue(day, RUN), true)
  assert.equal(isDue(day, MIDNIGHT - 1), false, 'before its midnight')
  // Running twice changes nothing: the first run marked it.
  assert.equal(isDue({ ...day, emptyAt: { seconds: 1 } }, RUN), false, 'already marked empty')
  // A calendar created mid-month: its builder never had the past days.
  assert.equal(isDue({ ...day, createdAt: MIDNIGHT + 1 }, RUN), false, 'created after its midnight')
})

// check:lock's calendars carry scratch: true; the job skips them, exactly the
// ones the rules let their builder delete (scratch == true, nothing else).
test('only a calendar marked scratch: true is skipped as scratch', () => {
  assert.equal(isScratch({ scratch: true }), true)
  assert.equal(isScratch({ title: 'Navidad 2026' }), false, 'a real calendar has no mark')
  assert.equal(isScratch({ scratch: 'true' }), false, 'a mark that is not the boolean true')
})

// Answers 15, 22 and 29: a day drawn by the roulette but never filled is as
// empty as a day never drawn. The same test as the app's Surprise.isFilled.
test('a day counts as filled only with content, as the app reads a surprise', () => {
  const media = { path: 'calendars/c/surprises/05/a.mp4', contentType: 'video/mp4' }
  assert.equal(isFilled(undefined), false, 'no surprise document')
  assert.equal(isFilled({ unlockAt: MIDNIGHT }), false, 'no type')
  assert.equal(isFilled({ type: 'poem', body: 'Hola' }), false, 'a type the app does not know')
  assert.equal(isFilled({ type: 'message' }), false, 'a message drawn, never written')
  assert.equal(isFilled({ type: 'message', title: 'Hola', body: ' \n' }), false, 'a title and a blank body')
  assert.equal(isFilled({ type: 'message', body: 'Te quiero' }), true)
  assert.equal(isFilled({ type: 'voucher', body: 'Un masaje' }), true)
  assert.equal(isFilled({ type: 'challenge', body: '' }), false)
  assert.equal(isFilled({ type: 'photo', body: 'Mira' }), false, 'a photo surprise without photos')
  assert.equal(isFilled({ type: 'photo', photos: [] }), false)
  assert.equal(isFilled({ type: 'photo', photos: ['calendars/c/surprises/05/a.jpg'] }), true)
  // A photo surprise written before photos existed names its one photo in media.
  assert.equal(isFilled({ type: 'photo', media: { path: 'calendars/c/surprises/05/a.jpg', contentType: 'image/jpeg' } }), true)
  assert.equal(isFilled({ type: 'video', body: 'Mira' }), false, 'a video surprise without its file')
  assert.equal(isFilled({ type: 'video', media }), true)
  assert.equal(isFilled({ type: 'audio', media: { path: media.path } }), false, 'a file without its content type')
})

test('every third X opens the debt, and every three more add the amount again ("se van sumando")', () => {
  const ledger = { debtAmount: 50000, xCounts: { b: 1 }, debts: {} }
  assert.deepEqual(addXs(ledger, 'a', 2).debts, {}, 'no debt before the third X')
  assert.deepEqual(addXs(ledger, 'a', 3).debts, { a: { amount: 50000, since: 3 } })
  assert.deepEqual(addXs(ledger, 'a', 5).debts, { a: { amount: 50000, since: 3 } }, 'X 4 and 5 add nothing yet')
  const sixth = addXs(ledger, 'a', 6)
  assert.deepEqual(sixth.debts, { a: { amount: 100000, since: 3 } }, 'the debt keeps its start')
  assert.deepEqual(sixth.xCounts, { a: 6, b: 1 }, "the partner's X stay as they were")
  // "Ya me pagó": the creditor removes the debt and sets the X to 0; a new count starts.
  const paid = { ...sixth, xCounts: { ...sixth.xCounts, a: 0 }, debts: {} }
  assert.deepEqual(addXs(paid, 'a', 3).debts, { a: { amount: 50000, since: 3 } })
})

test('a debt opened without an amount takes the amount for every three X once one is set', () => {
  const opened = addXs({ xCounts: {}, debts: {} }, 'a', 3)
  assert.deepEqual(opened.debts, { a: { amount: null, since: 3 } })
  const priced = withX(withX(withX({ ...opened, debtAmount: 20000 }, 'a', 4), 'a', 5), 'a', 6)
  assert.deepEqual(priced.debts, { a: { amount: 40000, since: 3 } })
})

test("the recipient's notice says the builder got an X, and what they owe at a third one", () => {
  assert.deepEqual(emptyDayNotice({ number: 12, x: 1, debt: null }), {
    title: 'El día 12 quedó vacío',
    body: 'Tu pareja no lo armó a tiempo: suma una X (lleva 1). No esperes sorpresa ese día.',
  })
  assert.equal(
    emptyDayNotice({ number: 14, x: 3, debt: { amount: 50000 } }).body,
    'Tu pareja no lo armó a tiempo: suma una X (lleva 3) y ya te debe $50.000. No esperes sorpresa ese día.',
  )
})
