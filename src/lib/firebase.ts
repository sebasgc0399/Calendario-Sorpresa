import { initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import { getFirestore } from 'firebase/firestore'

// The app always talks to the cloud project. Its web config comes from
// .env.local (see the README); it is public by design, the rules protect the data.
const config = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
}

const missing = Object.entries(config)
  .filter(([, value]) => !value)
  .map(([key]) => key)
if (missing.length > 0) {
  throw new Error(`Missing Firebase config (${missing.join(', ')}): create .env.local as described in the README.`)
}

const app = initializeApp(config)

export const auth = getAuth(app)
export const db = getFirestore(app)
