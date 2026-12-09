// Cloud Functions of Calendario de Sorpresas.
//
// Push notices between the two members (front B's contract):
//   - create of calendars/{calendarId}/opens/{dayId}: the recipient saw the
//     surprise of that day ("seen"), sent to the builder;
//   - create of calendars/{calendarId}/opens/{dayId}/messages/{messageId}: a new
//     message in the day's conversation, sent to the member who did not write it.
// The rules already decide who may write there, so these only read and send.
// They send data-only messages to the Firebase Installation IDs in
// users/{uid}.fcmIds; the app builds the notification itself, and shows it only
// while that same user is signed in on the phone.
import { initializeApp } from 'firebase-admin/app'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import * as logger from 'firebase-functions/logger'
import { setGlobalOptions } from 'firebase-functions/v2'
import { onDocumentCreated } from 'firebase-functions/v2/firestore'

// The midnight judge of empty days (answer 29), every hour: see emptyDays.js.
export { judgeEmptyDays } from './emptyDays.js'
// The AI, points 1, 3 and 4 of CLAUDE.md (callables, with the key in Secret
// Manager): see ai.js.
export { otherIdeas, prepareIdeas, quickReplies } from './ai.js'

initializeApp()
// Two people use the app: a few instances are plenty and bound the cost.
setGlobalOptions({ maxInstances: 5 })

const OPENS_PATH = 'calendars/{calendarId}/opens/{dayId}'
const MESSAGES_PATH = 'calendars/{calendarId}/opens/{dayId}/messages/{messageId}'
// A message has up to 1000 characters; the notice shows its start.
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

// Replaces noticeReaction: the emoji or text reaction on opens/{dayId} gave way
// to the day's conversation. Messages are never changed, so only a create is news.
export const noticeMessage = onDocumentCreated(MESSAGES_PATH, async (event) => {
  const message = event.data?.data()
  if (!message) return
  const { calendarId, dayId } = event.params
  await notifyMember(
    calendarId,
    dayId,
    'message',
    (calendar) => otherMember(calendar, message.authorUid),
    (number) => ({
      title: `Nuevo mensaje del día ${number}`,
      body: preview(message.text ?? ''),
    }),
  )
})

/** The member of the calendar who is not [uid], or null when [uid] is neither. */
function otherMember(calendar, uid) {
  const builderUid = calendar.get('builderUid')
  const recipientUid = calendar.get('recipientUid')
  if (uid === builderUid) return recipientUid
  if (uid === recipientUid) return builderUid
  return null
}

/** Sends one notice about a day to the calendar's builder; see notifyMember. */
async function notifyBuilder(calendarId, dayId, kind, describe) {
  await notifyMember(calendarId, dayId, kind, (calendar) => calendar.get('builderUid'), describe)
}

/**
 * Sends one notice about a day to the member [pickUid] chooses from the
 * calendar document. [describe] gets the day number and returns the title and
 * the body (null for the calendar title).
 */
async function notifyMember(calendarId, dayId, kind, pickUid, describe) {
  const db = getFirestore()
  const calendarRef = db.doc(`calendars/${calendarId}`)
  const [calendar, day] = await Promise.all([calendarRef.get(), calendarRef.collection('days').doc(dayId).get()])
  const uid = calendar.exists ? pickUid(calendar) : null
  if (!uid) {
    logger.warn('Nobody to notify', { calendarId, dayId, kind })
    return
  }
  const userRef = db.doc(`users/${uid}`)
  const fids = (await userRef.get()).get('fcmIds') ?? []
  if (fids.length === 0) return

  // Day ids are the zero-padded number ("07"); the day document has it too.
  const number = day.get('number') ?? Number.parseInt(dayId, 10)
  const { title, body } = describe(number)
  const response = await getMessaging().sendEachForMulticast({
    fids,
    // Data only, all strings: the app turns it into its own notification.
    data: {
      uid,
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

/** The first characters of a message, cut between whole characters. */
function preview(text) {
  const characters = [...new Intl.Segmenter('es', { granularity: 'grapheme' }).segment(text)].map(({ segment }) => segment)
  return characters.length <= PREVIEW_LENGTH ? text : `${characters.slice(0, PREVIEW_LENGTH - 1).join('').trimEnd()}…`
}
