// The AI callables (CLAUDE.md, "AI", points 1, 3 and 4). Each checks who calls
// (a member of the calendar: its builder for points 1 and 3, either member for
// point 4), takes from the caller's daily cap, and calls Anthropic with the key
// in Secret Manager (ANTHROPIC_API_KEY, which the user sets with
// `firebase functions:secrets:set ANTHROPIC_API_KEY`). The prompts and the
// checks of what goes and comes back are aiModel.js and aiText.js. Never for the
// roulette, the lock, the midnight opening, or photos, videos and audio.
//
// Firestore:
//   calendars/{calendarId}/ideas/{dayId}   basis, preparedAt, types.<type>: { items, at, source }
//       a day's lines per surprise type; only the server writes them and only
//       the calendar's builder reads them (firestore.rules).
//   hints/{uid}     text, register ('tu' | 'usted')   the builder's hints ("pistas"), their own
//   aiUsage/{uid}   day, counts.<point>               the daily caps; server only
// No message, hint or suggestion is ever logged.
import Anthropic from '@anthropic-ai/sdk'
import { getAuth } from 'firebase-admin/auth'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import * as logger from 'firebase-functions/logger'
import { defineSecret } from 'firebase-functions/params'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { DEFAULT_TIME_ZONE, NO_DATES, TYPES, coupleDates, dayBasis, localDate, prepareDay, streamOtherIdeas, suggestReplies, zoneOrDefault } from './aiModel.js'
import { isExplicit, scrubContacts } from './aiText.js'
import { isFilled } from './emptyDays.js'

const anthropicKey = defineSecret('ANTHROPIC_API_KEY')

/**
 * Requests per user per day ("caps requests per user per day"), counted in the
 * couple's zone; each day prepared by point 1 counts as one. Bounds, not
 * budgets ("no importa el gasto"): a whole month prepared again after a change
 * of hints fits.
 */
export const DAILY_CAPS = { prepare: 100, otherIdeas: 40, replies: 60 }
/** The days one call of point 1 prepares, in parallel. The app calls again while `remaining` > 0. */
export const PREPARE_BATCH = 4

const ID = /^[A-Za-z0-9_-]{1,128}$/
const DAY_ID = /^(0[1-9]|[12]\d|3[01])$/

/**
 * The caller's usage after asking for [wanted] more [point] requests on [today]
 * ("2026-12-09"): how many are granted, up to the cap, and the usage to store.
 * The counts start again each day.
 */
export function takeFromCap(usage, today, point, wanted, caps = DAILY_CAPS) {
  const counts = usage?.day === today && usage.counts ? usage.counts : {}
  const used = Number.isInteger(counts[point]) ? counts[point] : 0
  const granted = Math.max(0, Math.min(wanted, caps[point] - used))
  return { granted, usage: { day: today, counts: { ...counts, [point]: used + granted } } }
}

/** Takes up to [wanted] requests of [point] from [uid]'s cap; returns how many were granted. */
async function takeQuota(db, uid, point, wanted) {
  const ref = db.doc(`aiUsage/${uid}`)
  const today = localDate(Date.now(), DEFAULT_TIME_ZONE)
  return db.runTransaction(async (transaction) => {
    const { granted, usage } = takeFromCap((await transaction.get(ref)).data(), today, point, wanted)
    if (granted > 0) transaction.set(ref, usage)
    return granted
  })
}

function callerUid(request) {
  const uid = request.auth?.uid
  if (!uid) throw new HttpsError('unauthenticated', 'Sign in first.')
  return uid
}

function idParam(data, name, pattern = ID) {
  const value = data?.[name]
  if (typeof value !== 'string' || !pattern.test(value)) throw new HttpsError('invalid-argument', `Bad ${name}.`)
  return value
}

/**
 * The calendar when [uid] is its builder ([role] 'builder') or one of its
 * members ('member'). A missing calendar is refused the same way, so a call
 * learns nothing of calendars that are not its own.
 */
async function calendarOf(db, calendarId, uid, role) {
  const calendar = await db.doc(`calendars/${calendarId}`).get()
  const allowed = calendar.exists && (role === 'builder' ? calendar.get('builderUid') === uid : (calendar.get('memberUids') ?? []).includes(uid))
  if (!allowed) throw new HttpsError('permission-denied', 'Not a calendar of yours.')
  return calendar
}

