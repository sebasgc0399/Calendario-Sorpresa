import { LoginScreen } from './features/auth/LoginScreen'
import { useAuthUser } from './features/auth/useAuthUser'
import { CalendarScreen } from './features/calendar/CalendarScreen'

export default function App() {
  const session = useAuthUser()

  if (session.status === 'loading') return <p className="status">Cargando…</p>
  if (session.status === 'signedOut') return <LoginScreen />
  return <CalendarScreen user={session.user} />
}
