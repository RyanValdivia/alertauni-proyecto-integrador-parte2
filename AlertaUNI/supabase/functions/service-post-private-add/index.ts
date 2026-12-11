// Anuncio privado para UN estudiante matriculado en el curso. Solo el docente del curso. Idempotente por client_id.
import { authProfile, fmtDate, HttpError, json, num, priorityToDb, readBody, serveFn, text } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  if (c.role !== 'PROFESSOR') throw new HttpError(403, 'FORBIDDEN', 'Solo un docente puede enviar anuncios privados')

  const b = await readBody<Record<string, unknown>>(req)
  const courseId = num(b.course_catalog_id, 'course_catalog_id')
  const receiverId = num(b.receiver_private, 'receiver_private')
  const title = text(b.title, 'title', 200)
  const content = text(b.content, 'content', 2000)
  const clientId = typeof b.client_id === 'string' && b.client_id ? b.client_id : null

  const { data: course } = await c.db.from('course_catalog').select('id, teacher_id').eq('id', courseId).maybeSingle()
  if (!course) throw new HttpError(404, 'COURSE_NOT_FOUND', 'El curso no existe')
  if (course.teacher_id !== c.profile.id) throw new HttpError(403, 'FORBIDDEN', 'No dictas este curso')

  const { data: enr } = await c.db.from('student_enrollment').select('id').eq('course_id', courseId).eq('student_id', receiverId).maybeSingle()
  if (!enr) throw new HttpError(400, 'NOT_ENROLLED', 'El estudiante no está matriculado en este curso')

  if (clientId) {
    const dup = await c.db.from('post').select('published_date').eq('client_id', clientId).maybeSingle()
    if (dup.data) return json({ data: { published: fmtDate(dup.data.published_date) } })
  }

  const { data, error } = await c.db.from('post').insert({
    course_id: courseId, author_id: c.profile.id, recipient_id: receiverId, title, content,
    priority: priorityToDb(b.priority as string), is_private: true,
    allow_comments: b.allow_comments !== false, client_id: clientId,
  }).select('published_date').single()

  if (error) {
    if (error.code === '23505' && clientId) {
      const again = await c.db.from('post').select('published_date').eq('client_id', clientId).single()
      if (again.data) return json({ data: { published: fmtDate(again.data.published_date) } })
    }
    throw error
  }
  return json({ data: { published: fmtDate(data.published_date) } }, 201)
})
