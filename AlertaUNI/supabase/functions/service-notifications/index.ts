// Notificaciones del usuario (titulo + resumen breve; nunca el contenido completo del anuncio).
import { authProfile, json, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const { data, error } = await c.db.from('notification')
    .select('id, title, message, course_code, read, created_at, post_id')
    .eq('user_id', c.profile.id).order('created_at', { ascending: false }).limit(100)
  if (error) throw error
  return json({ data: data ?? [] })
})
