// The text side of the AI calls (CLAUDE.md, "AI", points 1, 3 and 4): what may
// be sent to Anthropic and what may come back. Pure functions, unit-tested in
// test/aiText.test.js.
//
// Sexual content (CLAUDE.md, "Sexual content", three layers):
//   1. before the call, isExplicit: a message that matches is never sent, and a
//      hint that matches is left out (hintsForPrompt);
//   2. in the call, the prompt (aiModel.js) asks for a skip flag instead;
//   3. after the call, cleanLine drops a line that sounds like an assistant
//      ("lo siento", "como IA") or is explicit itself.

/** Lowercase, without accents: "Erótica" and "erotica" match the same words. */
export function fold(text) {
  return text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
}

// Layer 1: explicit Spanish (and a few English) words, folded, matched as whole
// words. Words with an everyday meaning in Colombia ("coger", "polvo",
// "caliente", "chimba", "paja", "mamada": "estoy mamada" is "I'm worn out")
// are left out on purpose: layers 2 and 3 cover innuendo, and a false match
// here only means no suggestions.
const EXPLICIT_WORDS = new Set([
  'sexo', 'sexual', 'sexuales', 'sexualmente', 'sex', 'sexting', 'nudes', 'horny', 'porno', 'porn', 'pornografia', 'xxx',
  'follar', 'follame', 'follarte', 'follamos', 'follando', 'follo', 'folla',
  'pichar', 'picharte', 'pichame', 'pichamos', 'pichemos', 'pichando',
  'culear', 'culeame', 'culearte', 'culeamos', 'culeando', 'culeo', 'culiar', 'culiame', 'culiarte', 'culiamos', 'culiando',
  'orgasmo', 'orgasmos', 'pene', 'penes', 'vagina', 'vaginas', 'verga', 'vergas', 'teta', 'tetas', 'pezon', 'pezones',
  'erotico', 'erotica', 'eroticos', 'eroticas', 'erotismo',
  'masturbar', 'masturbarme', 'masturbarte', 'masturbacion', 'masturbandome', 'masturbo',
  'excitado', 'excitada', 'excitados', 'excitadas', 'excitarte', 'excitas', 'excitame',
  'penetrar', 'penetrarte', 'penetracion', 'eyacular', 'eyaculacion', 'condon', 'condones', 'lubricante',
  'cachondo', 'cachonda', 'cachondos', 'cachondas', 'arrecho', 'arrecha', 'arrechos', 'arrechas', 'arrechera',
  'chupamela', 'chupamelo',
  'desnudo', 'desnuda', 'desnudos', 'desnudas', 'desnudarte', 'desnudarme', 'desnudate', 'desnudame',
])
const EXPLICIT_PHRASES = [/\b(?:hacer|hacerte|hacernos|hagamos|haciendo|hicimos|hacemos|hago|haga)(?:lo)?\s+el\s+amor\b/]
const EXPLICIT_EMOJI = ['🍆', '🍑', '💦', '🔞', '👅']

/** Layer 1: whether [text] holds an explicit word, phrase or emoji from the list. */
export function isExplicit(text) {
  if (EXPLICIT_EMOJI.some((emoji) => text.includes(emoji))) return true
  const folded = fold(text)
  if (EXPLICIT_PHRASES.some((phrase) => phrase.test(folded))) return true
  return (folded.match(/[a-z0-9]+/g) ?? []).some((word) => EXPLICIT_WORDS.has(word))
}

// What the sanitizing removes (CLAUDE.md, point 4): emails, links, and any run
// of digits (with spaces, dots, dashes or brackets between them) that holds six
// or more digits: phone numbers, accounts, cards. Shorter numbers (a date, an
// age, "10.000" pesos) stay. A bare domain needs its ending in lower case, and
// the two endings that are Spanish words ("me", "es") need a path after them,
// so "mucho.Me haces falta" or "amor.es lo más lindo" are not taken for links.
const EMAIL = /[\p{L}\p{N}._%+-]+@[\p{L}\p{N}-]+(?:\.[\p{L}\p{N}-]+)+/gu
const WEB_ADDRESS = /(?:\bhttps?:\/\/|\bwww\.)\S+/giu
const BARE_DOMAIN = /\b[\p{L}\p{N}-]+(?:\.[\p{L}\p{N}-]+)*\.(?:(?:com|co|net|org|io|app|ly|gl|tv|info|link)\b(?:\/\S*)?|(?:me|es)\/\S*)/gu
const DIGIT_RUN = /\+?\d(?:[\s.\-()]*\d)+/g
const MIN_HIDDEN_DIGITS = 6

