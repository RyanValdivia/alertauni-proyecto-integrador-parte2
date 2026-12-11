import { Ctx, fmtDate, fullName, myCourseIds, priorityFromDb } from './ctx.ts'

const POST_SELECT = `id, course_id, title, content, priority, is_private, allow_comments, archived, published_date, recipient_id,
  course:course_catalog(code, name),
  author:user_profile!post_author_id_fkey(firstname, surname, role),
  recipient:user_profile!post_recipient_id_fkey(firstname, surname)`

/**
 * Anuncios que le corresponden al usuario, en el formato que espera la app (PostEntity).
 * Docente: todos los de sus cursos. Estudiante: los publicos de sus cursos y los privados dirigidos a el.
 * Con `postId` devuelve solo ese anuncio (si el usuario puede verlo).
 */
export async function fetchPosts(c: Ctx, postId?: number) {
  const courseIds = await myCourseIds(c)
  if (courseIds.length === 0) return []

  let q = c.db.from('post').select(POST_SELECT)
    .in('course_id', courseIds)
    .order('published_date', { ascending: false })
    .order('id', { ascending: false })
    .limit(300)
  if (c.role === 'STUDENT') q = q.or(`is_private.eq.false,recipient_id.eq.${c.profile.id}`)
  if (postId) q = q.eq('id', postId)

  const { data: rows, error } = await q
  if (error) throw error

  const ids = (rows ?? []).map((r) => r.id)
  const counts = new Map<number, number>()
  if (ids.length) {
    const { data: cm } = await c.db.from('comment').select('post_id, author_id, is_private').in('post_id', ids)
    for (const k of cm ?? []) {
      const visible = !k.is_private || c.role === 'PROFESSOR' || k.author_id === c.profile.id
      if (visible) counts.set(k.post_id, (counts.get(k.post_id) ?? 0) + 1)
    }
  }

  // deno-lint-ignore no-explicit-any
  return (rows ?? []).map((r: any) => ({
    post_id: r.id,
    author_name: fullName(r.author) || 'Docente',
    author_type: r.author?.role === 'student' ? 2 : 1,
    course_code: r.course?.code ?? '',
    course_name: r.course?.name ?? '',
    title: r.title,
    content: r.content,
    allow_comments: r.allow_comments,
    archived: r.archived,
    count_comments: counts.get(r.id) ?? 0,
    is_private: r.is_private,
    published: fmtDate(r.published_date),
    receiver_private: fullName(r.recipient),
    priority: priorityFromDb(r.priority),
  }))
}
