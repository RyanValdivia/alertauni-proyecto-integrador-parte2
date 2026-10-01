// Contrato: body PostPrivateRequest
// { course_catalog_id, title, content, receiver_private, allow_comments }
// receiver_private = profile.id (uuid) del estudiante destinatario.
// 200 -> { data: PostPrivateResponse { published } }
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = {
  course_catalog_id: string;
  title: string;
  content: string;
  receiver_private: string;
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
    throw new BackendError("FORBIDDEN", "Solo el docente del curso puede escribir en privado.", 401);
  }

  const { data, error } = await db
    .from("post")
    .insert({
      course_catalog_id: body.course_catalog_id,
      author_id: caller.id,
      title: body.title,
      content: body.content,
      is_private: true,
      receiver_private: body.receiver_private,
      allow_comments: body.allow_comments ?? true,
    })
    .select("created_at")
    .single();
  if (error) throw error;

  return okResponse({ published: data.created_at }, 201);
}));
