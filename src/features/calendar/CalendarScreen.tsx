import { signOut, type User } from 'firebase/auth'
import { useEffect, useState } from 'react'
import { auth } from '../../lib/firebase'
import { SurpriseDialog } from '../surprises/SurpriseDialog'
import { loadFirstCalendar, type LoadedCalendar } from './calendarApi'
import type { CalendarDay } from './types'

type ScreenState = { status: 'loading' } | { status: 'error' } | { status: 'ready'; loaded: LoadedCalendar | null }

const formatDay = new Intl.DateTimeFormat('es', { day: 'numeric', month: 'long' })

export function CalendarScreen({ user }: { user: User }) {
  const [state, setState] = useState<ScreenState>({ status: 'loading' })
  const [openDay, setOpenDay] = useState<CalendarDay | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  // Taken once per visit; a ticking clock (countdown) belongs to front A.
  const [now] = useState(() => new Date())

  useEffect(() => {
    let active = true
    loadFirstCalendar(user.uid).then(
      (loaded) => {
        if (active) setState({ status: 'ready', loaded })
      },
      () => {
        if (active) setState({ status: 'error' })
      },
    )
    return () => {
      active = false
    }
  }, [user.uid])

  const header = (title: string) => (
    <header className="calendar__header">
      <h1>{title}</h1>
      <button type="button" className="link" onClick={() => signOut(auth)}>
        Salir
      </button>
    </header>
  )

  if (state.status === 'loading') return <p className="status">Cargando…</p>
  if (state.status === 'error') return <p className="status">No se pudo cargar el calendario.</p>
  if (!state.loaded) {
    return (
      <main className="calendar">
        {header('Calendario de Sorpresas')}
        <p className="status">Todavía no hay ningún calendario.</p>
      </main>
    )
  }

  const { calendar, days } = state.loaded
  const isBuilder = calendar.builderUid === user.uid

  function handleDayClick(day: CalendarDay) {
    // This check only drives the UI; the real lock lives in firestore.rules.
    if (isBuilder || day.unlockAt <= now) {
      setNotice(null)
      setOpenDay(day)
    } else {
      setNotice(`El día ${day.number} se abre el ${formatDay.format(day.unlockAt)}.`)
    }
  }

  return (
    <main className="calendar">
      {header(calendar.title)}
      {isBuilder && <p className="calendar__hint">Tú armas este calendario: puedes ver todos los días.</p>}
      <ol className="calendar__grid">
        {days.map((day) => {
          const locked = !isBuilder && day.unlockAt > now
          return (
            <li key={day.id}>
              <button
                type="button"
                className={locked ? 'day day--locked' : 'day'}
                aria-label={locked ? `Día ${day.number}, cerrado` : `Día ${day.number}`}
                onClick={() => handleDayClick(day)}
              >
                <span className="day__number">{day.number}</span>
                {locked && <span aria-hidden="true">🔒</span>}
              </button>
            </li>
          )
        })}
      </ol>
      {notice && (
        <p className="calendar__notice" role="status">
          {notice}
        </p>
      )}
      {openDay && (
        <SurpriseDialog
          calendarId={calendar.id}
          dayId={openDay.id}
          dayNumber={openDay.number}
          onClose={() => setOpenDay(null)}
        />
      )}
    </main>
  )
}
