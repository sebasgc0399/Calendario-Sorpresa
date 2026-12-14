// The pure part of the midnight job (emptyDays.js): which days are due, and the
// X to debt math of requirement 10 and answer 44. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { Timestamp } from 'firebase-admin/firestore'
import { addX, emptyDayNotice, isDue, isFilled, isGraceMonth, isScratch, judgeDay } from '../emptyDays.js'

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
  assert.equal(isDue({ ...day, createdAt: MIDNIGHT + 1, calendarCreatedAt: MIDNIGHT + 1 }, RUN), false, 'created after its midnight')
})

test('a day written after its midnight is due when its calendar existed before that midnight', () => {
  // The app repaired a day missing since the calendar was created: the rules
  // refuse it a surprise, so it can only be empty.
  const late = { unlockAt: MIDNIGHT, createdAt: MIDNIGHT + DAY_MS, calendarCreatedAt: MIDNIGHT - 20 * DAY_MS }
  assert.equal(isDue(late, RUN + DAY_MS), true)
  assert.equal(isDue({ ...late, emptyAt: { seconds: 1 } }, RUN + DAY_MS), false, 'already marked empty')
  assert.equal(isDue({ ...late, calendarCreatedAt: MIDNIGHT }, RUN + DAY_MS), false, 'a calendar created at that midnight')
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

// Answer 58: "a calendar created less than 15 days before its month, or with
// the month already started" has a grace month: its empty days add no X. The
// Christmas calendar of 2026 in Bogotá: its month starts on 1 December at
// 00:00 (05:00 UTC), so its line is 16 November at 00:00 (Bogotá keeps no
// daylight saving time).
const CHRISTMAS = Date.UTC(2026, 11, 24, 5)
const DECEMBER_1 = Date.UTC(2026, 11, 1, 5)
const GRACE_LINE = DECEMBER_1 - 15 * DAY_MS

test('answer 58: a calendar created 15 days or more before its month has no grace month; created later, or in the month, it has one', () => {
  const calendar = { targetDate: CHRISTMAS, timeZone: 'America/Bogota' }
  assert.equal(isGraceMonth({ ...calendar, createdAt: GRACE_LINE - 5 * DAY_MS }), false, 'on time')
  assert.equal(isGraceMonth({ ...calendar, createdAt: GRACE_LINE }), false, 'exactly 15 days before')
  assert.equal(isGraceMonth({ ...calendar, createdAt: GRACE_LINE + 1 }), true, 'less than 15 days before')
  assert.equal(isGraceMonth({ ...calendar, createdAt: DECEMBER_1 + 4 * DAY_MS }), true, 'the month already started')
})

test("answer 58: the 15 days count back from the month's first midnight in the calendar's zone, Bogotá's when it has none", () => {
  // In Madrid, 1 December at 00:00 is 30 November at 23:00 UTC: the line is 15 November at 23:00 UTC.
  const madrid = { targetDate: Date.UTC(2026, 11, 23, 23), timeZone: 'Europe/Madrid' }
  const madridLine = Date.UTC(2026, 10, 15, 23)
  assert.equal(isGraceMonth({ ...madrid, createdAt: madridLine }), false)
  assert.equal(isGraceMonth({ ...madrid, createdAt: madridLine + 1 }), true)
  for (const timeZone of [undefined, 'Nowhere/Atlantis']) {
    assert.equal(isGraceMonth({ targetDate: CHRISTMAS, timeZone, createdAt: GRACE_LINE }), false, String(timeZone))
    assert.equal(isGraceMonth({ targetDate: CHRISTMAS, timeZone, createdAt: GRACE_LINE + 1 }), true, String(timeZone))
  }
})

/**
 * A stand-in for Firestore with the documents [docs] (by path: their data and
 * createTime in milliseconds), enough for judgeDay: it records the writes of
 * its transactions.
 */
function fakeDb(docs) {
  const writes = []
  const ref = (path) => ({ path, id: path.split('/').at(-1), collection: (name) => ({ doc: (id) => ref(`${path}/${name}/${id}`) }) })
  const snap = (path) => ({
    id: path.split('/').at(-1),
    ref: ref(path),
    exists: path in docs,
    data: () => docs[path]?.data,
    get: (field) => docs[path]?.data[field],
    createTime: path in docs ? Timestamp.fromMillis(docs[path].createTime) : undefined,
  })
  return {
    writes,
    snap,
    collection: (name) => ({ doc: (id) => ref(`${name}/${id}`) }),
    runTransaction: async (work) =>
      work({
        getAll: async (...refs) => refs.map((each) => snap(each.path)),
        update: (each, data) => writes.push({ path: each.path, data }),
      }),
  }
}

/**
 * Judges day 10 of a Christmas calendar created at [createdAt], its day
 * document written at [dayWrittenAt], at [runAt] (one minute after that day's
 * midnight).
 */
async function judgeDayTen(createdAt, dayWrittenAt = createdAt + 1000, runAt = RUN) {
  const db = fakeDb({
    'calendars/c': {
      data: { builderUid: 'b', recipientUid: 'r', coupleId: 'k', targetDate: Timestamp.fromMillis(CHRISTMAS), timeZone: 'America/Bogota' },
      createTime: createdAt,
    },
    'calendars/c/days/10': { data: { number: 10, unlockAt: Timestamp.fromMillis(MIDNIGHT) }, createTime: dayWrittenAt },
    'couples/k': { data: { xCounts: { b: 2 }, debts: {}, debtAmount: 50000 }, createTime: 0 },
  })
  const now = Timestamp.fromMillis(runAt)
  const calendar = db.snap('calendars/c')
  const outcome = await judgeDay(db, calendar, calendar.ref.collection('days').doc('10'), now)
  return { outcome, writes: db.writes, now }
}

test('answer 58: in a grace month an empty day is still marked, as a grace day, and its recipient told, without an X or a debt', async () => {
  const { outcome, writes, now } = await judgeDayTen(GRACE_LINE + 1)
  // grace: true tells the app the day cost no X (the phone cannot read the calendar's createTime).
  assert.deepEqual(writes, [{ path: 'calendars/c/days/10', data: { emptyAt: now, grace: true } }], 'the couple is not written')
  assert.deepEqual(outcome, { number: 10, x: null, debt: null })
  assert.equal(emptyDayNotice(outcome).body.includes('X'), false, 'the notice names no X')
})

test('outside a grace month an empty day adds its X, and the third opens the debt', async () => {
  const { outcome, writes, now } = await judgeDayTen(GRACE_LINE)
  const debt = { amount: 50000, since: now }
  assert.deepEqual(writes, [
    { path: 'calendars/c/days/10', data: { emptyAt: now } },
    { path: 'couples/k', data: { 'xCounts.b': 3, 'debts.b': debt } },
  ])
  assert.deepEqual(outcome, { number: 10, x: 3, debt })
})

test('a day written after its midnight is marked empty as a grace day, without an X, even outside a grace month', async () => {
  const { outcome, writes, now } = await judgeDayTen(GRACE_LINE, MIDNIGHT + 60 * 60 * 1000, RUN + DAY_MS)
  assert.deepEqual(writes, [{ path: 'calendars/c/days/10', data: { emptyAt: now, grace: true } }], 'the couple is not written')
  assert.deepEqual(outcome, { number: 10, x: null, debt: null })
})
