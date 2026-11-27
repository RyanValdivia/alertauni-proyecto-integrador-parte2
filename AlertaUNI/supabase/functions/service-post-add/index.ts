// Contrato: body PostRequest { course_catalog_id, title, content, is_private, allow_comments }
// 200 -> { data: PostAddResponse { post_id, created_at } }
// Solo el docente dueño del curso puede publicar (regla de servidor; la UI
// hoy no lo valida -- ver hallazgo #2 del analisis de P2).
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = {
  course_catalog_id: string;
  title: string;
  content: string;
  is_private: boolean;
  allow_comments: boolean;
};

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);
  const db = serviceClient();

  const { data: course, error: courseErr } = await db
    .from("course_catalog")
    .select("teacher_id")
    .eq("course_catalog_id", body.course_catalog_id)
    .maybeSingle();
  if (courseErr) throw courseErr;
  if (!course) throw new BackendError("COURSE_NOT_FOUND", "Curso no encontrado.", 404);
  if (course.teacher_id !== caller.id) {
    throw new BackendError("FORBIDDEN", "Solo el docente del curso puede publicar.", 401);
  }

  const { data, error } = await db
    .from("post")
    .insert({
      course_catalog_id: body.course_catalog_id,
      author_id: caller.id,
      title: body.title,
      content: body.content,
      is_private: body.is_private ?? false,
      allow_comments: body.allow_comments ?? true,
    })
    .select("post_id, created_at")
    .single();
  if (error) throw error;

  return okResponse({ post_id: data.post_id, created_at: data.created_at }, 201);
}));
