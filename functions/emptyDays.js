// The midnight judge of empty days, run every hour (requirement 10, answers 29,
// 44 and 45): "Si llegan las 12 y el día está vacío se acumulan "X" al tener 3
// automáticamente deberá pagar a la cuenta del otro cierta cantidad."
//
// A day whose unlockAt has passed with no filled surprise (none at all, or one
// the roulette drew but nobody filled: answers 15, 22 and 29) is empty for good:
// in one transaction it gets emptyAt, its builder gets one more X on the couple
// (xCounts), and every third X opens the builder's debt or adds the couple's
// debtAmount to the one still open ("se van sumando"). Then the recipient is
// told, so they do not wait for that day's gift ("ese día queda vacío para
// siempre y se le envía una notificación al receptor").
//
// Answer 58, "A": the first month is a grace month. In a calendar created less
// than 15 days before its month, or once its month began, an empty day is still
// marked and its recipient told, but its builder gets no X ([isGraceMonth]). The
// day also gets grace: true, so the app can say it cost no X: the phone cannot
// read the calendar's createTime, and its createdAt field is not reliable.
//
// Running it again changes nothing: a day with emptyAt is never judged twice.
// firestore.rules keep the rest: a surprise is created or filled only before its
// day's midnight, and nobody but this job writes emptyAt, xCounts or debts (the
// creditor's "Ya me pagó" aside).
import { Timestamp, FieldValue, getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import * as logger from 'firebase-functions/logger'
import { onSchedule } from 'firebase-functions/v2/scheduler'
import { localDate, zoneOrDefault } from './aiModel.js'

const HOUR_MS = 60 * 60 * 1000
const DAY_MS = 24 * HOUR_MS

/** Answer 58: a calendar created less than this many days before its month has a grace month. */
export const GRACE_DAYS = 15
/** How many X open a debt, and how many more add the amount to it again. */
export const X_FOR_DEBT = 3
/**
 * How far back a run looks. A run that fails leaves its days to the next ones
 * within this window; a longer outage forgives them.
 */
export const LOOKBACK_MS = 48 * HOUR_MS
/** Every day of a calendar's month lies within this distance of its targetDate. */
const MONTH_MS = 32 * DAY_MS
// FCM says these IDs will never work again, so they leave the user's list.
const GONE_ID_ERRORS = new Set(['messaging/installation-id-not-registered'])
const pesos = new Intl.NumberFormat('es-CO')

/**
 * Whether a day is due to be judged empty at [now]: its unlockAt has passed,
 * it is not marked empty yet, and the day ([createdAt]) or else its calendar
 * ([calendarCreatedAt]) existed before that midnight. A day written after its
 * midnight in a calendar that already existed is a missing day the app
 * repaired: the rules refuse it a surprise, so it is due too ([isLate]). The
 * days before a calendar's creation are never due. Whether it has a surprise
 * is read apart. Times are milliseconds; [emptyAt] is anything, or nothing.
 */
export function isDue({ unlockAt, createdAt, emptyAt, calendarCreatedAt }, now) {
  return !emptyAt && unlockAt <= now && (createdAt < unlockAt || calendarCreatedAt < unlockAt)
}

/**
 * Whether a day document was written after its midnight. Such a day is
 * judged as a grace day: its builder never had it to fill, so it costs no X.
 */
export function isLate({ unlockAt, createdAt }) {
  return createdAt >= unlockAt
}

/**
 * Whether a calendar document's data marks a scratch calendar: `scratch: true`,
 * as the rules read it (firestore.rules lets only such a calendar be deleted).
 */
export function isScratch(calendar) {
  return calendar?.scratch === true
}

/** The types the roulette draws whose content is a file: a photo, a video or an audio. */
const MEDIA_TYPES = new Set(['photo', 'video', 'audio'])
const TEXT_TYPES = new Set(['message', 'voucher', 'challenge'])

/** A surprise's file, as the app reads it: both a path and a content type. */
function hasFile(media) {
  return typeof media?.path === 'string' && typeof media?.contentType === 'string'
}

/**
 * Whether a surprise document ([surprise], its data, or nothing) holds content:
 * the app's test (Surprise.isFilled, front B), the one that lets the recipient's
 * dialog show the day and mark it seen. A photo surprise needs a photo (in
 * photos, or in media when written before photos existed), a video or an audio
 * its file, and the rest a body that is not blank. A type the app does not know
 * is never filled.
 */
export function isFilled(surprise) {
  const type = surprise?.type
  if (type === 'photo') {
    const photos = Array.isArray(surprise.photos) ? surprise.photos.filter((photo) => typeof photo === 'string') : []
    return photos.length > 0 || hasFile(surprise.media)
  }
  if (MEDIA_TYPES.has(type)) return hasFile(surprise.media)
  if (TEXT_TYPES.has(type)) return typeof surprise.body === 'string' && surprise.body.trim() !== ''
  return false
}

/**
 * One more X for [uid] on a couple's ledger (`xCounts`, `debts`,
 * `debtAmount`). Returns the new X count and, when this X is a third one, the
 * builder's debt after it: a new debt of `debtAmount` since [now] (null amount
 * while none is set), or the open one with `debtAmount` added. A debt opened
 * without an amount takes `debtAmount` for every three X once one is set, as
 * the app counts it.
 */
export function addX({ xCounts = {}, debts = {}, debtAmount = null } = {}, uid, now) {
  const before = Number.isInteger(xCounts[uid]) ? xCounts[uid] : 0
  const x = before + 1
  if (x % X_FOR_DEBT !== 0) return { x, debt: null }
  const amount = Number.isInteger(debtAmount) ? debtAmount : null
  const open = debts[uid]
  if (!open) return { x, debt: { amount, since: now } }
  if (open.amount == null) return { x, debt: { ...open, amount: amount == null ? null : amount * (x / X_FOR_DEBT) } }
  return { x, debt: { ...open, amount: open.amount + (amount ?? 0) } }
}

/** "$50.000", the way the couple writes pesos (as the app does). */
export function formatPesos(amount) {
  return `$${pesos.format(amount)}`
}

/**
 * The recipient's notice for an empty day: [x] is the builder's X count after
 * it (null when the calendar has no couple, or in a grace month), and [debt]
 * the builder's debt when this X opened or grew it.
 */
export function emptyDayNotice({ number, x, debt }) {
  const title = `El día ${number} quedó vacío`
  if (x == null) return { title, body: 'Tu pareja no lo armó a tiempo: no esperes sorpresa ese día.' }
  const owed = debt ? ` y ya te debe ${debt.amount == null ? 'el monto de la tercera X' : formatPesos(debt.amount)}` : ''
  return { title, body: `Tu pareja no lo armó a tiempo: suma una X (lleva ${x})${owed}. No esperes sorpresa ese día.` }
}

/** The offset of [timeZone] from UTC at [millis], in milliseconds. */
function zoneOffset(millis, timeZone) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-US', {
      timeZone,
      hourCycle: 'h23',
      year: 'numeric',
      month: 'numeric',
      day: 'numeric',
      hour: 'numeric',
      minute: 'numeric',
      second: 'numeric',
    })
      .formatToParts(millis)
      .filter(({ type }) => type !== 'literal')
      .map(({ type, value }) => [type, Number(value)]),
  )
  const wall = Date.UTC(parts.year, parts.month - 1, parts.day, parts.hour, parts.minute, parts.second)
  return wall - Math.floor(millis / 1000) * 1000
}

