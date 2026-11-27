// Contrato: body CommentDto { post_id: Int }. 200 -> { data: CommentResponse[] }
// CommentResponse: id, post_id, author_name, content, email, published_date
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, formatDate, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { post_id: number };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const { post_id } = await readBody<Body>(req);
  const db = serviceClient();

  const { data: post, error: postErr } = await db
    .from("post")
    .select("is_private, author_id, receiver_private, course_catalog_id")
    .eq("post_id", post_id)
    .maybeSingle();
  if (postErr) throw postErr;
  if (!post) throw new BackendError("POST_NOT_FOUND", "Anuncio no encontrado.", 404);
  if (post.is_private && post.author_id !== caller.id && post.receiver_private !== caller.id) {
    throw new BackendError("FORBIDDEN", "No tienes acceso a este anuncio.", 401);
  }

  const { data: comments, error } = await db
    .from("comment")
    .select("id, post_id, content, created_at, author:author_id ( firstname, surname, email )")
    .eq("post_id", post_id)
    .order("created_at", { ascending: true });
  if (error) throw error;

  const result = (comments ?? []).map((c) => ({
    id: c.id,
    post_id: c.post_id,
    author_name: c.author ? `${c.author.firstname} ${c.author.surname}`.trim() : "",
    content: c.content,
    email: c.author?.email ?? "",
    published_date: formatDate(c.created_at),
  }));

  return okResponse(result);
}));
