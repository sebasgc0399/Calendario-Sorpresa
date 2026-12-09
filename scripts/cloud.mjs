// Shared by the scripts that talk to the cloud project. They read the Firebase
// web app config and the test accounts from .env.local (see the README).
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
    apiKey: requireEnv('FIREBASE_API_KEY'),
    authDomain: requireEnv('FIREBASE_AUTH_DOMAIN'),
    projectId: requireEnv('FIREBASE_PROJECT_ID'),
    appId: requireEnv('FIREBASE_APP_ID'),
  }
}

// The test builder builds this one for the test recipient.
export const TEST_CALENDAR_ID = 'christmas-2026-test'
// Only days 1 to TEST_LAST_SURPRISE_DAY of TEST_CALENDAR_ID hold a surprise;
// the later days stay empty on purpose, for the builder to fill.
export const TEST_LAST_SURPRISE_DAY = 24
// The same month with the roles swapped: the test recipient builds it for the test builder.
export const TEST_SWAPPED_CALENDAR_ID = 'christmas-2026-test-swapped'

// Only the scripts that touch Storage need the bucket: the web app config's
// storageBucket, saved as FIREBASE_STORAGE_BUCKET in .env.local.
export function storageBucket() {
  return `gs://${requireEnv('FIREBASE_STORAGE_BUCKET')}`
}

// These days of TEST_CALENDAR_ID hold a test photo instead of a written message:
// day 1 is open all month and day 24 stays locked until Christmas Eve, so
// check:lock can prove the Storage lock on both sides.
export const TEST_PHOTO_DAYS = [1, 24]
export const testPhotoPath = (day) =>
  `calendars/${TEST_CALENDAR_ID}/surprises/${String(day).padStart(2, '0')}/seed-photo.png`