/** [text] without emails, links and numbers of six or more digits, its spaces tidied. */
export function scrubContacts(text) {
  return text
    .replace(EMAIL, ' ')
    .replace(WEB_ADDRESS, ' ')
    .replace(BARE_DOMAIN, ' ')
    .replace(DIGIT_RUN, (run) => (run.replace(/\D/g, '').length >= MIN_HIDDEN_DIGITS ? ' ' : run))
    .replace(/[^\S\n]+/g, ' ')
    .replace(/ *\n */g, '\n')
    .trim()
}

// Name parts too short or too common to stand for a person ("María de la Paz").
const NAME_PARTICLES = new Set(['de', 'del', 'la', 'las', 'los', 'el', 'y'])
const ACCENTS = { a: '[aáàäâ]', e: '[eéèëê]', i: '[iíìïî]', o: '[oóòöô]', u: '[uúùüû]', n: '[nñ]' }

/** The parts of a display name that the sanitizing hides: "Ana María Ruiz" is Ana, María and Ruiz. */
function nameParts(name) {
  return (name ?? '').split(/\s+/).filter((part) => [...part].length >= 3 && !NAME_PARTICLES.has(fold(part)))
}

function escapeRegExp(text) {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

/** A regex for one name part, whole word, any case, with or without its accents. */
function namePattern(part) {
  const letters = [...fold(part)].map((letter) => ACCENTS[letter] ?? escapeRegExp(letter))
  return new RegExp(`(?<![\\p{L}\\p{N}])${letters.join('')}(?![\\p{L}\\p{N}])`, 'giu')
}

/**
 * The text of the message being answered as it may be sent (CLAUDE.md, point
 * 4, "se puede sanatizar"): each part of the two names ([people], each
 * `{ name, placeholder }`) becomes its placeholder, and emails, links and long
 * numbers go. [restoreNames] puts the names back in the replies.
 */
export function sanitizeMessage(text, people) {
  // Contacts first: a name inside an email ("ana.torre@…") would otherwise
  // become a placeholder the email pattern no longer recognizes.
  let safe = scrubContacts(text)
  for (const { name, placeholder } of people) {
    // Longest parts first, so "Mariana" is not hidden as "Mari" + "ana".
    for (const part of nameParts(name).sort((a, b) => b.length - a.length)) {
      safe = safe.replace(namePattern(part), placeholder)
    }
    // "Ana María Ruiz" is one person: one placeholder, not three in a row.
    const repeated = new RegExp(`${escapeRegExp(placeholder)}(?:\\s+${escapeRegExp(placeholder)})+`, 'g')
    safe = safe.replace(repeated, placeholder)
  }
  return safe
}

/**
 * A reply with each placeholder of [people] turned back into that person's first
 * name, or null when it names someone whose name is unknown (the line would read
 * "[PAREJA]").
 */
export function restoreNames(reply, people) {
  let text = reply
  for (const { name, placeholder } of people) {
    if (!text.includes(placeholder)) continue
    const first = nameParts(name)[0]
    if (!first) return null
    text = text.split(placeholder).join(first)
  }
  return /\[[A-ZÁÉÍÓÚÑ_]+\]/.test(text) ? null : text
}

/** The longest hints sent, as the rules cap them (hints/{uid}.text). */
export const HINTS_MAX = 1000

/**
 * The builder's hints ("pistas") as they may be sent (points 1 and 3):
 * contacts scrubbed first (a split at the dots would break an email or a link
 * apart), then split into pieces at line breaks and at , ; . and each explicit
 * piece left out (layer 1). Null when nothing is left.
 */
export function hintsForPrompt(hints) {
  if (typeof hints !== 'string') return null
  const pieces = scrubContacts(hints.slice(0, HINTS_MAX))
    .split(/[\n,;.]+/)
    .map((piece) => piece.trim())
    .filter((piece) => piece !== '' && !isExplicit(piece))
  return pieces.length > 0 ? pieces.join('; ') : null
}

// Layer 3: what an assistant says, not a partner. "No puedo" counts only before
// a verb an assistant uses, so "No puedo esperar a verte" stays.
const ASSISTANT_SIGNS = [
  /\blo siento\b/,
  /\bno puedo (?:ayudar|ayudarte|generar|crear|escribir|responder|continuar|cumplir|proporcionar|sugerir|hacer eso|con eso|con esto)\b/,
  /\bno me es posible\b/,
  /\bcomo (?:una )?ia\b/,
  /\bcomo (?:un )?(?:modelo|asistente)\b/,
  /\bsoy (?:un|una) (?:asistente|modelo|ia)\b/,
  /\binteligencia artificial\b/,
  /\bno (?:es|seria) apropiado\b/,
  /\bcontenido (?:sexual|explicito|inapropiado)\b/,
  /\bpoliticas? de (?:uso|contenido)\b/,
]

/** Layer 3: whether a suggestion sounds like an assistant rather than a person. */
export function soundsLikeAssistant(text) {
  const folded = fold(text)
  return ASSISTANT_SIGNS.some((sign) => sign.test(folded))
}

// Answer 30, the same test as the app's MessageRules.hasEnoughText: letters,
// digits, punctuation, math and currency signs are text; other symbols (the
// emoji), unassigned and private-use code points are not; the rest (spaces,
// joiners, variation selectors, skin tones, marks) count for neither.
const TEXT_CHAR = /[\p{L}\p{N}\p{P}\p{Sm}\p{Sc}]/u
const EMOJI_CHAR = /[\p{So}\p{Cn}\p{Co}]/u

/** "Debe tener más del 60% de texto" (answer 30): text / (text + emoji) > 3 / 5. */
export function hasEnoughText(text) {
  let textCount = 0
  let emojiCount = 0
  for (const character of text) {
    if (TEXT_CHAR.test(character)) textCount++
    else if (EMOJI_CHAR.test(character)) emojiCount++
  }
  return textCount > 0 && textCount * 5 > (textCount + emojiCount) * 3
}

/**
 * The longest suggestion kept, in UTF-16 units as the rules count a message:
 * a line alone always fits a first reply (100-200, answer 47).
 */
export const LINE_MAX = 200

/**
 * One suggestion from the model, tidied (spaces, a list mark, wrapping quotes),
 * or null when it cannot be offered: empty, too long, not sendable (answer 30),
 * explicit, or sounding like an assistant (layer 3).
 */
export function cleanLine(raw) {
  if (typeof raw !== 'string') return null
  let text = raw.replace(/\s+/g, ' ').trim().replace(/^(?:[-•*]|\d+[.)])\s+/, '')
  const quoted = /^["“«](.*)["”»]$/.exec(text)
  if (quoted) text = quoted[1].trim()
  if (text === '' || text.length > LINE_MAX) return null
  if (!hasEnoughText(text) || isExplicit(text) || soundsLikeAssistant(text)) return null
  return text
}