/** [uid]'s hints ("pistas") and register, each null when not set or not valid. */
async function hintsOf(db, uid) {
  const data = (await db.doc(`hints/${uid}`).get()).data()
  return {
    text: typeof data?.text === 'string' ? data.text : null,
    register: data?.register === 'tu' || data?.register === 'usted' ? data.register : null,
  }
}

function timeZoneOf(calendar) {
  return zoneOrDefault(calendar.get('timeZone'))
}

/**
 * The special days of [calendar]'s couple (aiModel.coupleDates), read at call
 * time so a renamed date reaches the next prompt; only the fixed ones when the
 * calendar names no couple or its couple is gone.
 */
export async function datesOf(db, calendar) {
  const coupleId = calendar.get('coupleId')
  if (typeof coupleId !== 'string' || !ID.test(coupleId)) return NO_DATES
  return coupleDates((await db.doc(`couples/${coupleId}`).get()).data())
}

/**
 * What the prompts of points 1 and 3 know of a day (aiModel.describeDay), with
 * the builder's [hints] and the couple's [dates].
 */
function dayFacts(calendar, day, hints, dates) {
  const unlockAt = day.get('unlockAt').toMillis()
  return {
    occasion: calendar.get('occasion'),
    targetDate: calendar.get('targetDate')?.toMillis() ?? unlockAt,
    unlockAt,
    timeZone: timeZoneOf(calendar),
    hints: hints.text,
    register: hints.register,
    dates,
    builderUid: calendar.get('builderUid') ?? null,
    recipientUid: calendar.get('recipientUid') ?? null,
  }
}

/** Whether the builder may still fill [day]: before its midnight and not judged empty (mayFillDay in firestore.rules). */
function isFillable(day, nowMs) {
  return day.exists && !day.get('emptyAt') && day.get('unlockAt')?.toMillis() > nowMs
}

function anthropic(options) {
  return new Anthropic({ apiKey: anthropicKey.value(), ...options })
}

/**
 * Runs an AI call. An Anthropic failure reaches the app as "unavailable" (its
 * error line, or no suggestions), logged by its status alone.
 */
async function aiCall(point, call) {
  try {
    return await call()
  } catch (error) {
    if (!(error instanceof Anthropic.APIError)) throw error
    logger.error('Anthropic call failed', { point, status: error.status ?? null, kind: error.name })
    throw new HttpsError('unavailable', 'The AI is not available now.')
  }
}

const capReached = () => new HttpsError('resource-exhausted', 'The daily cap is reached.')

/** The stored lines of [ideas] (a snapshot) whose source is [source], by type. */
function typesFrom(ideas, source) {
  const types = ideas.get('types') ?? {}
  return Object.fromEntries(Object.entries(types).filter(([, entry]) => entry?.source === source))
}

// The options of the three callables. maxInstances repeats index.js's global
// bound: index.js's imports, this file among them, are evaluated before its
// setGlobalOptions runs, and onCall reads the global options when it is called.
const CALLABLE = { secrets: [anthropicKey], maxInstances: 5 }

/**
 * Point 1. The builder's app calls it, without waiting, while the month is being
 * filled: `{ calendarId, dayId? }`. It prepares the next PREPARE_BATCH days that
 * can still be filled, have no filled surprise and no ideas from the same basis
 * (aiModel.dayBasis), soonest first; with dayId, that day alone. Returns
 * `{ prepared: [dayId], remaining }`; the app calls again while remaining > 0
 * and the call prepared something.
 */
