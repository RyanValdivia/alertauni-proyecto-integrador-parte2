// Utilidades compartidas por las Edge Functions de AlertaUNI.
// Esquema objetivo: user_profile / course_catalog / student_enrollment / post / comment / notification (ids enteros).
// Las funciones validan el JWT del usuario y acceden a la base con la service role (el RLS bloquea el acceso directo).
import { createClient, SupabaseClient, User } from 'https://esm.sh/@supabase/supabase-js@2'

const headers = {
  'Content-Type': 'application/json',
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

export class HttpError extends Error {
  constructor(public status: number, public code: string, message: string) { super(message) }
}

export const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers })

/** Envuelve una funcion: CORS, errores uniformes `{code, message}` (formato que la app espera). */
export function serveFn(fn: (req: Request) => Promise<Response>) {
  Deno.serve(async (req) => {
    if (req.method === 'OPTIONS') return new Response('ok', { headers })
    try {
      return await fn(req)
    } catch (e) {
      if (e instanceof HttpError) return json({ code: e.code, message: e.message }, e.status)
      console.error(e)
      return json({ code: 'INTERNAL_ERROR', message: String((e as Error)?.message ?? e) }, 500)
    }
  })
}

export type Role = 'PROFESSOR' | 'STUDENT'
export interface Profile {
  id: number; user_uid: string | null; email: string; firstname: string; surname: string
  role: 'teacher' | 'student'; fcm_token?: string | null; codigo?: string | null; created_at: string
}
export interface Ctx { db: SupabaseClient; user: User; profile: Profile; role: Role; userType: 1 | 2 }

export const toRole = (r: string): Role => (r === 'teacher' ? 'PROFESSOR' : 'STUDENT')
export const toUserType = (r: string): 1 | 2 => (r === 'teacher' ? 1 : 2)
export const fullName = (p?: { firstname?: string; surname?: string } | null) =>
  `${p?.firstname ?? ''} ${p?.surname ?? ''}`.trim()

export function adminClient(): SupabaseClient {
  return createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!, {
    auth: { persistSession: false, autoRefreshToken: false },
  })
}

/** Usuario autenticado (sin exigir perfil). */
export async function authUser(req: Request) {
  const token = (req.headers.get('Authorization') ?? '').replace(/^Bearer\s+/i, '')
  if (!token) throw new HttpError(401, 'UNAUTHORIZED', 'Falta el token de sesión')
  const db = adminClient()
  const { data, error } = await db.auth.getUser(token)
  if (error || !data.user) throw new HttpError(401, 'UNAUTHORIZED', 'Token inválido o vencido')
  return { db, user: data.user }
}

/** Busca el perfil por user_uid; si aun no esta enlazado, por correo, y lo enlaza (primer inicio de sesion). */
export async function findProfile(db: SupabaseClient, user: User): Promise<Profile | null> {
  const byUid = await db.from('user_profile').select('*').eq('user_uid', user.id).maybeSingle()
  if (byUid.data) return byUid.data as Profile
  const email = (user.email ?? '').toLowerCase()
  if (!email) return null
  const byEmail = await db.from('user_profile').select('*').ilike('email', email).maybeSingle()
  if (!byEmail.data) return null
  const linked = await db.from('user_profile').update({ user_uid: user.id }).eq('id', byEmail.data.id).select('*').single()
  return (linked.data ?? byEmail.data) as Profile
}

/** Usuario autenticado con perfil completo (404 PROFILE_NOT_FOUND si aun no lo tiene). */
export async function authProfile(req: Request): Promise<Ctx> {
  const { db, user } = await authUser(req)
  const profile = await findProfile(db, user)
  if (!profile) throw new HttpError(404, 'PROFILE_NOT_FOUND', 'El perfil no existe')
  return { db, user, profile, role: toRole(profile.role), userType: toUserType(profile.role) }
}

export async function readBody<T = Record<string, unknown>>(req: Request): Promise<T> {
  try { return (await req.json()) as T } catch { return {} as T }
}

const LIMA = 'America/Lima'
/** dd/MM/yyyy HH:mm en hora de Lima (formato que la app sabe ordenar). */
export function fmtDate(iso: string): string {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: LIMA, day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false,
  }).formatToParts(new Date(iso))
  const g = (t: string) => parts.find((p) => p.type === t)?.value ?? ''
  return `${g('day')}/${g('month')}/${g('year')} ${g('hour')}:${g('minute')}`
}

// Prioridad: la app usa high|medium|low; la base guarda ALTA|MEDIA|BAJA.
const TO_DB: Record<string, string> = { high: 'ALTA', medium: 'MEDIA', low: 'BAJA' }
const FROM_DB: Record<string, string> = { ALTA: 'high', MEDIA: 'medium', BAJA: 'low' }
export const priorityToDb = (p?: string) => TO_DB[(p ?? '').toLowerCase()] ?? 'MEDIA'
export const priorityFromDb = (p?: string | null) => FROM_DB[(p ?? '').toUpperCase()] ?? 'medium'

export const num = (v: unknown, field: string): number => {
  const n = Number(v)
  if (!Number.isInteger(n) || n <= 0) throw new HttpError(400, 'BAD_REQUEST', `${field} inválido`)
  return n
}

export const text = (v: unknown, field: string, max = 4000): string => {
  const s = typeof v === 'string' ? v.trim() : ''
  if (!s) throw new HttpError(400, 'BAD_REQUEST', `${field} es obligatorio`)
  if (s.length > max) throw new HttpError(400, 'BAD_REQUEST', `${field} supera ${max} caracteres`)
  return s
}

/** Ids de los cursos del usuario: los que dicta (docente) o en los que esta matriculado (estudiante). */
export async function myCourseIds(c: Ctx): Promise<number[]> {
  if (c.role === 'PROFESSOR') {
    const { data } = await c.db.from('course_catalog').select('id').eq('teacher_id', c.profile.id)
    return (data ?? []).map((r) => r.id as number)
  }
  const { data } = await c.db.from('student_enrollment').select('course_id').eq('student_id', c.profile.id)
  return (data ?? []).map((r) => r.course_id as number)
}

/** Reglas de visibilidad de un anuncio (las mismas que la politica RLS `can_see_post`). */
export function canSeePost(c: Ctx, post: { course_id: number; is_private: boolean; recipient_id: number | null }, courseIds: number[]) {
  if (!courseIds.includes(post.course_id)) return false
  if (c.role === 'PROFESSOR') return true
  return !post.is_private || post.recipient_id === c.profile.id
}
