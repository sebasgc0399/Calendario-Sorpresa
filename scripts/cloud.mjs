// Shared by the scripts that talk to the cloud project. They read the Firebase
// web app config and the test accounts from .env.local (see the README).
import { randomInt } from 'node:crypto'
import { signInWithEmailAndPassword, signOut } from 'firebase/auth'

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

// The app names a calendar `<yyyy>-<MM>-<builderUid>`: one per builder per month
// (the UX block's month rule). The test calendars follow it, so the app finds
// them and plans no second December: the test builder builds
// testCalendarId(builderUid) for the test recipient, and the test recipient
// builds testCalendarId(recipientUid), the same month with the roles swapped.
export const TEST_MONTH = '2026-12'
export const testCalendarId = (builderUid) => `${TEST_MONTH}-${builderUid}`
// Only days 1 to TEST_LAST_SURPRISE_DAY of the test builder's calendar hold a
// surprise; the later days stay empty on purpose, for the builder to fill.
export const TEST_LAST_SURPRISE_DAY = 24

// Only the scripts that touch Storage need the bucket: the web app config's
// storageBucket, saved as FIREBASE_STORAGE_BUCKET in .env.local.
export function storageBucket() {
  return `gs://${requireEnv('FIREBASE_STORAGE_BUCKET')}`
}

// This day of the test builder's calendar holds a test photo instead of a
// written message, locked until Christmas Eve, so check:lock can prove the
// Storage lock before a date. After a date, check:lock reads the file of any
// unlocked day: the calendar is born the day the seed first runs, so no fixed
// early day is sure to hold one.
export const TEST_PHOTO_DAYS = [24]
export const testPhotoPath = (calendarId, day) =>
  `calendars/${calendarId}/surprises/${String(day).padStart(2, '0')}/seed-photo.png`

// The two test accounts as a couple: the test builder invites, the test recipient joins.
export const TEST_COUPLE_ID = 'test-couple'
// Each member's own birthday, in couples/{id}.birthdays (java.time.MonthDay text):
// the test builder plays the developer, born on 3 November.
export const TEST_BUILDER_BIRTHDAY = '--11-03'
export const TEST_RECIPIENT_BIRTHDAY = '--04-07'
// The couple's anniversaries: 0 to 2, distinct and ascending.
export const TEST_ANNIVERSARIES = ['--07-09', '--12-04']

// An invite code, as the app makes one: 8 characters of Crockford's base32
// (no I, L, O or U), 40 random bits.
const INVITE_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'
export function newInviteCode() {
  return Array.from({ length: 8 }, () => INVITE_ALPHABET[randomInt(INVITE_ALPHABET.length)]).join('')
}

// The invite's inviterName, as the rules require it: the token's name, or its
// email when it has none (the Email/Password test accounts have no name).
export function inviterName(auth) {
  return auth.currentUser.displayName ?? auth.currentUser.email
}
// Christmas counts down to the 24th, like CHRISTMAS_DATE in the app (confirmed
// by the user: "El 24").
export const CHRISTMAS_DAY = 24

// Signs in as a test account, 'TEST_BUILDER' or 'TEST_RECIPIENT', and returns its uid.
export async function signInAs(auth, account) {
  await signOut(auth)
  const { user } = await signInWithEmailAndPassword(
    auth,
    requireEnv(`${account}_EMAIL`),
    requireEnv(`${account}_PASSWORD`),
  )
  return user.uid
}
