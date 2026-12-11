// Cursos del usuario con los datos del docente. Estudiante: sus matriculas. Docente: los cursos que dicta
// (la pantalla de Contactos del docente usa esta lista para elegir curso).
import { authProfile, json, myCourseIds, serveFn } from '../_shared/ctx.ts'
import { COURSE_SELECT, toEnrollment } from '../_shared/courses.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const ids = await myCourseIds(c)
  if (ids.length === 0) return json({ data: [] })
  const { data, error } = await c.db.from('course_catalog').select(COURSE_SELECT).in('id', ids).order('code')
  if (error) throw error
  return json({ data: (data ?? []).map(toEnrollment) })
})