/** 00:00 of the date [year]-[month]-[day] in [timeZone], in milliseconds; the day may run over, as in Date.UTC. */
function localMidnight(year, month, day, timeZone) {
  const wall = Date.UTC(year, month - 1, day)
  // The offset at the first guess may differ from the one at midnight across a
  // daylight saving change; the second read uses the one at midnight.
  return wall - zoneOffset(wall - zoneOffset(wall, timeZone), timeZone)
}

/**
 * Answer 58: whether a calendar's month is a grace month, its empty days adding
 * no X: the calendar was created ([createdAt]) less than GRACE_DAYS days before
 * 00:00 of the first day of its month, or once that month began. Its month is
 * the one of its [targetDate] in its [timeZone] (Bogotá's when it has none, or
 * one unknown here, as ai.js reads it). Times are milliseconds. Exactly
 * GRACE_DAYS days before is in time: no grace.
 */
export function isGraceMonth({ targetDate, timeZone, createdAt }) {
  const zone = zoneOrDefault(timeZone)
  const [year, month] = localDate(targetDate, zone).split('-').map(Number)
  return createdAt > localMidnight(year, month, 1 - GRACE_DAYS, zone)
}

/**
 * What [isGraceMonth] reads, from a calendar document snapshot. Its creation
 * time is the document's createTime, which only the server sets: the rules let
 * the builder write the calendar's own `createdAt` field, so a later one would
 * buy a grace month. In the app both are the same instant (CalendarCreation.kt).
 */
