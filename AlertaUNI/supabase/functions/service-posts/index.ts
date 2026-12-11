// Anuncios que le corresponden al usuario. Con { post_id } devuelve solo ese anuncio (lo usa el muro en tiempo real,
// la apertura desde una notificacion y la pantalla de comentarios para saber si admiten comentarios).
import { authProfile, json, readBody, serveFn } from '../_shared/ctx.ts'
import { fetchPosts } from '../_shared/posts.ts'

serveFn(async (req) => {
  const c = await authProfile(req)
  const body = await readBody<{ post_id?: number | string }>(req)
  return json({ data: await fetchPosts(c, body.post_id ? Number(body.post_id) : undefined) })
})
