// Matricula al estudiante en un curso. Es idempotente: si ya estaba matriculado devuelve su fecha original.
import { authProfile, HttpError, json, num, readBody, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  if (c.role !== 'STUDENT') throw new HttpError(403, 'FORBIDDEN', 'Solo un estudiante puede matricularse')
  const body = await readBody<{ course_catalog_id?: string | number }>(req)
  const courseId = num(body.course_catalog_id, 'course_catalog_id')

  const { data: course } = await c.db.from('course_catalog').select('id').eq('id', courseId).maybeSingle()
  if (!course) throw new HttpError(404, 'COURSE_NOT_FOUND', 'El curso no existe')

  const { error } = await c.db.from('student_enrollment')
    .upsert({ student_id: c.profile.id, course_id: courseId }, { onConflict: 'student_id,course_id', ignoreDuplicates: true })
  if (error) throw error
  const { data } = await c.db.from('student_enrollment').select('enrolled_at')
    .eq('student_id', c.profile.id).eq('course_id', courseId).single()
  return json({ data: { created_at: data?.enrolled_at } }, 201)
})
