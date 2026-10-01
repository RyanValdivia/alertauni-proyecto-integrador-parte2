// Igual que service-comment-add, pero fuerza is_private = true.
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { post_id: string; content: string };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);
  const postId = Number(body.post_id);
  const db = serviceClient();

  const { data: post, error: postErr } = await db
    .from("post")
    .select("author_id, receiver_private")
    .eq("post_id", postId)
    .maybeSingle();
  if (postErr) throw postErr;
  if (!post) throw new BackendError("POST_NOT_FOUND", "Anuncio no encontrado.", 404);
  if (post.author_id !== caller.id && post.receiver_private !== caller.id) {
    throw new BackendError("FORBIDDEN", "No tienes acceso a este anuncio.", 401);
  }

  const { error } = await db.from("comment").insert({
    post_id: postId,
    author_id: caller.id,
    content: body.content,
    is_private: true,
  });
  if (error) throw error;

  return okResponse({ ok: true }, 201);
}));
