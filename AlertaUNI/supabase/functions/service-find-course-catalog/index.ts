// Busca un curso por su codigo de clase (el que se teclea o viene en el QR).
import { authProfile, HttpError, json, readBody, serveFn, text } from '../_shared/ctx.ts'
import { COURSE_SELECT, toEnrollment } from '../_shared/courses.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const body = await readBody<{ class_code?: string }>(req)
  const code = text(body.class_code, 'class_code', 40).toUpperCase()
  const { data, error } = await c.db.from('course_catalog').select(COURSE_SELECT).eq('class_code', code).maybeSingle()
  if (error) throw error
  if (!data) throw new HttpError(404, 'COURSE_NOT_FOUND', 'No existe un curso con ese código')
  return json({ data: toEnrollment(data) })
})
