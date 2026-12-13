// Pairs the two test accounts in TEST_COUPLE_ID and loads two test Christmas
// calendars for the whole December 2026 into the cloud Firestore, one in each
// direction, named as the app names them (testCalendarId: the month and the
// builder's uid): the test builder builds TEST_CALENDAR_ID for the test
// recipient, and the test recipient builds TEST_SWAPPED_CALENDAR_ID for the test builder.
// It signs in as each account and goes through the security rules like the app
// does, so it needs no admin credentials. Running it again overwrites what it
// wrote and leaves the couple as it is, except that it settles the test
// accounts' open debts ("Ya me pagó"); each test surprise of a day still ahead
// is deleted and written again, because the rules keep a stored type and freeze
// a seen surprise. A day already past stays as it is: the rules let no day get a
// surprise after its midnight, nor move or delete it, nor delete its surprise.
// Each test surprise opens at its day's unlockAt, as the rules require.
// TEST_PHOTO_DAYS of TEST_CALENDAR_ID get a test photo in Storage, and a few
// days get an album, an audio or a video (testMedia, below).
import { readFileSync } from 'node:fs'
import { deleteApp, initializeApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import {
  Timestamp,
  arrayUnion,
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore'
import { getMetadata, getStorage, ref as storageRef, uploadBytes } from 'firebase/storage'
import {
  CHRISTMAS_DAY,
  TEST_ANNIVERSARIES,
  TEST_BUILDER_BIRTHDAY,
  TEST_COUPLE_ID,
  TEST_LAST_SURPRISE_DAY,
  TEST_PHOTO_DAYS,
  TEST_RECIPIENT_BIRTHDAY,
  firebaseConfig,
  inviterName,
  newInviteCode,
  signInAs,
  storageBucket,
  testCalendarId,
  testPhotoPath,
} from './cloud.mjs'

const YEAR = 2026
const MONTH = 11 // December, zero-based like Date.
const DAYS_IN_MONTH = new Date(YEAR, MONTH + 1, 0).getDate()
// Each day unlocks at local midnight of the machine that runs the seed, so the
// calendars store that machine's zone with them.
const TIME_ZONE = Intl.DateTimeFormat().resolvedOptions().timeZone
// A 64x64 PNG in the app's brand color (#B3123A).
const TEST_PHOTO = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAIAAAAlC+aJAAAAT0lEQVR42u3PQQkAAAgEsMtgHGtb0Ai+hcEKLFP9WgQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQELgtJZPDibSgqywAAAABJRU5ErkJggg==',
  'base64',
)
// The files in scripts/fixtures, made from ffmpeg's test patterns: five
// 640x480 JPEG photos, a 12-second AAC audio of three tones, and a 6-second
// portrait MP4 video with sound.
const fixture = (name) => readFileSync(new URL(`./fixtures/${name}`, import.meta.url))
const ALBUM_PHOTOS = [1, 2, 3, 4, 5].map((number) => fixture(`test-photo-${number}.jpg`))
const TEST_AUDIO = fixture('test-audio.m4a')
const TEST_VIDEO = fixture('test-video.mp4')

const app = initializeApp(firebaseConfig())
const auth = getAuth(app)
const db = getFirestore(app)
const storage = getStorage(app, storageBucket())

// The test calendars are named by their builders' uids, so the seed learns both
// uids first.
const recipientUid = await signInAs(auth, 'TEST_RECIPIENT')
const builderUid = await signInAs(auth, 'TEST_BUILDER')
const TEST_CALENDAR_ID = testCalendarId(builderUid)
const TEST_SWAPPED_CALENDAR_ID = testCalendarId(recipientUid)

// Pairs the test accounts the way the app does (the UX block, U3): the test
// builder, signed in, creates the couple and an invite code in one batch, and
// the test recipient reads the invite by its code and joins in one batch that
// deletes it. Each writes their own email (memberEmails) and birthday on the
// way. A couple left with one member gets a new code first. A couple that is
// already complete stays, and gets whatever email, birthday or anniversaries it lacks.
async function pairTestAccounts(builderUid, recipientUid) {
  const coupleRef = doc(db, 'couples', TEST_COUPLE_ID)
  const builderCouples = await getDocs(
    query(collection(db, 'couples'), where('memberUids', 'array-contains', builderUid)),
  )
  const couple = builderCouples.docs.find((found) => found.id === TEST_COUPLE_ID)?.data()
  if (!couple?.memberUids.includes(recipientUid)) {
    const code = newInviteCode()
    const batch = writeBatch(db)
    if (!couple) {
      batch.set(coupleRef, {
        memberUids: [builderUid],
        createdBy: builderUid,
        createdAt: serverTimestamp(),
        memberEmails: { [builderUid]: auth.currentUser.email },
        birthdays: { [builderUid]: TEST_BUILDER_BIRTHDAY },
        inviteCode: code,
      })
    } else {
      // The old code's invite goes only while it still names this couple: an
      // expired code may since have been reissued to someone else's couple.
      const oldCode = couple.inviteCode
      const oldInvite = oldCode ? await getDoc(doc(db, 'invites', oldCode)) : null
      if (oldInvite?.exists() && oldInvite.data().coupleId === TEST_COUPLE_ID) {
        batch.delete(doc(db, 'invites', oldCode))
      }
      batch.update(coupleRef, { inviteCode: code })
    }
    batch.set(doc(db, 'invites', code), {
      coupleId: TEST_COUPLE_ID,
      inviterUid: builderUid,
      inviterName: inviterName(auth),
      createdAt: serverTimestamp(),
    })
    await batch.commit()

    await signInAs(auth, 'TEST_RECIPIENT')
    const invite = await getDoc(doc(db, 'invites', code))
    const join = writeBatch(db)
    join.update(doc(db, 'couples', invite.data().coupleId), {
      memberUids: arrayUnion(recipientUid),
      [`memberEmails.${recipientUid}`]: auth.currentUser.email,
      [`birthdays.${recipientUid}`]: TEST_RECIPIENT_BIRTHDAY,
      inviteCode: deleteField(),
    })
    join.delete(doc(db, 'invites', code))
    await join.commit()
  }

  // From «Tu cuenta»: each member sets their own email and birthday, either one
  // the anniversaries.
  for (const [account, uid, birthday] of [
    ['TEST_BUILDER', builderUid, TEST_BUILDER_BIRTHDAY],
    ['TEST_RECIPIENT', recipientUid, TEST_RECIPIENT_BIRTHDAY],
  ]) {
    if (auth.currentUser?.uid !== uid) await signInAs(auth, account)
    const stored = (await getDoc(coupleRef)).data()
    const settings = {}
    if (stored.memberEmails?.[uid] !== auth.currentUser.email) settings[`memberEmails.${uid}`] = auth.currentUser.email
    if (stored.birthdays?.[uid] !== birthday) settings[`birthdays.${uid}`] = birthday
    if (JSON.stringify(stored.anniversaries ?? []) !== JSON.stringify(TEST_ANNIVERSARIES)) {
      settings.anniversaries = TEST_ANNIVERSARIES
    }
    if (Object.keys(settings).length) await updateDoc(coupleRef, settings)
  }
  console.log(
    `Paired the test accounts in couples/${TEST_COUPLE_ID}: birthdays ${TEST_BUILDER_BIRTHDAY} and ` +
      `${TEST_RECIPIENT_BIRTHDAY}, anniversaries ${TEST_ANNIVERSARIES.join(' and ')}.`,
  )
}

// A member who owes their partner can neither fill nor open a day (answer 45),
// and the X come from the server alone, so the test accounts may owe each other
// for test days left empty. Each open debt is settled the way the app does it:
// the creditor taps "Ya me pagó", which removes the debt and sets the debtor's
// X back to 0. X below the third stay as they are: no client can change them.
async function settleTestDebts(builderUid, recipientUid) {
  const coupleRef = doc(db, 'couples', TEST_COUPLE_ID)
  const debts = (await getDoc(coupleRef)).data()?.debts ?? {}
  const creditors = [
    { debtor: recipientUid, creditorAccount: 'TEST_BUILDER' },
    { debtor: builderUid, creditorAccount: 'TEST_RECIPIENT' },
  ]
  for (const { debtor, creditorAccount } of creditors) {
    if (!(debtor in debts)) continue
    await signInAs(auth, creditorAccount)
    await updateDoc(coupleRef, { [`debts.${debtor}`]: deleteField(), [`xCounts.${debtor}`]: 0 })
    console.log(`Settled the open debt of ${debtor === builderUid ? 'the test builder' : 'the test recipient'}.`)
  }
}

const unlockAt = (day) => Timestamp.fromDate(new Date(YEAR, MONTH, day))

// The rules refuse to change a stored type or a seen surprise, so a test surprise
// is deleted first and written again as a new one.
async function writeSurprise(ref, data) {
  await deleteDoc(ref)
  await setDoc(ref, data)
}

// Vouchers and a challenge of the test builder's calendar, with the date each one ends:
// day 22's voucher lasts until the end of 2027 and day 23's challenge is due by
// December 30. check:lock finds them by their type.
const AFTER_2027 = Timestamp.fromDate(new Date(YEAR + 2, 0, 1))
// check:lock redeems a voucher only once its day has opened and the recipient
// has seen it: a surprise opens with its day (firestore.rules), and the seed
// writes only the days still ahead. Days 30 and 31 (outside the days
// check:lock reads the lock on) hold one voucher each: day 30's expires when
// day 31 opens, for the expired probe, and day 31's lasts until the end of
// 2027. Until their days come, check:lock's redemption probes skip.
const TEST_LATE_VOUCHER_DAYS = [30, 31]
const TEST_VOUCHERS = { 22: AFTER_2027, 30: unlockAt(31), 31: AFTER_2027 }
const TEST_CHALLENGES = { 23: unlockAt(31) }

// The files of a test surprise: each one with its Storage path, its content type
// and its bytes. A day's files live in its own folder (storage.rules).
const surpriseFile = (calendarId, day, name) => `calendars/${calendarId}/surprises/${String(day).padStart(2, '0')}/${name}`
const testPhoto = (day) => ({
  type: 'photo',
  files: [{ path: testPhotoPath(TEST_CALENDAR_ID, day), contentType: 'image/png', bytes: TEST_PHOTO }],
})
const album = (calendarId, day, count) => ({
  type: 'photo',
  files: Array.from({ length: count }, (_, index) => ({
    path: surpriseFile(calendarId, day, `seed-photo-${index + 1}.jpg`),
    contentType: 'image/jpeg',
    bytes: ALBUM_PHOTOS[index % ALBUM_PHOTOS.length],
  })),
})
const audio = (calendarId, day) => ({
  type: 'audio',
  files: [{ path: surpriseFile(calendarId, day, 'seed-audio.m4a'), contentType: 'audio/mp4', bytes: TEST_AUDIO }],
})
const video = (calendarId, day) => ({
  type: 'video',
  files: [{ path: surpriseFile(calendarId, day, 'seed-video.mp4'), contentType: 'video/mp4', bytes: TEST_VIDEO }],
})

// The days of each test calendar that hold files, to try the album and the
// players on a phone. TEST_PHOTO_DAYS keep their single photo for check:lock;
// days 13 to 16 hold 3 photos, an audio, a video and the most photos a surprise
// holds (15, firestore.rules). In the swapped calendar, day 15 holds the video
// too, for the other test account.
const testMedia = {
  [TEST_CALENDAR_ID]: {
    ...Object.fromEntries(TEST_PHOTO_DAYS.map((day) => [day, testPhoto(day)])),
    13: album(TEST_CALENDAR_ID, 13, 3),
    14: audio(TEST_CALENDAR_ID, 14),
    15: video(TEST_CALENDAR_ID, 15),
    16: album(TEST_CALENDAR_ID, 16, 15),
  },
  [TEST_SWAPPED_CALENDAR_ID]: {
    15: video(TEST_SWAPPED_CALENDAR_ID, 15),
  },
}

const MEDIA_BODIES = {
  photo: (day, count) => `${count > 1 ? 'Fotos' : 'Foto'} de prueba del día ${day}.`,
  audio: (day) => `Audio de prueba del día ${day}.`,
  video: (day) => `Video de prueba del día ${day}.`,
}

// The test surprise of [day], opening at [opensAt]: the day's own unlockAt, as
// the rules require. [media] is the day's entry in testMedia, if any.
function testSurprise(day, opensAt, media, withDeadlines) {
  const text = { unlockAt: opensAt, title: `Sorpresa del día ${day}` }
  if (withDeadlines && TEST_VOUCHERS[day]) {
    return { ...text, type: 'voucher', body: `Vale de prueba del día ${day}.`, expiresAt: TEST_VOUCHERS[day] }
  }
  if (withDeadlines && TEST_CHALLENGES[day]) {
    return { ...text, type: 'challenge', body: `Reto de prueba del día ${day}.`, dueAt: TEST_CHALLENGES[day] }
  }
  if (!media) {
    return { ...text, type: 'message', body: `Mensaje de prueba. Aquí va la sorpresa real del día ${day}.` }
  }
  const paths = media.files.map((file) => file.path)
  return {
    ...text,
    type: media.type,
    body: MEDIA_BODIES[media.type](day, paths.length),
    // A photo surprise lists its photos (1 to 15); a video or an audio names
    // its one file in media, as the app writes it.
    ...(media.type === 'photo'
      ? { photos: paths }
      : { media: { path: paths[0], contentType: media.files[0].contentType } }),
  }
}

// Writes the calendar, a day document for every day of the month, and a test
// surprise for each day in surpriseDays; the other days stay empty. The days in
// the calendar's testMedia get a photo, audio or video surprise, and their files
// go to Storage after the surprise exists (storage.rules reads the surprise's
// type). withDeadlines adds the test vouchers and challenge.
async function seedCalendar({ id, title, builderUid, recipientUid, surpriseDays, withDeadlines = false }) {
  const media = testMedia[id] ?? {}
  // The calendar goes first: the rules for days and surprises read it.
  await setDoc(doc(db, 'calendars', id), {
    occasion: 'christmas',
    title,
    targetDate: Timestamp.fromDate(new Date(YEAR, MONTH, CHRISTMAS_DAY)),
    timeZone: TIME_ZONE,
    builderUid,
    recipientUid,
    memberUids: [builderUid, recipientUid],
    coupleId: TEST_COUPLE_ID,
    createdAt: serverTimestamp(),
  })

  // The rules freeze a stored day (its unlockAt is the deadline the midnight job
  // judges), keep the server's emptyAt, and refuse a day already past a new
  // surprise ("ese día queda vacío para siempre", answer 29). So only a missing
  // day is written, at its own midnight; a day already past keeps the surprise
  // it got on an earlier run, if any. The calendar's targetDate and timeZone are
  // frozen too: run the seed from a machine in the zone of its first run.
  const now = Date.now()
  const storedDays = new Map(
    (await getDocs(collection(db, 'calendars', id, 'days'))).docs.map((stored) => [stored.id, stored.data()]),
  )
  const keptPast = []
  const emptyPast = []
  // The type of each day's surprise once this run is done.
  const types = new Map()
  for (let day = 1; day <= DAYS_IN_MONTH; day++) {
    const dayId = String(day).padStart(2, '0')
    const stored = storedDays.get(dayId)
    const past = [stored?.unlockAt, unlockAt(day)].some((at) => at && at.toMillis() <= now)
    // The day goes first: a surprise can be created only on a stored day still
    // ahead, and opens at that day's unlockAt (a day stored by a machine in
    // another zone keeps its own).
    if (!stored) {
      await setDoc(doc(db, 'calendars', id, 'days', dayId), { number: day, unlockAt: unlockAt(day) })
    }
    if (!surpriseDays.includes(day)) continue
    const surprise = doc(db, 'calendars', id, 'surprises', dayId)
    if (!past) {
      const written = testSurprise(day, stored?.unlockAt ?? unlockAt(day), media[day], withDeadlines)
      await writeSurprise(surprise, written)
      types.set(day, written.type)
    } else {
      const kept = await getDoc(surprise)
      if (kept.exists()) {
        keptPast.push(day)
        types.set(day, kept.data().type)
      } else {
        emptyPast.push(day)
      }
    }
  }
  // storage.rules never overwrites a surprise file, and the test files never
  // change: upload each one only when it is missing. storage.rules reads the
  // surprise's type, so a day gets its files only when its surprise has the
  // type they belong to: never a past day left empty, nor one that kept the
  // message it got before it held files.
  const mediaDays = Object.keys(media)
    .map(Number)
    .filter((day) => types.get(day) === media[day].type)
  for (const file of mediaDays.flatMap((day) => media[day].files)) {
    const fileRef = storageRef(storage, file.path)
    const exists = await getMetadata(fileRef).then(
      () => true,
      (error) => {
        if (error.code === 'storage/object-not-found') return false
        throw error
      },
    )
    if (!exists) await uploadBytes(fileRef, file.bytes, { contentType: file.contentType })
  }
  const mediaLabel = mediaDays.map((day) => `${day} ${media[day].type}`).join(', ')
  console.log(
    `Seeded calendars/${id}: ${DAYS_IN_MONTH} days, ${surpriseDays.length} surprises` +
      `${mediaLabel ? ` (files on days ${mediaLabel})` : ''}, zone ${TIME_ZONE}.` +
      `${keptPast.length ? ` Days already past keep their surprise as it was: ${keptPast.join(', ')}.` : ''}` +
      `${emptyPast.length ? ` Days already past without a surprise stay empty: ${emptyPast.join(', ')}.` : ''}`,
  )
}

await signInAs(auth, 'TEST_BUILDER')
await pairTestAccounts(builderUid, recipientUid)
await settleTestDebts(builderUid, recipientUid)

// The create rule requires builderUid == auth.uid and a complete couple of the
// builder and the recipient: write each calendar as its builder, after pairing.
await signInAs(auth, 'TEST_BUILDER')
await seedCalendar({
  id: TEST_CALENDAR_ID,
  title: `Navidad ${YEAR} (prueba)`,
  builderUid,
  recipientUid,
  surpriseDays: [...Array.from({ length: TEST_LAST_SURPRISE_DAY }, (_, index) => index + 1), ...TEST_LATE_VOUCHER_DAYS],
  withDeadlines: true,
})

await signInAs(auth, 'TEST_RECIPIENT')
await seedCalendar({
  id: TEST_SWAPPED_CALENDAR_ID,
  title: `Navidad ${YEAR}, de vuelta (prueba)`,
  builderUid: recipientUid,
  recipientUid: builderUid,
  surpriseDays: [1, 4, 8, 15, 24],
})

await deleteApp(app)
