import { FirebaseError } from 'firebase/app'
import { AuthErrorCodes, GoogleAuthProvider, signInWithPopup } from 'firebase/auth'
import { useState } from 'react'
import { auth } from '../../lib/firebase'
import { TestAccountForm } from './TestAccountForm'

// The two real users sign in with Google. There is no sign-up screen: the
// rules decide what each signed-in user can see.
export function LoginScreen() {
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function signInWithGoogle() {
    setBusy(true)
    setError(null)
    try {
      await signInWithPopup(auth, new GoogleAuthProvider())
    } catch (caught) {
      setError(googleErrorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="login">
      <h1>Calendario de Sorpresas</h1>
      <button type="button" className="login__google" onClick={signInWithGoogle} disabled={busy}>
        {busy ? 'Entrando…' : 'Entrar con Google'}
      </button>
      {error && <p role="alert">{error}</p>}
      {import.meta.env.DEV && <TestAccountForm />}
    </main>
  )
}

// Closing the Google window is not an error worth showing.
function googleErrorMessage(caught: unknown): string | null {
  if (!(caught instanceof FirebaseError)) return 'No se pudo entrar con Google. Inténtalo de nuevo.'
  switch (caught.code) {
    case AuthErrorCodes.POPUP_CLOSED_BY_USER:
    case AuthErrorCodes.EXPIRED_POPUP_REQUEST:
      return null
    case AuthErrorCodes.POPUP_BLOCKED:
      return 'El navegador bloqueó la ventana de Google. Permite las ventanas emergentes e inténtalo de nuevo.'
    default:
      return 'No se pudo entrar con Google. Inténtalo de nuevo.'
  }
}
