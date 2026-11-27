// Contrato: sin body. 200 -> { data: CatalogCourseEntity[] }
// CatalogCourseEntity: course_catalog_id(id), course_code, course_name.
// Cursos que el caller DICTA (para el desplegable de "Nuevo anuncio").
import { withHandler } from "../_shared/handler.ts";
import { getCaller, okResponse, serviceClient } from "../_shared/client.ts";

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const db = serviceClient();

  const { data, error } = await db
    .from("course_catalog")
    .select("course_catalog_id, course_code, course_name")
    .eq("teacher_id", caller.id);
  if (error) throw error;

  return okResponse(data ?? []);
}));
