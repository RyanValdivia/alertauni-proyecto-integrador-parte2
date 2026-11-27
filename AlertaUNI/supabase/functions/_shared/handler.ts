import { corsHeaders, errorResponse } from "./client.ts";

/** Envuelve una function: maneja preflight CORS y convierte cualquier
 *  excepción en la forma { code, message } que `safeInvoke` (Kotlin) parsea. */
export function withHandler(
  fn: (req: Request) => Promise<Response>,
): (req: Request) => Promise<Response> {
  return async (req: Request) => {
    if (req.method === "OPTIONS") {
      return new Response("ok", { headers: corsHeaders });
    }
    try {
      return await fn(req);
    } catch (e) {
      return errorResponse(e);
    }
  };
}

export async function readBody<T>(req: Request): Promise<T> {
  try {
    return (await req.json()) as T;
  } catch {
    return {} as T;
  }
}
