// The AI callables (ai.js) without Firestore: the daily cap as a pure function,
// the writer of point 3 against a fake document, and the options each callable
// is deployed with. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { FieldValue } from 'firebase-admin/firestore'
import { DAILY_CAPS, datesOf, ideaWriter, otherIdeas, prepareIdeas, quickReplies, takeFromCap } from '../ai.js'
import { NO_DATES } from '../aiModel.js'

test('the daily cap grants up to its bound, per point, and starts again the next day', () => {
  const first = takeFromCap(undefined, '2026-12-09', 'prepare', 4)
  assert.deepEqual(first, { granted: 4, usage: { day: '2026-12-09', counts: { prepare: 4 } } })
  const nearlyFull = { day: '2026-12-09', counts: { prepare: DAILY_CAPS.prepare - 1, replies: 3 } }
  assert.equal(takeFromCap(nearlyFull, '2026-12-09', 'prepare', 4).granted, 1)
  assert.equal(takeFromCap({ day: '2026-12-09', counts: { prepare: DAILY_CAPS.prepare } }, '2026-12-09', 'prepare', 1).granted, 0)
  assert.deepEqual(takeFromCap(nearlyFull, '2026-12-09', 'replies', 1).usage.counts, { prepare: DAILY_CAPS.prepare - 1, replies: 4 })
  assert.deepEqual(takeFromCap(nearlyFull, '2026-12-10', 'prepare', 4), { granted: 4, usage: { day: '2026-12-10', counts: { prepare: 4 } } })
})

/** A stand-in for the day's ideas document: it records each write. */
function fakeRef() {
  const calls = []
  return {
    calls,
    set: async (data, options) => calls.push({ op: 'set', data, options }),
    update: async (data) => calls.push({ op: 'update', data }),
  }
}

test('point 3 writes its first line over the type and adds the next ones', async () => {
  const ref = fakeRef()
  const writer = ideaWriter(ref, 'voucher', { items: ['Vale por un café.'], source: 'prepare' })
  await writer.write('Vale por un masaje.')
  await writer.write('Vale por una cena.')
  assert.equal(ref.calls[0].op, 'set')
  assert.deepEqual(ref.calls[0].options, { merge: true })
  assert.deepEqual(ref.calls[0].data.types.voucher.items, ['Vale por un masaje.'])
  assert.equal(ref.calls[0].data.types.voucher.source, 'otherIdeas')
  assert.equal(ref.calls[1].op, 'update')
  assert.ok(ref.calls[1].data['types.voucher.items'].isEqual(FieldValue.arrayUnion('Vale por una cena.')))
})

test('after a refusal (layer 3), point 3 puts the type back as it was, or removes it if it was new', async () => {
  const previous = { items: ['Vale por un café.'], source: 'prepare' }
  const ref = fakeRef()
  const writer = ideaWriter(ref, 'voucher', previous)
  await writer.write('Vale por un masaje.')
  await writer.undo()
  assert.deepEqual(ref.calls.at(-1), { op: 'update', data: { 'types.voucher': previous } })

  const fresh = fakeRef()
  const newType = ideaWriter(fresh, 'voucher', undefined)
  await newType.write('Vale por un masaje.')
  await newType.undo()
  assert.ok(fresh.calls.at(-1).data['types.voucher'].isEqual(FieldValue.delete()))

  const idle = fakeRef()
  await ideaWriter(idle, 'voucher', previous).undo()
  assert.deepEqual(idle.calls, [])
})

test('each AI callable keeps the instance bound of the other functions', () => {
  // index.js sets the bound globally, but its imports, ai.js among them, are
  // evaluated first: the callables carry it themselves.
  for (const callable of [prepareIdeas, otherIdeas, quickReplies]) assert.equal(callable.__endpoint.maxInstances, 5)
})

/** A stand-in for Firestore that serves [docs] by path and records each read. */
function fakeDb(docs) {
  const reads = []
  return {
    reads,
    doc: (path) => ({ get: async () => (reads.push(path), { data: () => docs[path] }) }),
  }
}

const calendarOn = (data) => ({ get: (key) => data[key] })

test("the prompts read the dates of the calendar's couple at call time, names included", async () => {
  const db = fakeDb({
    'couples/c1': {
      birthdays: { a: '--05-20' },
      personalDays: { a: ['womens-day'] },
      anniversaries: ['--03-15'],
      anniversaryNames: { '--03-15': 'Nuestra boda' },
    },
  })
  const dates = await datesOf(db, calendarOn({ coupleId: 'c1' }))
  assert.deepEqual(db.reads, ['couples/c1'])
  assert.deepEqual(dates, {
    birthdays: [{ day: '05-20', uid: 'a' }],
    personalDays: [{ id: 'womens-day', uid: 'a' }],
    anniversaries: [{ day: '03-15', name: 'Nuestra boda' }],
  })
})

test('a calendar with no couple, or whose couple is gone, has only the fixed special days', async () => {
  const db = fakeDb({})
  assert.deepEqual(await datesOf(db, calendarOn({})), NO_DATES)
  assert.deepEqual(await datesOf(db, calendarOn({ coupleId: '../hints/x' })), NO_DATES)
  assert.deepEqual(db.reads, [])
  assert.deepEqual(await datesOf(db, calendarOn({ coupleId: 'gone' })), NO_DATES)
})
