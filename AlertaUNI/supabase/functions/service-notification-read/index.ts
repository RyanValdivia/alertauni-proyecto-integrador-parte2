// Contrato: body { id?: number, read?: boolean }. Sin id => marca TODAS como leidas.
// 200 -> { data: { ok: true } }
import { withHandler, readBody } from "../_shared/handler.ts";
import { getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { id?: number; read?: boolean };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);
  const db = serviceClient();

  let q = db.from("notification").update({ read: body.read ?? true }).eq("user_id", caller.id);
  if (body.id != null) q = q.eq("id", body.id);

  const { error } = await q;
  if (error) throw error;

  return okResponse({ ok: true });
}));
