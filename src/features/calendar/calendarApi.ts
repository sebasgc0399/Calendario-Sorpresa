import { collection, getDocs, orderBy, query, where, type Timestamp } from 'firebase/firestore'
import { db } from '../../lib/firebase'
import type { Calendar, CalendarDay } from './types'

export interface LoadedCalendar {
  calendar: Calendar
  days: CalendarDay[]
}

// The skeleton shows a single calendar: the first one the user belongs to.
export async function loadFirstCalendar(uid: string): Promise<LoadedCalendar | null> {
  const calendars = await getDocs(query(collection(db, 'calendars'), where('memberUids', 'array-contains', uid)))
  const first = calendars.docs[0]
  if (!first) return null

  const data = first.data()
  const calendar: Calendar = {
    id: first.id,
    title: data.title,
    occasion: data.occasion,
    builderUid: data.builderUid,
    recipientUid: data.recipientUid,
  }

  const days = await getDocs(query(collection(db, 'calendars', first.id, 'days'), orderBy('number')))
  return {
    calendar,
    days: days.docs.map((day) => ({
      id: day.id,
      number: day.data().number,
      unlockAt: (day.data().unlockAt as Timestamp).toDate(),
    })),
  }
}
