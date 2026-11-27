// Helpers compartidos por todas las Edge Functions de AlertaUNI.
import { createClient, SupabaseClient } from "jsr:@supabase/supabase-js@2";

export const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

/** Cliente con la service role key: bypassa RLS, para leer/escribir libremente
 *  una vez que la function ya validó quién llama y qué puede hacer. */
export function serviceClient(): SupabaseClient {
  return createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
  );
}

/** Cliente con el JWT del usuario que llama, solo para validar sesión. */
function callerClient(req: Request): SupabaseClient {
  return createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_ANON_KEY")!,
    { global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } } },
  );
}

export type Caller = { id: string; email: string };

/** Lanza si no hay sesión válida; el caller SIEMPRE llega con JWT porque
 *  el cliente Android ya inició sesión con Supabase Auth (Google). */
export async function getCaller(req: Request): Promise<Caller> {
  const { data, error } = await callerClient(req).auth.getUser();
  if (error || !data.user?.email) {
    throw new BackendError("UNAUTHORIZED", "Sesión inválida o expirada.");
  }
  return { id: data.user.id, email: data.user.email };
}

export class BackendError extends Error {
  code: string;
  status: number;
  constructor(code: string, message: string, status = 401) {
    super(message);
    this.code = code;
    this.status = status;
  }
}

export function okResponse(data: unknown, status = 200): Response {
  return new Response(JSON.stringify({ data }), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

export function errorResponse(e: unknown): Response {
  if (e instanceof BackendError) {
    return new Response(
      JSON.stringify({ code: e.code, message: e.message }),
      {
        status: e.status,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      },
    );
  }
  console.error(e);
  return new Response(
    JSON.stringify({ code: "INTERNAL_ERROR", message: String(e) }),
    { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
  );
}

/** dd/MM/yyyy, como ya lo esperan las pantallas (MessageCard, MessageBubble). */
export function formatDate(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`;
}
