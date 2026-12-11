// Marca como leida (o no leida) una notificacion; sin id, todas las del usuario.
import { authProfile, json, readBody, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const body = await readBody<{ id?: number | null; read?: boolean }>(req)
  let q = c.db.from('notification').update({ read: body.read !== false }).eq('user_id', c.profile.id)
  if (body.id) q = q.eq('id', body.id)
  const { error } = await q
  if (error) throw error
  return json({ data: { ok: true } })
})
