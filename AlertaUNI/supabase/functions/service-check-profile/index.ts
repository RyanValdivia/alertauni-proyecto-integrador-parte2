// Devuelve el correo y el rol del usuario autenticado. 404 PROFILE_NOT_FOUND si aun no tiene perfil.
import { authProfile, json, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  return json({ data: { user_email: c.profile.email, user_type: c.role } })
})
