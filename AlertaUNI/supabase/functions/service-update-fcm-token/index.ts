// Contrato: body { fcmToken: string }. 200 -> { data: { ok: true } }
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { fcmToken: string };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);

  if (!body.fcmToken) {
    throw new BackendError("INVALID_FCM_TOKEN", "fcmToken es obligatorio.", 400);
  }

  const db = serviceClient();
  const { error } = await db
    .from("profile")
    .update({ fcm_token: body.fcmToken })
    .eq("id", caller.id);

  if (error) throw error;

  return okResponse({ ok: true });
}));
