// Contrato: body CourseCatalogRequest { course_catalog_id }.
// 200 -> { data: StudentEntity[] }
// StudentEntity: course_catalog_id, student_id, codigo, firstname, surname, email.
// Solo el docente dueño del curso puede listar su roster.
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { course_catalog_id: string | null };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const { course_catalog_id } = await readBody<Body>(req);
  if (!course_catalog_id) {
    throw new BackendError("INVALID_REQUEST", "course_catalog_id requerido.", 400);
  }
  const db = serviceClient();

  const { data: course } = await db
    .from("course_catalog")
    .select("teacher_id")
    .eq("course_catalog_id", course_catalog_id)
    .maybeSingle();
  if (!course) throw new BackendError("COURSE_NOT_FOUND", "Curso no encontrado.", 404);
  if (course.teacher_id !== caller.id) {
    throw new BackendError("FORBIDDEN", "Solo el docente del curso puede ver la lista.", 401);
  }

  const { data, error } = await db
    .from("enrollment")
    .select("course_catalog_id, student:student_id ( id, codigo, firstname, surname, email )")
    .eq("course_catalog_id", course_catalog_id);
  if (error) throw error;

  const result = (data ?? []).map((e: any) => ({
    course_catalog_id: e.course_catalog_id,
    student_id: e.student?.id ?? "",
    codigo: e.student?.codigo ?? "",
    firstname: e.student?.firstname ?? "",
    surname: e.student?.surname ?? "",
    email: e.student?.email ?? "",
  }));

  return okResponse(result);
}));
