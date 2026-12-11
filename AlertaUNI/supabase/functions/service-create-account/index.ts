// Alta de cuenta (mismo comportamiento que service-update-profile: crea el perfil solo si no existe).
import { authUser, findProfile, json, readBody, serveFn, text, toUserType } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const { db, user } = await authUser(req)
  const body = await readBody<{ firstname?: string; surname?: string; user_type?: string }>(req)

  let profile = await findProfile(db, user)
  if (!profile) {
    const { data, error } = await db.from('user_profile').insert({
      user_uid: user.id,
      email: (user.email ?? '').toLowerCase(),
      firstname: text(body.firstname ?? user.user_metadata?.given_name ?? user.user_metadata?.name, 'firstname', 100),
      surname: String(body.surname ?? user.user_metadata?.family_name ?? '').trim().slice(0, 100),
      role: body.user_type === 'PROFESSOR' ? 'teacher' : 'student',
    }).select('*').single()
    if (error) throw error
    profile = data
  }
  return json({ data: { email: profile!.email, user_type: toUserType(profile!.role) } }, 201)
})