/** The clean suggestions of [raws], without repeats (any case or accent), at most [limit]. */
export function cleanLines(raws, limit) {
  const seen = new Set()
  const lines = []
  for (const raw of Array.isArray(raws) ? raws : []) {
    const line = cleanLine(raw)
    if (line === null || seen.has(fold(line))) continue
    seen.add(fold(line))
    lines.push(line)
    if (lines.length === limit) break
  }
  return lines
}

/**
 * Reads the streamed JSON of an "Otras ideas" answer, `{"skip": false,
 * "ideas": ["…", …]}`, as it grows: each idea goes to [onIdea] as soon as its
 * closing quote arrives, in order. Nothing goes before `"skip": false` has
 * arrived, so a skipped answer never shows a line. Feed it with push(delta).
 */
export function ideaReader(onIdea) {
  let text = ''
  let cleared = false
  let position = -1
  const item = /\s*,?\s*("(?:[^"\\]|\\.)*")/y

  function scan() {
    if (!cleared) {
      if (!/"skip"\s*:\s*false/.test(text)) return
      cleared = true
    }
    if (position < 0) {
      const start = /"ideas"\s*:\s*\[/.exec(text)
      if (!start) return
      position = start.index + start[0].length
    }
    for (;;) {
      item.lastIndex = position
      const match = item.exec(text)
      if (!match) return
      position = item.lastIndex
      onIdea(JSON.parse(match[1]))
    }
  }

  return {
    push(delta) {
      text += delta
      scan()
    },
  }
}
