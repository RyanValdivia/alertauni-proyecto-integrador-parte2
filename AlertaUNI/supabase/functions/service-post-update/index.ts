// El docente archiva/desarchiva un anuncio de SU curso y/o activa/desactiva sus comentarios.
// Body: { post_id, archived?: boolean, allow_comments?: boolean }. Devuelve el anuncio actualizado (formato PostEntity).
import { authProfile, HttpError, json, num, readBody, serveFn } from '../_shared/ctx.ts'
import { fetchPosts } from '../_shared/posts.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  if (c.role !== 'PROFESSOR') throw new HttpError(403, 'FORBIDDEN', 'Solo un docente puede modificar anuncios')

  const b = await readBody<{ post_id?: number | string; archived?: unknown; allow_comments?: unknown }>(req)
  const postId = num(b.post_id, 'post_id')

  const changes: Record<string, boolean> = {}
  if (typeof b.archived === 'boolean') changes.archived = b.archived
  if (typeof b.allow_comments === 'boolean') changes.allow_comments = b.allow_comments
  if (Object.keys(changes).length === 0) {
    throw new HttpError(400, 'BAD_REQUEST', 'Indica archived y/o allow_comments (booleanos)')
  }

  // deno-lint-ignore no-explicit-any
  const { data: post } = await c.db.from('post').select('id, course:course_catalog(teacher_id)').eq('id', postId).maybeSingle() as any
  if (!post) throw new HttpError(404, 'POST_NOT_FOUND', 'El anuncio no existe')
  if (post.course?.teacher_id !== c.profile.id) throw new HttpError(403, 'FORBIDDEN', 'No dictas el curso de este anuncio')

  const { error } = await c.db.from('post').update(changes).eq('id', postId)
  if (error) throw error

  const [updated] = await fetchPosts(c, postId)
  return json({ data: updated })
})
