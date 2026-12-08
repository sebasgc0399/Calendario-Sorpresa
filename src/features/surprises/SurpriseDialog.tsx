import { useEffect, useRef, useState } from 'react'
import { fetchSurprise, type SurpriseResult } from './surpriseApi'

type DialogState = { status: 'loading' } | { status: 'error' } | SurpriseResult

interface SurpriseDialogProps {
  calendarId: string
  dayId: string
  dayNumber: number
  onClose: () => void
}

export function SurpriseDialog({ calendarId, dayId, dayNumber, onClose }: SurpriseDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [state, setState] = useState<DialogState>({ status: 'loading' })

  useEffect(() => {
    dialogRef.current?.showModal()
  }, [])

  useEffect(() => {
    let active = true
    fetchSurprise(calendarId, dayId).then(
      (result) => {
        if (active) setState(result)
      },
      () => {
        if (active) setState({ status: 'error' })
      },
    )
    return () => {
      active = false
    }
  }, [calendarId, dayId])

  return (
    <dialog ref={dialogRef} className="surprise" onClose={onClose}>
      <p className="surprise__day">Día {dayNumber}</p>
      {state.status === 'loading' && <p>Abriendo…</p>}
      {state.status === 'error' && <p>No se pudo abrir la sorpresa. Inténtalo de nuevo.</p>}
      {state.status === 'locked' && <p>Todavía no. Esta sorpresa aún está cerrada.</p>}
      {state.status === 'ready' && (
        <>
          <h2>{state.surprise.title}</h2>
          <p>{state.surprise.body}</p>
        </>
      )}
      <form method="dialog">
        <button type="submit">Cerrar</button>
      </form>
    </dialog>
  )
}
