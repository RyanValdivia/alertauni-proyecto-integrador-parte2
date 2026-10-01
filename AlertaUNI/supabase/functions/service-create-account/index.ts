// Contrato: body GoogleAccountRequest. El cliente solo mira el status (200/201 = Boolean true).
import { withHandler, readBody } from "../_shared/handler.ts";
import { getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { email: string; firstname: string; surname: string; user_type: string };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);

  const db = serviceClient();
  const { error } = await db.from("profile").upsert({
    id: caller.id,
    email: body.email || caller.email,
    firstname: body.firstname,
    surname: body.surname,
    user_type: body.user_type,
  });

  if (error) throw error;
  return okResponse({ ok: true }, 201);
}));
