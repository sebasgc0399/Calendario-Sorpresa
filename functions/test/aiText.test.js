// What may go to Anthropic and what may come back (aiText.js): the three layers
// against sexual content, the sanitizing of point 4, answer 30's 60% rule and
// the reader of the streamed ideas. Run with `npm test`.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  cleanLine,
  cleanLines,
  hasEnoughText,
  hintsForPrompt,
  ideaReader,
  isExplicit,
  restoreNames,
  sanitizeMessage,
  soundsLikeAssistant,
} from '../aiText.js'

test('layer 1: an explicit word, phrase or emoji matches, in any case and with or without accents', () => {
  assert.equal(isExplicit('Me muero por verte desnuda'), true)
  assert.equal(isExplicit('algo ERÓTICO para esta noche'), true)
  assert.equal(isExplicit('Quiero hacerte el amor'), true)
  assert.equal(isExplicit('esta noche 🍆'), true)
  assert.equal(isExplicit('Hablemos de sexo'), true)
  assert.equal(isExplicit('Quiero picharte toda la noche'), true)
})

test('layer 1: everyday words and romance do not match', () => {
  for (const text of [
    'Feliz año, mi amor',
    'El sexto día te llevo a comer',
    'Un curso culinario juntos',
    'Hay que coger el bus temprano',
    'Qué chimba de día',
    'Un café bien caliente',
    'Eres lo más lindo que tengo 😘',
    'Me encantas, y lo sabes',
    'Estoy mamada del trabajo, pero feliz de verte esta noche',
  ]) {
    assert.equal(isExplicit(text), false, text)
  }
})

const PEOPLE = [
  { name: 'Sebastián Gutiérrez', placeholder: '[QUIEN_RESPONDE]' },
  { name: 'Ana María de la Torre', placeholder: '[PAREJA]' },
]

test('point 4: the names become placeholders, with or without accents, one per person', () => {
  assert.equal(
    sanitizeMessage('Sebastian, te habla ANA MARÍA. Gutiérrez no sabe nada', PEOPLE),
    '[QUIEN_RESPONDE], te habla [PAREJA]. [QUIEN_RESPONDE] no sabe nada',
  )
  // A part of a name inside another word stays.
  assert.equal(sanitizeMessage('Anabel y Sebastiana', PEOPLE), 'Anabel y Sebastiana')
})

test('point 4: emails, links and numbers of six or more digits go; short numbers stay', () => {
  const sanitized = sanitizeMessage(
    'Escríbeme a ana.torre@gmail.com o al +57 300 123 4567, mira www.ejemplo.com/foto y fotos.co, consigna a la 4111-1111-1111-1111. Te debo 10.000, nos vemos el 24/12 a las 7 con los 3 perros.',
    [],
  )
  for (const gone of ['ana.torre', 'gmail', '300', '4567', 'ejemplo', 'fotos.co', '4111']) assert.equal(sanitized.includes(gone), false, gone)
  for (const kept of ['10.000', '24/12', 'las 7', '3 perros']) assert.equal(sanitized.includes(kept), true, kept)
})

test('point 4: words joined by a period, without a space, are not taken for a link', () => {
  assert.equal(sanitizeMessage('Te extraño mucho.Me haces falta', []), 'Te extraño mucho.Me haces falta')
  assert.equal(sanitizeMessage('Gracias amor.es lo más lindo', []), 'Gracias amor.es lo más lindo')
  const links = sanitizeMessage('Mi nequi.me/ana y mi instagram.com/anita', [])
  for (const gone of ['nequi', 'instagram', 'anita']) assert.equal(links.includes(gone), false, gone)
})

test('point 4: the names come back in a reply, and a reply naming someone unknown is dropped', () => {
  assert.equal(restoreNames('Gracias, [PAREJA]. Te quiero.', PEOPLE), 'Gracias, Ana. Te quiero.')
  assert.equal(restoreNames('Gracias, [PAREJA].', [{ name: null, placeholder: '[PAREJA]' }]), null)
  assert.equal(restoreNames('Gracias, [OTRA].', PEOPLE), null, 'a placeholder nobody stands for')
})

