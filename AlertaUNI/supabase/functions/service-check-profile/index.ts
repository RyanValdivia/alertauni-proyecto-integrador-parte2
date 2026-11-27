// Contrato: sin body. 200 -> { data: { user_email, user_type } }
// 404 { code: "PROFILE_NOT_FOUND" } -> el cliente dispara AppEvent.NavigateToCompleteProfile.
import { withHandler } from "../_shared/handler.ts";
import { BackendError, getCaller, okResponse, serviceClient } from "../_shared/client.ts";

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const db = serviceClient();

  const { data: profile, error } = await db
    .from("profile")
    .select("email, user_type")
    .eq("id", caller.id)
    .maybeSingle();

  if (error) throw error;
  if (!profile) {
    throw new BackendError("PROFILE_NOT_FOUND", "Perfil no registrado.", 404);
  }

  return okResponse({ user_email: profile.email, user_type: profile.user_type });
}));