export const prepareIdeas = onCall({ ...CALLABLE, timeoutSeconds: 300 }, async (request) => {
  const uid = callerUid(request)
  const calendarId = idParam(request.data, 'calendarId')
  const onlyDay = request.data?.dayId == null ? null : idParam(request.data, 'dayId', DAY_ID)
  const db = getFirestore()
  const calendar = await calendarOf(db, calendarId, uid, 'builder')
  const nowMs = Date.now()
  const days = onlyDay
    ? [await calendar.ref.collection('days').doc(onlyDay).get()]
    : (await calendar.ref.collection('days').where('unlockAt', '>', new Date(nowMs)).get()).docs
  const open = days.filter((day) => isFillable(day, nowMs))
  if (open.length === 0) return { prepared: [], remaining: 0 }

  const [hints, dates] = await Promise.all([hintsOf(db, uid), datesOf(db, calendar)])
  const snapshots = await db.getAll(...open.flatMap((day) => [calendar.ref.collection('surprises').doc(day.id), calendar.ref.collection('ideas').doc(day.id)]))
  const due = open
    .map((day, index) => {
      const facts = dayFacts(calendar, day, hints, dates)
      return { day, facts, basis: dayBasis(facts), surprise: snapshots[2 * index], ideas: snapshots[2 * index + 1] }
    })
    .filter(({ basis, surprise, ideas }) => !isFilled(surprise.data()) && ideas.get('basis') !== basis)
    .sort((a, b) => a.facts.unlockAt - b.facts.unlockAt)
  if (due.length === 0) return { prepared: [], remaining: 0 }

  const granted = await takeQuota(db, uid, 'prepare', Math.min(PREPARE_BATCH, due.length))
  if (granted === 0) throw capReached()
  const client = anthropic({ timeout: 120_000, maxRetries: 1 })
  const results = await Promise.allSettled(
    due.slice(0, granted).map(async ({ day, facts, basis, ideas }) => {
      const lines = await aiCall('prepare', () => prepareDay(client, facts))
      const fresh = Object.entries(lines ?? {})
        .filter(([, items]) => items.length > 0)
        .map(([type, items]) => [type, { items, at: FieldValue.serverTimestamp(), source: 'prepare' }])
      // "Otras ideas" asked before this day's first preparation keeps its lines;
      // once the basis changes (new hints), every type is written again.
      const kept = ideas.exists && !ideas.get('basis') ? typesFrom(ideas, 'otherIdeas') : {}
      // Stored even when nothing came back (skipped or declined), so the day
      // is not asked again until its basis changes; the app shows no suggestions.
      await ideas.ref.set({ basis, preparedAt: FieldValue.serverTimestamp(), types: { ...Object.fromEntries(fresh), ...kept } })
      return { dayId: day.id, empty: lines === null }
    }),
  )
  const prepared = results.filter((result) => result.status === 'fulfilled').map((result) => result.value)
  logger.info('Ideas prepared', {
    calendarId,
    prepared: prepared.length,
    empty: prepared.filter((result) => result.empty).length,
    failed: results.length - prepared.length,
  })
  if (prepared.length === 0) throw results[0].reason instanceof HttpsError ? results[0].reason : new HttpsError('internal', 'No day was prepared.')
  return { prepared: prepared.map((result) => result.dayId), remaining: due.length - prepared.length }
})

/**
 * Point 3, "Otras ideas" in the editor: `{ calendarId, dayId, type }`. Sonnet
 * streams new lines of that type; the first one replaces the day's lines of the
 * type and each next one is added as it finishes, so the app draws them in
 * pencil as they arrive. Returns `{ count }`: 0 means no new idea came (the app
 * shows its error line). A dropped call leaves the lines already written; a
 * refusal (layer 3) takes them back, and the type is again as it was.
 */
export const otherIdeas = onCall({ ...CALLABLE, timeoutSeconds: 150 }, async (request) => {
  const uid = callerUid(request)
  const calendarId = idParam(request.data, 'calendarId')
  const dayId = idParam(request.data, 'dayId', DAY_ID)
  const type = request.data?.type
  if (!TYPES.includes(type)) throw new HttpsError('invalid-argument', 'Bad type.')
  const db = getFirestore()
  const calendar = await calendarOf(db, calendarId, uid, 'builder')
  const day = await calendar.ref.collection('days').doc(dayId).get()
  if (!isFillable(day, Date.now())) throw new HttpsError('failed-precondition', 'This day can no longer be filled.')
  const ideasRef = calendar.ref.collection('ideas').doc(dayId)
  const [hints, ideas, dates] = await Promise.all([hintsOf(db, uid), ideasRef.get(), datesOf(db, calendar)])
  if ((await takeQuota(db, uid, 'otherIdeas', 1)) === 0) throw capReached()

  const current = (ideas.get(`types.${type}.items`) ?? []).filter((line) => typeof line === 'string')
  const writer = ideaWriter(ideasRef, type, ideas.get(`types.${type}`))
  // Two tries of 60 s stay within the function's 150 s.
  const client = anthropic({ timeout: 60_000, maxRetries: 1 })
  const { count, declined } = await aiCall('otherIdeas', () => streamOtherIdeas(client, dayFacts(calendar, day, hints, dates), type, current, writer.write))
  if (declined) await writer.undo()
  logger.info('Other ideas written', { calendarId, dayId, type, count, declined })
  return { count: declined ? 0 : count }
})