function monthOf(calendar) {
  return {
    targetDate: calendar.get('targetDate')?.toMillis(),
    timeZone: calendar.get('timeZone'),
    createdAt: calendar.createTime.toMillis(),
  }
}

/** The times [isDue] reads, from a day document snapshot and its calendar's. */
function dayTimes(day, calendar) {
  return {
    unlockAt: day.get('unlockAt')?.toMillis(),
    createdAt: day.createTime.toMillis(),
    emptyAt: day.get('emptyAt'),
    calendarCreatedAt: calendar.createTime.toMillis(),
  }
}

/**
 * Judges every day due at [now] (a Timestamp): the calendars whose month is
 * near, scratch ones aside ([isScratch]), their days unlocked within
 * LOOKBACK_MS, oldest first, each in its own transaction. A day that fails is
 * logged and left to the next run.
 */
export async function judgeDueDays(now = Timestamp.now()) {
  const db = getFirestore()
  const nowMs = now.toMillis()
  const calendars = await db.collection('calendars')
    .where('targetDate', '>', Timestamp.fromMillis(nowMs - LOOKBACK_MS - MONTH_MS))
    .where('targetDate', '<', Timestamp.fromMillis(nowMs + MONTH_MS))
    .get()
  const due = []
  for (const calendar of calendars.docs) {
    // A scratch calendar (`npm run check:lock`'s) is no one's real calendar: its
    // builder gets no X for it.
    if (isScratch(calendar.data())) continue
    const days = await calendar.ref.collection('days')
      .where('unlockAt', '>', Timestamp.fromMillis(nowMs - LOOKBACK_MS))
      .where('unlockAt', '<=', now)
      .get()
    for (const day of days.docs) {
      if (isDue(dayTimes(day, calendar), nowMs)) due.push({ calendar, day })
    }
  }
  due.sort((a, b) => a.day.get('unlockAt').toMillis() - b.day.get('unlockAt').toMillis())

  let judged = 0
  let failed = 0
  for (const { calendar, day } of due) {
    let outcome
    try {
      outcome = await judgeDay(db, calendar, day.ref, now)
    } catch (error) {
      failed++
      logger.error('Could not judge a day', { calendarId: calendar.id, dayId: day.id, error: error.message })
      continue
    }
    if (!outcome) continue
    judged++
    try {
      await notifyRecipient(db, calendar, day.id, outcome)
    } catch (error) {
      logger.error('Could not send the empty-day notice', { calendarId: calendar.id, dayId: day.id, error: error.message })
    }
  }
  logger.info('Empty days judged', { calendars: calendars.size, due: due.length, judged, failed })
}

