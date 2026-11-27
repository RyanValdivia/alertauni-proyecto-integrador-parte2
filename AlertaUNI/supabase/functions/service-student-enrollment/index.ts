// Contrato: sin body. 200 -> { data: StudentEnrollment[] }
// StudentEnrollment: course_catalog_id, course_id, course_code, course_name,
// semester, course_type, group_type, firstname, surname, email (del DOCENTE
// del curso). Usado tanto por el estudiante (sus cursos) como por el
// docente (chips de curso en Contactos).
import { withHandler } from "../_shared/handler.ts";
import { getCaller, okResponse, serviceClient } from "../_shared/client.ts";

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const db = serviceClient();

  const { data: profile } = await db
    .from("profile")
    .select("user_type")
    .eq("id", caller.id)
    .maybeSingle();

  const select = `
    course_catalog_id, course_code, course_name, semester, course_type, group_type,
    teacher:teacher_id ( firstname, surname, email )
  `;

  const query = profile?.user_type === "PROFESSOR"
    ? db.from("course_catalog").select(select).eq("teacher_id", caller.id)
    : db.from("course_catalog").select(
      `${select}, enrollment!inner(student_id)`,
    ).eq("enrollment.student_id", caller.id);

  const { data, error } = await query;
  if (error) throw error;

  const result = (data ?? []).map((c: any) => ({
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
  }));

  return okResponse(result);
}));