/**
 * Point 3's writes into the day's ideas document [ideasRef]: the first line
 * replaces the lines of [type], each next one is added; undo() puts the type
 * back as it was ([previous], or no such type), if anything was written.
 */
export function ideaWriter(ideasRef, type, previous) {
  let first = true
  return {
    write: async (line) => {
      if (first) {
        first = false
        await ideasRef.set({ types: { [type]: { items: [line], at: FieldValue.serverTimestamp(), source: 'otherIdeas' } } }, { merge: true })
      } else {
        await ideasRef.update({ [`types.${type}.items`]: FieldValue.arrayUnion(line) })
      }
    },
    undo: async () => {
      if (!first) await ideasRef.update({ [`types.${type}`]: previous ?? FieldValue.delete() })
    },
  }
}

/**
 * The text a quick reply answers: the message [messageId] of the day's
 * conversation, written by the partner; or, without one, the surprise itself,
 * for the recipient's first reply, once they have opened the day (so a reply
 * never reveals a surprise before its midnight, nor one a debtor may not open).
 */
async function textToAnswer(calendar, dayId, messageId, uid) {
  const openRef = calendar.ref.collection('opens').doc(dayId)
  if (messageId !== null) {
    const message = await openRef.collection('messages').doc(messageId).get()
    const author = message.get('authorUid')
    if (!message.exists || author === uid || !(calendar.get('memberUids') ?? []).includes(author)) {
      throw new HttpsError('failed-precondition', 'Only a message of the partner can be answered.')
    }
    return typeof message.get('text') === 'string' ? message.get('text') : ''
  }
  if (calendar.get('recipientUid') !== uid) throw new HttpsError('failed-precondition', 'Only the recipient answers the surprise.')
  const [opened, surprise] = await Promise.all([openRef.get(), calendar.ref.collection('surprises').doc(dayId).get()])
  if (!opened.exists || !surprise.exists) throw new HttpsError('failed-precondition', 'The day is not open.')
  return ['title', 'body'].map((field) => surprise.get(field)).filter((value) => typeof value === 'string' && value.trim() !== '').join('\n')
}

/** The display names of [uids] in Firebase Auth, by uid. */
async function displayNames(uids) {
  const { users } = await getAuth().getUsers(uids.filter(Boolean).map((uid) => ({ uid })))
  return new Map(users.map((user) => [user.uid, user.displayName ?? null]))
}

/**
 * Point 4, quick replies in the day's conversation, for both members:
 * `{ calendarId, dayId, messageId? }` (without messageId, the recipient's reply
 * to the surprise). Returns `{ replies }`, empty when nothing is suggested: an
 * explicit message is never sent (and costs no cap), and the person writes
 * their own (CLAUDE.md, "Sexual content").
 */
export const quickReplies = onCall({ ...CALLABLE, timeoutSeconds: 150 }, async (request) => {
  const uid = callerUid(request)
  const calendarId = idParam(request.data, 'calendarId')
  const dayId = idParam(request.data, 'dayId', DAY_ID)
  const messageId = request.data?.messageId == null ? null : idParam(request.data, 'messageId')
  const db = getFirestore()
  const calendar = await calendarOf(db, calendarId, uid, 'member')
  const text = await textToAnswer(calendar, dayId, messageId, uid)
  // Nothing to answer once the contacts are out: no call, and no cap taken.
  if (scrubContacts(text) === '' || isExplicit(text)) return { replies: [] }
  if ((await takeQuota(db, uid, 'replies', 1)) === 0) throw capReached()

  const partnerUid = (calendar.get('memberUids') ?? []).find((member) => member !== uid)
  const [hints, names] = await Promise.all([hintsOf(db, uid), displayNames([uid, partnerUid])])
  const client = anthropic({ timeout: 60_000, maxRetries: 1 })
  const replies = await aiCall('replies', () =>
    suggestReplies(client, { text, register: hints.register, replierName: names.get(uid), partnerName: names.get(partnerUid) }),
  )
  logger.info('Quick replies suggested', { calendarId, dayId, count: replies.length })
  return { replies }
})
