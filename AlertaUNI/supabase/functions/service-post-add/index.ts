// Publica un anuncio para todo el curso. Solo el docente de ese curso. Idempotente por client_id: un reintento
// del mismo envio devuelve el anuncio ya creado en vez de duplicarlo (Parte 3, 3.3).
import { authProfile, HttpError, json, num, priorityToDb, readBody, serveFn, text } from '../_shared/ctx.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  if (c.role !== 'PROFESSOR') throw new HttpError(403, 'FORBIDDEN', 'Solo un docente puede publicar anuncios')

  const b = await readBody<Record<string, unknown>>(req)
  const courseId = num(b.course_catalog_id, 'course_catalog_id')
  const title = text(b.title, 'title', 200)
  const content = text(b.content, 'content', 2000)
  const clientId = typeof b.client_id === 'string' && b.client_id ? b.client_id : null

  const { data: course } = await c.db.from('course_catalog').select('id, teacher_id').eq('id', courseId).maybeSingle()
  if (!course) throw new HttpError(404, 'COURSE_NOT_FOUND', 'El curso no existe')
  if (course.teacher_id !== c.profile.id) throw new HttpError(403, 'FORBIDDEN', 'No dictas este curso')

  if (clientId) {
    const dup = await c.db.from('post').select('id, published_date').eq('client_id', clientId).maybeSingle()
    if (dup.data) return json({ data: { post_id: dup.data.id, created_at: dup.data.published_date } })
  }

  const { data, error } = await c.db.from('post').insert({
    course_id: courseId, author_id: c.profile.id, title, content,
    priority: priorityToDb(b.priority as string), is_private: false, recipient_id: null,
    allow_comments: b.allow_comments !== false, client_id: clientId,
  }).select('id, published_date').single()

  if (error) {
    if (error.code === '23505' && clientId) { // carrera entre dos reintentos: gana el primero
      const again = await c.db.from('post').select('id, published_date').eq('client_id', clientId).single()
      if (again.data) return json({ data: { post_id: again.data.id, created_at: again.data.published_date } })
    }
    throw error
  }
  return json({ data: { post_id: data.id, created_at: data.published_date } }, 201)
})