test("layer 1 on the builder's hints: an explicit piece is left out, contacts are scrubbed", () => {
  assert.equal(
    hintsForPrompt('Le encanta el mar, el café y el sexo; su número es 3001234567\nchistes de gatos'),
    'Le encanta el mar; su número es; chistes de gatos',
  )
  assert.equal(hintsForPrompt('Le encanta el mar, el sexo'), 'Le encanta el mar')
  const contacts = hintsForPrompt('Su correo ana.ruiz@gmail.com, su insta instagram.com/anita.ruiz y su número 300.123.4567')
  for (const gone of ['ana', 'ruiz', 'gmail', 'instagram', '300', '4567']) assert.equal(contacts.includes(gone), false, gone)
  assert.equal(contacts.startsWith('Su correo'), true, contacts)
  assert.equal(hintsForPrompt('nudes'), null)
  assert.equal(hintsForPrompt(undefined), null)
})

test('layer 3: what an assistant says is caught, a partner saying "no puedo" is not', () => {
  assert.equal(soundsLikeAssistant('Lo siento, no puedo ayudar con eso.'), true)
  assert.equal(soundsLikeAssistant('Como IA, prefiero no responder.'), true)
  assert.equal(soundsLikeAssistant('Ese contenido explícito va contra mis políticas de uso.'), true)
  assert.equal(soundsLikeAssistant('No puedo esperar a verte esta noche.'), false)
  assert.equal(soundsLikeAssistant('Te extraño, vuelve pronto.'), false)
})

test("answer 30: more than 60% text, as the app's MessageRules counts it", () => {
  assert.equal(hasEnoughText('Te quiero ❤️'), true, 'the variation selector counts for neither')
  assert.equal(hasEnoughText('😂😂'), false)
  assert.equal(hasEnoughText('ab 😂😂'), false, '2 of 4 is 50%')
  assert.equal(hasEnoughText('abcd 😂😂'), true, '4 of 6 is 67%')
  assert.equal(hasEnoughText('abc 😂😂'), false, '3 of 5 is exactly 60%, not more')
  assert.equal(hasEnoughText('👍🏽 sí'), true, 'a skin tone counts for neither')
  assert.equal(hasEnoughText('   '), false)
})

test('a line is tidied, and dropped when it cannot be offered', () => {
  assert.equal(cleanLine('  1. "Vale por un abrazo  largo."  '), 'Vale por un abrazo largo.')
  assert.equal(cleanLine('- «Te pienso.»'), 'Te pienso.')
  assert.equal(cleanLine(''), null)
  assert.equal(cleanLine('🎉🎉🎉'), null, 'not sendable (answer 30)')
  assert.equal(cleanLine('x'.repeat(201)), null, 'longer than a first reply')
  assert.equal(cleanLine('Lo siento, no puedo escribir eso.'), null, 'layer 3')
  assert.equal(cleanLine('Una noche erótica'), null, 'explicit')
  assert.equal(cleanLine(42), null)
  assert.deepEqual(cleanLines(['Hola', 'hola', 'HÓLA', 'Adiós', null, 'Tres', 'Cuatro', 'Cinco', 'Seis'], 5), ['Hola', 'Adiós', 'Tres', 'Cuatro', 'Cinco'])
})

test('the reader hands each streamed idea over as soon as it is closed', () => {
  const ideas = []
  const reader = ideaReader((idea) => ideas.push(idea))
  for (const chunk of ['{"sk', 'ip": false, "ide', 'as": ["Un ', 'abrazo \\"lar', 'go\\"", "Un caf', 'é\\u00e9"', ', "Tres"]}']) {
    reader.push(chunk)
    if (chunk.startsWith('é')) assert.deepEqual(ideas, ['Un abrazo "largo"', 'Un caféé'], 'the second idea is out before the third arrives')
  }
  assert.deepEqual(ideas, ['Un abrazo "largo"', 'Un caféé', 'Tres'])
})

test('the reader hands nothing over from a skipped answer, and waits for "skip": false', () => {
  const skipped = []
  const reader = ideaReader((idea) => skipped.push(idea))
  reader.push('{"skip": true, "ideas": ["Algo que no se muestra"]}')
  assert.deepEqual(skipped, [])

  const late = []
  const lateReader = ideaReader((idea) => late.push(idea))
  lateReader.push('{"ideas": ["Uno", "Dos"], ')
  assert.deepEqual(late, [], 'nothing before the skip flag')
  lateReader.push('"skip": false}')
  assert.deepEqual(late, ['Uno', 'Dos'])
})