/**
 * In one transaction, reads the day, its surprise and the couple again, and,
 * when the day is still due and its surprise is still missing or unfilled
 * ([isFilled]), marks it empty and adds the X (and the debt), unless the
 * calendar's month is a grace month ([isGraceMonth]) or the day was written
 * after its midnight ([isLate]): those are grace days. An unfilled surprise
 * document stays as it is: the rules refuse to fill it after the day's
 * midnight. Returns what the notice needs, or null when nothing changed.
 */
export async function judgeDay(db, calendar, dayRef, now) {
  const builderUid = calendar.get('builderUid')
  const coupleId = calendar.get('coupleId')
  const grace = isGraceMonth(monthOf(calendar))
  const refs = [dayRef, calendar.ref.collection('surprises').doc(dayRef.id)]
  // A calendar written before couples has no couple, so no ledger: its empty
  // days are still marked, without an X. Nor does a grace month need it.
  const coupleRef = !grace && coupleId && builderUid ? db.collection('couples').doc(coupleId) : null
  if (coupleRef) refs.push(coupleRef)
  return db.runTransaction(async (transaction) => {
    const [day, surprise, couple] = await transaction.getAll(...refs)
    if (!day.exists || isFilled(surprise.data())) return null
    const times = dayTimes(day, calendar)
    if (!isDue(times, now.toMillis())) return null
    const number = day.get('number') ?? Number.parseInt(day.id, 10)
    const late = isLate(times)
    transaction.update(dayRef, grace || late ? { emptyAt: now, grace: true } : { emptyAt: now })
    if (grace || late) {
      const reason = late ? 'An empty day written after its midnight: no X' : 'An empty day in a grace month: no X'
      logger.info(reason, { calendarId: calendar.id, dayId: day.id })
      return { number, x: null, debt: null }
    }
    if (!couple?.exists) {
      logger.warn('An empty day without a couple: no X', { calendarId: calendar.id, dayId: day.id })
      return { number, x: null, debt: null }
    }
    const { x, debt } = addX(couple.data(), builderUid, now)
    // Firebase Auth uids hold no dots, so "xCounts.<uid>" names one map entry.
    transaction.update(coupleRef, {
      [`xCounts.${builderUid}`]: x,
      ...(debt ? { [`debts.${builderUid}`]: debt } : {}),
    })
    return { number, x, debt }
  })
}

/**
 * Tells the calendar's recipient that the day is empty and its builder got an
 * X, with the same data-only message as the builder's notices (index.js): the
 * app builds the notification, and shows it only to that same signed-in user.
 */
async function notifyRecipient(db, calendar, dayId, outcome) {
  const recipientUid = calendar.get('recipientUid')
  if (!recipientUid) return
  const userRef = db.doc(`users/${recipientUid}`)
  const fids = (await userRef.get()).get('fcmIds') ?? []
  if (fids.length === 0) return
  const { title, body } = emptyDayNotice(outcome)
  const response = await getMessaging().sendEachForMulticast({
    fids,
    data: { uid: recipientUid, kind: 'empty', calendarId: calendar.id, dayId, title, body },
    android: { priority: 'high' },
  })
  const gone = fids.filter((_, index) => GONE_ID_ERRORS.has(response.responses[index].error?.code))
  if (gone.length > 0) await userRef.update({ fcmIds: FieldValue.arrayRemove(...gone) })
  logger.info('Empty-day notice sent', {
    calendarId: calendar.id,
    dayId,
    sent: response.successCount,
    failed: response.failureCount,
    removed: gone.length,
  })
}

// Minute 1 of every hour: each day opens at midnight in its calendar's zone, so
// a day left empty is judged within the hour. One instance is enough, and a
// failed run is not retried: the next one catches its days.
export const judgeEmptyDays = onSchedule({ schedule: '1 * * * *', maxInstances: 1 }, async () => {
  await judgeDueDays()
})
