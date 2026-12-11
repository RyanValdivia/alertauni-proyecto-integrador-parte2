-- Push real (FCM): al insertarse una fila en `notification`, la base llama (pg_net) a la Edge Function service-push-send,
-- que envia el push al dispositivo del destinatario. Migracion aditiva e idempotente; NO contiene secretos.
--
-- La URL de la funcion y el secreto compartido se guardan en Supabase Vault (no en este archivo):
--   select vault.create_secret('https://<ref>.supabase.co/functions/v1/service-push-send', 'push_function_url');
--   select vault.create_secret('<secreto aleatorio>', 'push_webhook_secret');   -- el mismo valor en el secreto de la funcion PUSH_WEBHOOK_SECRET
-- Si falta alguno de los dos, el trigger no hace nada (la alerta se guarda igual).

create extension if not exists pg_net with schema extensions;

create or replace function public.push_on_notification() returns trigger
language plpgsql security definer set search_path = public, extensions, net, vault as $$
declare
    v_url    text;
    v_secret text;
begin
    select decrypted_secret into v_url    from vault.decrypted_secrets where name = 'push_function_url';
    select decrypted_secret into v_secret from vault.decrypted_secrets where name = 'push_webhook_secret';
    if v_url is null or v_secret is null then
        return new;
    end if;

    perform net.http_post(
        url     := v_url,
        body    := jsonb_build_object('notification_id', new.id),
        headers := jsonb_build_object('Content-Type', 'application/json', 'x-webhook-secret', v_secret)
    );
    return new;
exception when others then
    -- un fallo del push NUNCA debe impedir que la alerta se guarde
    return new;
end $$;

revoke all on function public.push_on_notification() from public, anon, authenticated;

drop trigger if exists tr_push_on_notification on public.notification;
create trigger tr_push_on_notification after insert on public.notification
    for each row execute function public.push_on_notification();
