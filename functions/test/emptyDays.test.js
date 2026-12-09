// The pure part of the midnight job (emptyDays.js): which days are due, and the
// X to debt math of requirement 10 and answer 44. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { addX, emptyDayNotice, isDue } from '../emptyDays.js'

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
