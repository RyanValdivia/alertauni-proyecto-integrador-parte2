// Contrato: body CourseEnrollRequest { course_catalog_id }.
// 200 -> { data: CourseEnrollResponse { created_at } }
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { course_catalog_id: string };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const { course_catalog_id } = await readBody<Body>(req);
  const db = serviceClient();

  const { data: course } = await db
    .from("course_catalog")
    .select("course_catalog_id")
    .eq("course_catalog_id", course_catalog_id)
    .maybeSingle();
  if (!course) throw new BackendError("COURSE_NOT_FOUND", "Curso no encontrado.", 404);

  const { data, error } = await db
    .from("enrollment")
    .upsert({ course_catalog_id, student_id: caller.id }, { onConflict: "course_catalog_id,student_id" })
    .select("created_at")
    .single();
  if (error) throw error;

  return okResponse({ created_at: data.created_at }, 201);
}));
