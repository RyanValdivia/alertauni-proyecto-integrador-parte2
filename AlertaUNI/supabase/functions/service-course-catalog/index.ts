// Cursos sobre los que el usuario puede publicar/ver: los que dicta (docente) o en los que esta matriculado.
import { authProfile, json, myCourseIds, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const ids = await myCourseIds(c)
  if (ids.length === 0) return json({ data: [] })
  const { data, error } = await c.db.from('course_catalog').select('id, code, name').in('id', ids).order('code')
  if (error) throw error
  return json({ data: (data ?? []).map((r) => ({ course_catalog_id: String(r.id), course_code: r.code, course_name: r.name })) })
})
