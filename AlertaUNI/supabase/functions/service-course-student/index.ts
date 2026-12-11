// Estudiantes matriculados en un curso. Solo el docente de ese curso.
import { authProfile, HttpError, json, num, readBody, serveFn } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  if (c.role !== 'PROFESSOR') throw new HttpError(403, 'FORBIDDEN', 'Solo el docente puede ver la lista de estudiantes')
  const body = await readBody<{ course_catalog_id?: string | number }>(req)
  const courseId = num(body.course_catalog_id, 'course_catalog_id')

  const { data: course } = await c.db.from('course_catalog').select('id, teacher_id').eq('id', courseId).maybeSingle()
  if (!course || course.teacher_id !== c.profile.id) throw new HttpError(403, 'FORBIDDEN', 'No dictas este curso')

  const { data, error } = await c.db.from('student_enrollment')
    .select('student:user_profile!student_enrollment_student_id_fkey(id, firstname, surname, email, codigo)')
    .eq('course_id', courseId)
  if (error) throw error

  // deno-lint-ignore no-explicit-any
  const rows = (data ?? []).map((r: any) => r.student).filter(Boolean)
    .sort((a: { surname: string }, b: { surname: string }) => a.surname.localeCompare(b.surname))
  return json({
    // deno-lint-ignore no-explicit-any
    data: rows.map((s: any) => ({
      course_catalog_id: String(courseId), student_id: String(s.id), codigo: s.codigo ?? '',
      firstname: s.firstname, surname: s.surname, email: s.email,
    })),
  })
})
