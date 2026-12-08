import { initializeApp } from 'firebase/app'
import { connectAuthEmulator, getAuth } from 'firebase/auth'
import { connectFirestoreEmulator, getFirestore } from 'firebase/firestore'

// In development the app talks to the local emulators (`npm run emulators`) with
// a demo-* project, which only exists there, so its config is not a secret.
// A production build reads the real project's web config from
// .env.production.local (see the README).
const useEmulators = import.meta.env.DEV

const app = initializeApp(
  useEmulators
    ? { apiKey: 'demo-api-key', projectId: 'demo-calendario-sorpresas' }
    : {
        apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
        authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
        projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
        appId: import.meta.env.VITE_FIREBASE_APP_ID,
      },
)

export const auth = getAuth(app)
export const db = getFirestore(app)

if (useEmulators) {
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true })
  connectFirestoreEmulator(db, '127.0.0.1', 8080)
}
