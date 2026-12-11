import { assertEquals, assertThrows } from 'jsr:@std/assert@1'
import { canSeePost, fmtDate, fullName, num, priorityFromDb, priorityToDb, text, toRole, toUserType } from '../functions/_shared/ctx.ts'
import { toEnrollment } from '../functions/_shared/courses.ts'

// deno-lint-ignore no-explicit-any
const ctx = (role: 'PROFESSOR' | 'STUDENT', id: number): any => ({ role, profile: { id } })

Deno.test('fecha en hora de Lima, dd/MM/yyyy HH:mm', () => {
  assertEquals(fmtDate('2026-12-10T01:45:00Z'), '09/12/2026 20:45') // UTC-5
})
Deno.test('prioridad app <-> base', () => {
  assertEquals(priorityToDb('high'), 'ALTA'); assertEquals(priorityToDb('low'), 'BAJA')
  assertEquals(priorityToDb('xyz'), 'MEDIA'); assertEquals(priorityToDb(undefined), 'MEDIA')
  assertEquals(priorityFromDb('ALTA'), 'high'); assertEquals(priorityFromDb('MEDIA'), 'medium'); assertEquals(priorityFromDb(null), 'medium')
})
Deno.test('roles', () => {
  assertEquals(toRole('teacher'), 'PROFESSOR'); assertEquals(toRole('student'), 'STUDENT')
  assertEquals(toUserType('teacher'), 1); assertEquals(toUserType('student'), 2)
  assertEquals(fullName({ firstname: 'Ana', surname: 'Perez' }), 'Ana Perez'); assertEquals(fullName(null), '')
})
Deno.test('validaciones', () => {
  assertEquals(num('7', 'x'), 7)
  assertThrows(() => num('abc', 'x')); assertThrows(() => num(0, 'x')); assertThrows(() => num(undefined, 'x'))
  assertEquals(text('  hola ', 'x'), 'hola')
  assertThrows(() => text('   ', 'x')); assertThrows(() => text('a'.repeat(11), 'x', 10))
})
Deno.test('visibilidad de anuncios', () => {
  const pub = { course_id: 1, is_private: false, recipient_id: null }
  const priv = { course_id: 1, is_private: true, recipient_id: 4 }
  assertEquals(canSeePost(ctx('PROFESSOR', 1), priv, [1]), true)           // el docente ve todo en su curso
  assertEquals(canSeePost(ctx('PROFESSOR', 3), pub, [2]), false)           // otro curso
  assertEquals(canSeePost(ctx('STUDENT', 4), priv, [1]), true)             // destinatario
  assertEquals(canSeePost(ctx('STUDENT', 5), priv, [1]), false)            // otro alumno del curso
  assertEquals(canSeePost(ctx('STUDENT', 5), pub, [1]), true)              // público del curso
  assertEquals(canSeePost(ctx('STUDENT', 5), pub, [2]), false)             // público de curso ajeno
})
Deno.test('JSON de curso = StudentEnrollment de la app', () => {
  const e = toEnrollment({ id: 1, code: 'IDNP', name: 'N', semester: '2026-B', course_type: 'Teoría', group_type: 'A', teacher: { firstname: 'E', surname: 'S', email: 'e@x' } })
  assertEquals(Object.keys(e).sort(), ['course_catalog_id', 'course_code', 'course_id', 'course_name', 'course_type', 'email', 'firstname', 'group_type', 'semester', 'surname'])
  assertEquals(typeof e.course_catalog_id, 'string') // la app lo declara String
})
