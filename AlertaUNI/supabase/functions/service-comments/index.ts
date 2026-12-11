// Comentarios de UN anuncio, en orden cronologico (los nuevos al final). Se descargan solo al abrir ese anuncio.
// Los comentarios privados solo los ven su autor y el docente.
import { authProfile, fmtDate, json, num, readBody, serveFn } from '../_shared/ctx.ts'
import { visiblePost } from '../_shared/comments.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const body = await readBody<{ post_id?: number | string }>(req)
  const postId = num(body.post_id, 'post_id')
  await visiblePost(c, postId)

  const { data, error } = await c.db.from('comment')
    .select('id, post_id, author_id, author_name, email, content, is_private, published_date')
    .eq('post_id', postId).order('published_date', { ascending: true }).order('id', { ascending: true })
  if (error) throw error

  const rows = (data ?? []).filter((k) => !k.is_private || c.role === 'PROFESSOR' || k.author_id === c.profile.id)
  return json({
    data: rows.map((k) => ({
      id: k.id, post_id: k.post_id, author_name: k.author_name || 'Usuario', content: k.content,
      email: k.email, published_date: fmtDate(k.published_date),
    })),
  })
})
