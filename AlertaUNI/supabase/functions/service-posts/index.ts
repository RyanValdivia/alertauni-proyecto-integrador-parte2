// Contrato: sin body. 200 -> { data: PostEntity[] }
// PostEntity: post_id, author_name, author_type, course_code, course_name,
// title, content, allow_comments, count_comments, is_private, published, receiver_private
import { withHandler } from "../_shared/handler.ts";
import { formatDate, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const db = serviceClient();

  // Cursos donde el caller participa: como docente, o inscrito.
  const { data: taught } = await db
    .from("course_catalog")
    .select("course_catalog_id")
    .eq("teacher_id", caller.id);
  const { data: enrolled } = await db
    .from("enrollment")
    .select("course_catalog_id")
    .eq("student_id", caller.id);

  const courseIds = [
    ...new Set([
      ...(taught ?? []).map((c) => c.course_catalog_id),
      ...(enrolled ?? []).map((e) => e.course_catalog_id),
    ]),
  ];
  if (courseIds.length === 0) return okResponse([]);

  const { data: posts, error } = await db
    .from("post")
    .select(`
      post_id, title, content, allow_comments, is_private, receiver_private, created_at,
      author_id,
      course_catalog:course_catalog_id ( course_code, course_name ),
      author:author_id ( firstname, surname, user_type )
    `)
    .in("course_catalog_id", courseIds)
    .order("created_at", { ascending: false });

  if (error) throw error;

  const visible = (posts ?? []).filter((p) =>
    !p.is_private || p.receiver_private === caller.id || p.author_id === caller.id
  );

  // Trae conteo de comentarios en una sola pasada.
  const ids = visible.map((p) => p.post_id);
  const counts = new Map<number, number>();
  if (ids.length) {
    const { data: comments } = await db
      .from("comment")
      .select("post_id")
      .in("post_id", ids);
    for (const c of comments ?? []) {
      counts.set(c.post_id, (counts.get(c.post_id) ?? 0) + 1);
    }
  }

  const result = visible.map((p) => ({
    post_id: p.post_id,
    author_name: p.author ? `${p.author.firstname} ${p.author.surname}`.trim() : "",
    author_type: p.author?.user_type === "PROFESSOR" ? 1 : 2,
    course_code: p.course_catalog?.course_code ?? "",
    course_name: p.course_catalog?.course_name ?? "",
    title: p.title,
    content: p.content,
    allow_comments: p.allow_comments,
    count_comments: counts.get(p.post_id) ?? 0,
    is_private: p.is_private,
    published: formatDate(p.created_at),
    receiver_private: p.receiver_private ?? "",
  }));

  return okResponse(result);
}));
