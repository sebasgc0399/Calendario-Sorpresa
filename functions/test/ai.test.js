// The daily cap of the AI callables (ai.js), as a pure function: the
// transaction around it needs Firestore. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { DAILY_CAPS, takeFromCap } from '../ai.js'

test('the daily cap grants up to its bound, per point, and starts again the next day', () => {
  const first = takeFromCap(undefined, '2026-12-09', 'prepare', 4)
  assert.deepEqual(first, { granted: 4, usage: { day: '2026-12-09', counts: { prepare: 4 } } })
  const nearlyFull = { day: '2026-12-09', counts: { prepare: DAILY_CAPS.prepare - 1, replies: 3 } }
  assert.equal(takeFromCap(nearlyFull, '2026-12-09', 'prepare', 4).granted, 1)
  assert.equal(takeFromCap({ day: '2026-12-09', counts: { prepare: DAILY_CAPS.prepare } }, '2026-12-09', 'prepare', 1).granted, 0)
  assert.deepEqual(takeFromCap(nearlyFull, '2026-12-09', 'replies', 1).usage.counts, { prepare: DAILY_CAPS.prepare - 1, replies: 4 })
  assert.deepEqual(takeFromCap(nearlyFull, '2026-12-10', 'prepare', 4), { granted: 4, usage: { day: '2026-12-10', counts: { prepare: 4 } } })
})
