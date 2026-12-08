import { FirestoreError, doc, getDoc } from 'firebase/firestore'
import { db } from '../../lib/firebase'

export interface Surprise {
  type: 'message'
  title: string
  body: string
}

export type SurpriseResult = { status: 'ready'; surprise: Surprise } | { status: 'locked' }

// The server decides whether a day is open: a read before its unlockAt is
// rejected by the rules, even if the device clock says otherwise.
export async function fetchSurprise(calendarId: string, dayId: string): Promise<SurpriseResult> {
  try {
    const snapshot = await getDoc(doc(db, 'calendars', calendarId, 'surprises', dayId))
    if (!snapshot.exists()) throw new Error(`Surprise ${calendarId}/${dayId} not found`)
    const data = snapshot.data()
    return { status: 'ready', surprise: { type: data.type, title: data.title, body: data.body } }
  } catch (error) {
    if (error instanceof FirestoreError && error.code === 'permission-denied') return { status: 'locked' }
    throw error
  }
}
