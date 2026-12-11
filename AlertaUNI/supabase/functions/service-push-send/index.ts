// Envia el push FCM de UNA notificacion. Lo invoca el trigger de la base (pg_net) justo despues de insertarla en
// `notification`, con el secreto compartido en la cabecera x-webhook-secret. Solo recibe el id: los datos se leen de la
// base, asi nadie puede fabricar un push por esta via.
//
// Secretos de la funcion: PUSH_WEBHOOK_SECRET (compartido con el trigger) y FCM_SERVICE_ACCOUNT (JSON de la cuenta de
// servicio de Firebase). Sin FCM_SERVICE_ACCOUNT la funcion responde 200 {skipped:'no_credentials'} y no falla.
import { adminClient } from '../_shared/ctx.ts'
import { sendPush, ServiceAccount } from '../_shared/fcm.ts'

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

Deno.serve(async (req) => {
  const expected = Deno.env.get('PUSH_WEBHOOK_SECRET')
  if (!expected || req.headers.get('x-webhook-secret') !== expected) return json({ code: 'UNAUTHORIZED', message: 'No autorizado' }, 401)

  try {
    const { notification_id } = await req.json()
    const id = Number(notification_id)
    if (!Number.isInteger(id) || id <= 0) return json({ code: 'BAD_REQUEST', message: 'notification_id inválido' }, 400)

    const db = adminClient()
    const { data: n } = await db.from('notification')
      .select('id, user_id, post_id, title, message, course_code, created_at').eq('id', id).maybeSingle()
    if (!n) return json({ skipped: 'notification_not_found' })

    const { data: user } = await db.from('user_profile').select('id, fcm_token').eq('id', n.user_id).maybeSingle()
    if (!user?.fcm_token) return json({ skipped: 'no_token' })

    const raw = Deno.env.get('FCM_SERVICE_ACCOUNT')
    if (!raw) {
      console.warn('FCM_SERVICE_ACCOUNT no configurado: no se envia el push')
      return json({ skipped: 'no_credentials' })
    }
    const sa = JSON.parse(raw) as ServiceAccount

    const result = await sendPush(sa, user.fcm_token, n)
    if (result.dead) {
      await db.from('user_profile').update({ fcm_token: null }).eq('id', user.id)
      console.warn(`Token FCM descartado para el perfil ${user.id} (${result.status})`)
    }
    if (!result.ok) console.error(`FCM ${result.status}: ${result.body.slice(0, 300)}`)
    return json({ sent: result.ok, status: result.status, tokenDiscarded: result.dead })
  } catch (e) {
    console.error(e)
    return json({ code: 'INTERNAL_ERROR', message: String((e as Error)?.message ?? e) }, 500)
  }
})
