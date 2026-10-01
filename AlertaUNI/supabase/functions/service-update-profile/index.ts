// Contrato: body GoogleAccountRequest { email, firstname, surname, user_type }
// 200 -> { data: { email, user_type: Int, created_at } }
import { withHandler, readBody } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

type Body = { email: string; firstname: string; surname: string; user_type: string };

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const body = await readBody<Body>(req);

  if (!body.user_type || !["PROFESSOR", "STUDENT"].includes(body.user_type)) {
    throw new BackendError("INVALID_USER_TYPE", "user_type debe ser PROFESSOR o STUDENT.", 400);
  }

  const db = serviceClient();
  const { data, error } = await db
    .from("profile")
    .upsert({
      id: caller.id,
      email: body.email || caller.email,
      firstname: body.firstname,
      surname: body.surname,
      user_type: body.user_type,
    })
    .select("email, user_type, created_at")
    .single();

  if (error) throw error;

  return okResponse({
    email: data.email,
    user_type: data.user_type === "PROFESSOR" ? 1 : 2,
    created_at: data.created_at,
  });
}));
