-- Notificaciones por usuario. Se generan por trigger al crear un post:
--  * post publico  -> una fila por estudiante inscrito al curso
--  * post privado  -> una fila para el receptor
-- El cliente las lee/marca/borra via Edge Functions (service role).

create table if not exists public.notification (
    id                bigint generated always as identity primary key,
    user_id           uuid not null references public.profile(id) on delete cascade,
    post_id           bigint references public.post(post_id) on delete cascade,
    course_catalog_id uuid references public.course_catalog(course_catalog_id) on delete cascade,
    title             text not null,
    message           text not null,
    course_code       text not null default '',
    read              boolean not null default false,
    created_at        timestamptz not null default now()
);

create index if not exists notification_user_idx on public.notification(user_id, created_at desc);

alter table public.notification enable row level security;

create policy "notification: ver las propias" on public.notification
    for select using (user_id = auth.uid());

create or replace function public.notify_on_post() returns trigger
language plpgsql security definer set search_path = public as $$
declare
    v_code text;
begin
    select course_code into v_code from public.course_catalog
     where course_catalog_id = new.course_catalog_id;

    if new.is_private then
        if new.receiver_private is not null then
            insert into public.notification (user_id, post_id, course_catalog_id, title, message, course_code)
            values (new.receiver_private, new.post_id, new.course_catalog_id,
                    new.title, new.content, coalesce(v_code, ''));
        end if;
    else
        insert into public.notification (user_id, post_id, course_catalog_id, title, message, course_code)
        select e.student_id, new.post_id, new.course_catalog_id,
               new.title, new.content, coalesce(v_code, '')
          from public.enrollment e
         where e.course_catalog_id = new.course_catalog_id
           and e.student_id <> new.author_id;
    end if;
    return new;
end $$;

drop trigger if exists post_notify on public.post;
create trigger post_notify after insert on public.post
    for each row execute function public.notify_on_post();
