// Envio de notificaciones push con Firebase Cloud Messaging (API HTTP v1) desde una Edge Function.
// Se autentica con una cuenta de servicio de Firebase (secreto FCM_SERVICE_ACCOUNT) firmando un JWT con WebCrypto.

export interface ServiceAccount { project_id: string; client_email: string; private_key: string }

export interface PushNotification {
  id: number
  title: string
  message: string
  course_code: string | null
  post_id: number | null
  created_at: string
}

const enc = new TextEncoder()

export const b64url = (data: ArrayBuffer | string): string => {
  const bytes = typeof data === 'string' ? enc.encode(data) : new Uint8Array(data)
  let s = ''
  for (const b of bytes) s += String.fromCharCode(b)
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

/** PEM PKCS#8 ("-----BEGIN PRIVATE KEY-----") -> bytes. */
export function pemToPkcs8(pem: string): ArrayBuffer {
  const body = pem.replace(/-----(BEGIN|END) PRIVATE KEY-----/g, '').replace(/\s+/g, '')
  const bin = atob(body)
  const out = new Uint8Array(bin.length)
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i)
  return out.buffer
}

/** JWT RS256 que Google intercambia por un access token con permiso para enviar mensajes FCM. */
export async function signServiceAccountJwt(sa: ServiceAccount, nowSec = Math.floor(Date.now() / 1000)): Promise<string> {
  const header = { alg: 'RS256', typ: 'JWT' }
  const claims = {
    iss: sa.client_email,
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token',
    iat: nowSec,
    exp: nowSec + 3600,
  }
  const unsigned = `${b64url(JSON.stringify(header))}.${b64url(JSON.stringify(claims))}`
  const key = await crypto.subtle.importKey('pkcs8', pemToPkcs8(sa.private_key), { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign'])
  const sig = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, enc.encode(unsigned))
  return `${unsigned}.${b64url(sig)}`
}

let cached: { token: string; exp: number } | null = null

export async function getAccessToken(sa: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000)
  if (cached && cached.exp - 60 > now) return cached.token
  const res = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: await signServiceAccountJwt(sa, now) }),
  })
  const json = await res.json()
  if (!res.ok || !json.access_token) throw new Error(`No se pudo obtener el access token de Google: ${JSON.stringify(json).slice(0, 200)}`)
  cached = { token: json.access_token, exp: now + (json.expires_in ?? 3600) }
  return cached.token
}

/**
 * Mensaje de solo DATOS (sin bloque `notification`): asi Android siempre llama a MiFirebaseService.onMessageReceived,
 * incluso con la app cerrada, y la app muestra el aviso con su PendingIntent al anuncio. Solo viaja titulo y resumen
 * breve (<=110 caracteres), nunca el contenido completo.
 */
export function buildMessage(token: string, n: PushNotification) {
  return {
    message: {
      token,
      data: {
        title: n.title,
        summary: n.message,
        postId: n.post_id != null ? String(n.post_id) : '',
        courseCode: n.course_code ?? '',
        notificationId: String(n.id),
        created_at: n.created_at,
      },
      android: { priority: 'HIGH' },
    },
  }
}

/** FCM responde 404 (UNREGISTERED) o 400 (token invalido) cuando el token ya no sirve: hay que descartarlo. */
export const isDeadToken = (status: number, body: string) =>
  status === 404 || (status === 400 && /INVALID_ARGUMENT|UNREGISTERED/i.test(body))

export async function sendPush(sa: ServiceAccount, token: string, n: PushNotification) {
  const res = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${await getAccessToken(sa)}`, 'Content-Type': 'application/json' },
    body: JSON.stringify(buildMessage(token, n)),
  })
  const body = await res.text()
  return { ok: res.ok, status: res.status, body, dead: isDeadToken(res.status, body) }
}
