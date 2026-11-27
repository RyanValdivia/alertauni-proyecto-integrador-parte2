// Contrato: sin body. 200 -> { data: NotificationItem[] } (mas recientes primero)
// NotificationItem { id, title, message, course_code, read, created_at }
import { withHandler } from "../_shared/handler.ts";
import { getCaller, okResponse, serviceClient } from "../_shared/client.ts";

Deno.serve(withHandler(async (req) => {
  const caller = await getCaller(req);
  const db = serviceClient();

  const { data, error } = await db
    .from("notification")
    .select("id, title, message, course_code, read, created_at")
    .eq("user_id", caller.id)
    .order("created_at", { ascending: false })
    .limit(200);
  if (error) throw error;

  return okResponse(data ?? []);
}));
