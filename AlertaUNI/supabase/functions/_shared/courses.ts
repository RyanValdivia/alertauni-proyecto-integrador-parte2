// Forma de curso que la app espera (StudentEnrollment): datos del curso + datos del docente.
// deno-lint-ignore no-explicit-any
export function toEnrollment(course: any) {
  return {
    course_catalog_id: String(course.id),
    course_id: String(course.id),
    course_code: course.code,
    course_name: course.name,
    semester: course.semester,
    course_type: course.course_type,
    group_type: course.group_type,
    firstname: course.teacher?.firstname ?? '',
    surname: course.teacher?.surname ?? '',
    email: course.teacher?.email ?? '',
  }
}

export const COURSE_SELECT =
  'id, code, name, semester, course_type, group_type, teacher:user_profile!course_catalog_teacher_id_fkey(firstname, surname, email)'
