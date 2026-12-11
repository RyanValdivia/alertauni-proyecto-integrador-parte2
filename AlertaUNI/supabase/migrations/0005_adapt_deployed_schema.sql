-- AlertaUNI - migracion ADITIVA sobre el esquema que ya existe en el proyecto de Supabase del equipo.
--
-- Esquema base (ya desplegado, ids enteros): user_profile, course_catalog, student_enrollment, post, comment
-- + vistas posts_view, comments_view, course_catalog_view, student_enrollment_view, student_course_view.
-- Esta migracion NO borra ni renombra nada: solo agrega columnas, la tabla de notificaciones, el trigger que
-- las genera, RLS/politicas y la publicacion Realtime. Es idempotente (se puede ejecutar varias veces).

-- ---------------------------------------------------------------------------------------------
-- 1. Columnas nuevas
-- ---------------------------------------------------------------------------------------------
alter table public.user_profile add column if not exists fcm_token text;
alter table public.user_profile add column if not exists codigo    text;

alter table public.course_catalog add column if not exists class_code  text;
alter table public.course_catalog add column if not exists semester    text not null default '2026-B';
alter table public.course_catalog add column if not exists course_type text not null default 'Teoría';
alter table public.course_catalog add column if not exists group_type  text not null default 'A';

-- Codigo de clase corto que el estudiante teclea o escanea (QR). Se genera una sola vez para lo existente.
update public.course_catalog
   set class_code = upper(substr(md5(id::text || code), 1, 6))
 where class_code is null;
alter table public.course_catalog alter column class_code set not null;
create unique index if not exists course_catalog_class_code_key on public.course_catalog (class_code);

-- allow_comments: lo envia la app. client_id: identificador generado en el dispositivo; con el indice unico,
-- un reintento del mismo anuncio (Parte 3, 3.3) nunca puede crear un duplicado en el servidor.
alter table public.post add column if not exists allow_comments boolean not null default true;
alter table public.post add column if not exists client_id uuid;
create unique index if not exists post_client_id_key on public.post (client_id) where client_id is not null;
create index if not exists post_course_idx   on public.post (course_id, published_date desc);
create index if not exists comment_post_idx  on public.comment (post_id, published_date);

-- ---------------------------------------------------------------------------------------------
-- 2. Notificaciones
-- ---------------------------------------------------------------------------------------------
create table if not exists public.notification (
    id          bigint generated always as identity primary key,
    user_id     integer not null references public.user_profile(id) on delete cascade,
    post_id     integer references public.post(id) on delete cascade,
    title       text not null,
    message     text not null,
    course_code text not null default '',
    read        boolean not null default false,
    created_at  timestamptz not null default now()
);
create index if not exists notification_user_idx on public.notification (user_id, created_at desc);

-- Al publicarse un anuncio se crea una notificacion (titulo + resumen de maximo 110 caracteres, nunca el
-- contenido completo) para cada persona a la que le corresponde, excepto el autor.
create or replace function public.notify_on_post() returns trigger
language plpgsql security definer set search_path = public as $$
declare
    v_code text;
begin
    select code into v_code from course_catalog where id = new.course_id;

    if new.is_private then
        if new.recipient_id is not null and new.recipient_id is distinct from new.author_id then
            insert into notification (user_id, post_id, title, message, course_code)
            values (new.recipient_id, new.id, new.title, left(new.content, 110), coalesce(v_code, ''));
        end if;
    else
        insert into notification (user_id, post_id, title, message, course_code)
        select e.student_id, new.id, new.title, left(new.content, 110), coalesce(v_code, '')
          from student_enrollment e
         where e.course_id = new.course_id
           and e.student_id is distinct from new.author_id;
    end if;
    return new;
end $$;

drop trigger if exists tr_notify_on_post on public.post;
create trigger tr_notify_on_post after insert on public.post
    for each row execute function public.notify_on_post();

-- ---------------------------------------------------------------------------------------------
-- 3. Seguridad: RLS activado. Las Edge Functions acceden con la service role (la validan por JWT y
--    aplican las reglas de rol); un cliente con solo la anon key ya no puede leer ni escribir tablas.
-- ---------------------------------------------------------------------------------------------
alter table public.user_profile       enable row level security;
alter table public.course_catalog     enable row level security;
alter table public.student_enrollment enable row level security;
alter table public.post               enable row level security;
alter table public.comment            enable row level security;
alter table public.notification       enable row level security;

-- Las vistas deben respetar el RLS de quien consulta (por defecto usan los permisos de su dueno).
alter view public.posts_view              set (security_invoker = true);
alter view public.comments_view           set (security_invoker = true);
alter view public.course_catalog_view     set (security_invoker = true);
alter view public.student_enrollment_view set (security_invoker = true);
alter view public.student_course_view     set (security_invoker = true);

-- Auxiliares (security definer para no depender del RLS de las tablas que consultan).
create or replace function public.current_profile_id() returns integer
language sql stable security definer set search_path = public as $$
    select id from user_profile where user_uid = auth.uid()
$$;

create or replace function public.can_see_post(p public.post) returns boolean
language sql stable security definer set search_path = public as $$
    select exists (
        select 1 from user_profile me
         where me.user_uid = auth.uid()
           and (
               (me.role = 'teacher' and exists (select 1 from course_catalog c where c.id = p.course_id and c.teacher_id = me.id))
               or (me.role = 'student' and (
                       p.recipient_id = me.id
                       or (not p.is_private and exists (select 1 from student_enrollment e where e.course_id = p.course_id and e.student_id = me.id))
                   ))
           )
    )
$$;

revoke all on function public.current_profile_id()        from public, anon;
revoke all on function public.can_see_post(public.post)   from public, anon;
grant execute on function public.current_profile_id()      to authenticated;
grant execute on function public.can_see_post(public.post) to authenticated;

-- Unica politica directa: Realtime solo entrega a cada usuario los anuncios que puede ver.
drop policy if exists "post: solo los que me corresponden" on public.post;
create policy "post: solo los que me corresponden" on public.post
    for select to authenticated using (public.can_see_post(post));

drop policy if exists "notification: las propias" on public.notification;
create policy "notification: las propias" on public.notification
    for select to authenticated using (user_id = public.current_profile_id());

-- ---------------------------------------------------------------------------------------------
-- 4. Realtime sobre post (el muro se actualiza solo)
-- ---------------------------------------------------------------------------------------------
do $$
begin
    if not exists (select 1 from pg_publication_tables where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'post') then
        alter publication supabase_realtime add table public.post;
    end if;
end $$;
