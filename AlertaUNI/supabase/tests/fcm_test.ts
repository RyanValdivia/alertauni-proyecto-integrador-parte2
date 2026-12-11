import { assert, assertEquals } from 'jsr:@std/assert@1'
import { b64url, buildMessage, isDeadToken, pemToPkcs8, signServiceAccountJwt } from '../functions/_shared/fcm.ts'

const dec = (s: string) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0))

async function fakeServiceAccount() {
  const pair = await crypto.subtle.generateKey(
    { name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' }, true, ['sign', 'verify'])
  const pkcs8 = new Uint8Array(await crypto.subtle.exportKey('pkcs8', pair.privateKey))
  let bin = ''
  for (const b of pkcs8) bin += String.fromCharCode(b)
  const pem = `-----BEGIN PRIVATE KEY-----\n${btoa(bin).match(/.{1,64}/g)!.join('\n')}\n-----END PRIVATE KEY-----\n`
  return { sa: { project_id: 'demo-proj', client_email: 'push@demo-proj.iam.gserviceaccount.com', private_key: pem }, pub: pair.publicKey }
}

Deno.test('base64url sin relleno ni +/', () => {
  assertEquals(b64url('hola?>>'), 'aG9sYT8-Pg')
  assert(!/[+/=]/.test(b64url(new Uint8Array([251, 255, 254]).buffer)))
})

Deno.test('JWT de cuenta de servicio: estructura, claims y firma RS256 verificable', async () => {
  const { sa, pub } = await fakeServiceAccount()
  const jwt = await signServiceAccountJwt(sa, 1_800_000_000)
  const [h, c, s] = jwt.split('.')
  assertEquals(JSON.parse(new TextDecoder().decode(dec(h))), { alg: 'RS256', typ: 'JWT' })
  const claims = JSON.parse(new TextDecoder().decode(dec(c)))
  assertEquals(claims.iss, sa.client_email)
  assertEquals(claims.scope, 'https://www.googleapis.com/auth/firebase.messaging')
  assertEquals(claims.aud, 'https://oauth2.googleapis.com/token')
  assertEquals(claims.exp - claims.iat, 3600)
  const ok = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', pub, dec(s), new TextEncoder().encode(`${h}.${c}`))
  assert(ok, 'la firma debe verificarse con la clave publica')
})

Deno.test('PEM con saltos de linea \\n literales y reales', async () => {
  const { sa } = await fakeServiceAccount()
  const compact = sa.private_key.replace(/\n/g, '')
  assertEquals(pemToPkcs8(compact).byteLength, pemToPkcs8(sa.private_key).byteLength)
})

Deno.test('mensaje de solo datos con las claves que lee la app', () => {
  const m = buildMessage('tok123', { id: 46, title: 'Nota privada', message: 'Resumen corto', course_code: 'IDNP-FABIAN', post_id: 33, created_at: '2026-12-11T04:58:00Z' })
  assertEquals(m.message.token, 'tok123')
  assertEquals('notification' in m.message, false) // sin bloque notification: siempre llega a onMessageReceived
  assertEquals(m.message.data, { title: 'Nota privada', summary: 'Resumen corto', postId: '33', courseCode: 'IDNP-FABIAN', notificationId: '46', created_at: '2026-12-11T04:58:00Z' })
  assertEquals(m.message.android.priority, 'HIGH')
  assert(Object.values(m.message.data).every((v) => typeof v === 'string'), 'FCM exige que data sean strings')
})

Deno.test('sin post asociado el postId va vacio (la app no navega)', () => {
  const m = buildMessage('t', { id: 1, title: 'x', message: 'y', course_code: null, post_id: null, created_at: 'z' })
  assertEquals(m.message.data.postId, '')
  assertEquals(m.message.data.courseCode, '')
})

Deno.test('que respuestas de FCM invalidan el token', () => {
  assert(isDeadToken(404, '{"error":{"status":"NOT_FOUND","details":[{"errorCode":"UNREGISTERED"}]}}'))
  assert(isDeadToken(400, '{"error":{"status":"INVALID_ARGUMENT"}}'))
  assert(!isDeadToken(401, 'unauthenticated'))
  assert(!isDeadToken(500, 'boom'))
  assert(!isDeadToken(200, '{}'))
})
