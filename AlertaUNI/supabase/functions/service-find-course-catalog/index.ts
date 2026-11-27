// Contrato: body ClassCodeRequest { class_code }. 200 -> { data: StudentEnrollment }
// Usado por busqueda manual Y por el escaner QR (P3): el QR solo trae el
// mismo class_code que hoy se teclea a mano.
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { class_code: string };

Deno.serve(withHandler(async (req) => {
  await getCaller(req); // valida sesión, no se usa el id aquí
  const { class_code } = await readBody<Body>(req);
  const db = serviceClient();

  const { data: c, error } = await db
    .from("course_catalog")
    .select(`
      course_catalog_id, course_code, course_name, semester, course_type, group_type,
      teacher:teacher_id ( firstname, surname, email )
    `)
    .eq("class_code", class_code)
    .maybeSingle();
  if (error) throw error;
  if (!c) throw new BackendError("COURSE_NOT_FOUND", "Código de clase no encontrado.", 404);

  return okResponse({
    course_catalog_id: c.course_catalog_id,
    course_id: c.course_catalog_id,
    course_code: c.course_code,
    course_name: c.course_name,
    semester: c.semester,
    course_type: c.course_type,
    group_type: c.group_type,
    firstname: c.teacher?.firstname ?? "",
    surname: c.teacher?.surname ?? "",
    email: c.teacher?.email ?? "",
  });
}));
