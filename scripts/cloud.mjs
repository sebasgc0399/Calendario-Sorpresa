// Shared by the scripts that talk to the cloud project. They read the same
// .env.local the app uses, plus the test accounts (see the README).
try {
  process.loadEnvFile(new URL('../.env.local', import.meta.url))
} catch (error) {
  if (error.code !== 'ENOENT') throw error
  console.error('Missing .env.local: create it as described in the README.')
  process.exit(1)
}

export function requireEnv(name) {
  const value = process.env[name]
  if (!value) {
    console.error(`Missing ${name} in .env.local (see the README).`)
    process.exit(1)
  }
  return value
}

export function firebaseConfig() {
  return {
    apiKey: requireEnv('VITE_FIREBASE_API_KEY'),
    authDomain: requireEnv('VITE_FIREBASE_AUTH_DOMAIN'),
    projectId: requireEnv('VITE_FIREBASE_PROJECT_ID'),
    appId: requireEnv('VITE_FIREBASE_APP_ID'),
  }
}

export const TEST_CALENDAR_ID = 'christmas-2026-test'
