// Guarda el token FCM del dispositivo en el perfil (para dirigir notificaciones push a este usuario).
import { authProfile, json, readBody, serveFn, text } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const body = await readBody<{ fcmToken?: string }>(req)
  const token = text(body.fcmToken, 'fcmToken', 500)
  const { error } = await c.db.from('user_profile').update({ fcm_token: token }).eq('id', c.profile.id)
  if (error) throw error
  return json({ data: { ok: true } })
})
