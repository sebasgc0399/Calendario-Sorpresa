// Cloud Functions of Calendario de Sorpresas.
//
// Push notices for the builder, sent when the recipient writes
// calendars/{calendarId}/opens/{dayId} (front B's contract):
//   - create: the recipient saw the surprise of that day ("seen");
//   - update of `reaction`: the recipient reacted with an emoji or a text.
// The rules already decide who may write opens/, so these only read and send.
// They send data-only messages to the Firebase Installation IDs in
// users/{builderUid}.fcmIds; the app builds the notification itself, and shows
// it only while that same user is signed in on the phone.
import { initializeApp } from 'firebase-admin/app'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import * as logger from 'firebase-functions/logger'
import { setGlobalOptions } from 'firebase-functions/v2'
import { onDocumentCreated, onDocumentUpdated } from 'firebase-functions/v2/firestore'

// The midnight judge of empty days (answer 29), every hour: see emptyDays.js.
export { judgeEmptyDays } from './emptyDays.js'

initializeApp()
// Two people use the app: a few instances are plenty and bound the cost.
setGlobalOptions({ maxInstances: 5 })

const OPENS_PATH = 'calendars/{calendarId}/opens/{dayId}'
// A text reaction has 100 to 200 characters; the notice shows its start.
const PREVIEW_LENGTH = 80
// FCM says these IDs will never work again, so they leave the user's list.
const GONE_ID_ERRORS = new Set(['messaging/installation-id-not-registered'])

export const noticeSeen = onDocumentCreated(OPENS_PATH, async (event) => {
  const { calendarId, dayId } = event.params
  await notifyBuilder(calendarId, dayId, 'seen', (number) => ({
    title: `Ya vio tu sorpresa del día ${number}`,
    body: null,
  }))
})

export const noticeReaction = onDocumentUpdated(OPENS_PATH, async (event) => {
  const before = event.data?.before.data()?.reaction
  const after = event.data?.after.data()?.reaction
  // Only a new reaction or a changed one: a write that keeps the same emoji or
  // text (only `at` moves) is not news.
  if (!after || (before && before.emoji === after.emoji && before.text === after.text)) return
  const { calendarId, dayId } = event.params
  await notifyBuilder(calendarId, dayId, 'reaction', (number) => ({
    title: `Reaccionó a tu sorpresa del día ${number}`,
    body: after.emoji ?? preview(after.text ?? ''),
  }))
})

/**
 * Sends one notice about a day to the calendar's builder. [describe] gets the
 * day number and returns the title and the body (null for the calendar title).
 */
async function notifyBuilder(calendarId, dayId, kind, describe) {
  const db = getFirestore()
  const calendarRef = db.doc(`calendars/${calendarId}`)
  const [calendar, day] = await Promise.all([calendarRef.get(), calendarRef.collection('days').doc(dayId).get()])
  const builderUid = calendar.get('builderUid')
  if (!builderUid) {
    logger.warn('No builder to notify', { calendarId, dayId, kind })
    return
  }
  const userRef = db.doc(`users/${builderUid}`)
  const fids = (await userRef.get()).get('fcmIds') ?? []
  if (fids.length === 0) return

  // Day ids are the zero-padded number ("07"); the day document has it too.
  const number = day.get('number') ?? Number.parseInt(dayId, 10)
  const { title, body } = describe(number)
  const response = await getMessaging().sendEachForMulticast({
    fids,
    // Data only, all strings: the app turns it into its own notification.
    data: {
      uid: builderUid,
      kind,
      calendarId,
      dayId,
      title,
      body: body ?? `«${calendar.get('title') || 'Tu calendario'}»`,
    },
    // High priority wakes the phone in Doze; the message always ends in a
    // visible notification, as FCM expects of high-priority messages.
    android: { priority: 'high' },
  })

  const gone = fids.filter((_, index) => GONE_ID_ERRORS.has(response.responses[index].error?.code))
  if (gone.length > 0) await userRef.update({ fcmIds: FieldValue.arrayRemove(...gone) })
  logger.info('Notice sent', { calendarId, dayId, kind, sent: response.successCount, failed: response.failureCount, removed: gone.length })
}

/** The first characters of a text reaction, cut between whole characters. */
function preview(text) {
  const characters = [...new Intl.Segmenter('es', { granularity: 'grapheme' }).segment(text)].map(({ segment }) => segment)
  return characters.length <= PREVIEW_LENGTH ? text : `${characters.slice(0, PREVIEW_LENGTH - 1).join('').trimEnd()}…`
}
