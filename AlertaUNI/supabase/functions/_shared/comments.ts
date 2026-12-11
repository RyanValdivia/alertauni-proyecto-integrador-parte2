import { canSeePost, Ctx, HttpError, json, myCourseIds, num, text } from './ctx.ts'

/** Carga un anuncio y comprueba que el usuario puede verlo (curso propio + regla de privacidad). */
export async function visiblePost(c: Ctx, postId: number) {
  const { data: post } = await c.db.from('post')
    .select('id, course_id, is_private, recipient_id, allow_comments').eq('id', postId).maybeSingle()
  if (!post || !canSeePost(c, post, await myCourseIds(c))) {
    throw new HttpError(404, 'POST_NOT_FOUND', 'El anuncio no existe o no tienes acceso')
  }
  return post
}

/** Inserta un comentario (publico o privado) en un anuncio visible que admite comentarios. */
export async function addComment(c: Ctx, body: Record<string, unknown>, forcePrivate: boolean) {
  const postId = num(body.post_id, 'post_id')
  const content = text(body.content, 'content', 1000)
  const post = await visiblePost(c, postId)
  if (!post.allow_comments) throw new HttpError(403, 'COMMENTS_DISABLED', 'Este anuncio no admite comentarios')

  const { data, error } = await c.db.from('comment').insert({
    post_id: postId, author_id: c.profile.id,
    author_name: `${c.profile.firstname} ${c.profile.surname}`.trim(),
    email: c.profile.email, content, is_private: forcePrivate || body.is_private === true,
  }).select('id').single()
  if (error) throw error
  return json({ data: { id: data.id } }, 201)
}
