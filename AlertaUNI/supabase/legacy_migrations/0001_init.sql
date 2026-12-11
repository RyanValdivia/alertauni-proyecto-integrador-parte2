-- AlertaUNI - schema inicial
-- Deducido de los modelos Kotlin (data/model/*.kt) y de los contratos
-- que ya esperan PostDataSource, CommentDataSource, CourseDataSource,
-- StudentDataSource, ContactDataSource, AuthDataSource, AccountDataSource.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------
-- profile: 1 fila por usuario autenticado (auth.users). Se crea en
-- service-create-account / service-update-profile tras el primer login.
-- ---------------------------------------------------------------------
create table if not exists public.profile (
    id            uuid primary key references auth.users(id) on delete cascade,
    email         text not null unique,
    firstname     text not null default '',
    surname       text not null default '',
    user_type     text not null check (user_type in ('PROFESSOR', 'STUDENT')),
    codigo        text,                      -- código de estudiante (solo STUDENT)
    created_at    timestamptz not null default now()
);

-- ---------------------------------------------------------------------
-- course_catalog: una fila = una "sección" de curso (semestre+grupo).
-- class_code es el código corto que el estudiante teclea o escanea (QR).
-- ---------------------------------------------------------------------
create table if not exists public.course_catalog (
    course_catalog_id uuid primary key default gen_random_uuid(),
    course_code       text not null,
    course_name       text not null,
    semester          text not null default '2026-B',
    course_type       text not null default 'Teoría',
    group_type        text not null default 'A',
    class_code        text not null unique,
    teacher_id        uuid not null references public.profile(id),
    created_at        timestamptz not null default now()
);

-- ---------------------------------------------------------------------
-- enrollment: inscripción estudiante <-> course_catalog (N:M).
-- ---------------------------------------------------------------------
create table if not exists public.enrollment (
    course_catalog_id uuid not null references public.course_catalog(course_catalog_id) on delete cascade,
    student_id        uuid not null references public.profile(id) on delete cascade,
    created_at        timestamptz not null default now(),
    primary key (course_catalog_id, student_id)
);

-- ---------------------------------------------------------------------
-- post: anuncio público o privado dentro de un curso.
-- ---------------------------------------------------------------------
create table if not exists public.post (
    post_id           bigint generated always as identity primary key,
    course_catalog_id uuid not null references public.course_catalog(course_catalog_id) on delete cascade,
    author_id         uuid not null references public.profile(id),
    title             text not null,
    content           text not null,
    allow_comments    boolean not null default true,
    is_private        boolean not null default false,
    receiver_private  uuid references public.profile(id),  -- solo si is_private
    created_at        timestamptz not null default now()
);

create index if not exists post_course_idx on public.post(course_catalog_id);

-- ---------------------------------------------------------------------
-- comment: comentario (grupal o privado) de un post.
-- ---------------------------------------------------------------------
create table if not exists public.comment (
    id          bigint generated always as identity primary key,
    post_id     bigint not null references public.post(post_id) on delete cascade,
    author_id   uuid not null references public.profile(id),
    content     text not null,
    is_private  boolean not null default false,
    created_at  timestamptz not null default now()
);

create index if not exists comment_post_idx on public.comment(post_id);

-- ---------------------------------------------------------------------
-- RLS: las Edge Functions llaman con la service role key (bypassa RLS),
-- así que esto es una segunda barrera por si algún día se habla directo
-- a PostgREST con el JWT del usuario.
-- ---------------------------------------------------------------------
alter table public.profile enable row level security;
alter table public.course_catalog enable row level security;
alter table public.enrollment enable row level security;
alter table public.post enable row level security;
alter table public.comment enable row level security;

create policy "profile: ver el propio" on public.profile
    for select using (id = auth.uid());

create policy "course_catalog: ver si inscrito o soy el docente" on public.course_catalog
    for select using (
        teacher_id = auth.uid()
        or exists (
            select 1 from public.enrollment e
            where e.course_catalog_id = course_catalog.course_catalog_id
              and e.student_id = auth.uid()
        )
    );

create policy "enrollment: ver la propia o la de mi curso" on public.enrollment
    for select using (
        student_id = auth.uid()
        or exists (
            select 1 from public.course_catalog c
            where c.course_catalog_id = enrollment.course_catalog_id
              and c.teacher_id = auth.uid()
        )
    );

create policy "post: ver publicos del curso, o privados propios" on public.post
    for select using (
        exists (
            select 1 from public.course_catalog c
            where c.course_catalog_id = post.course_catalog_id
              and (c.teacher_id = auth.uid()
                   or exists (select 1 from public.enrollment e
                              where e.course_catalog_id = c.course_catalog_id
                                and e.student_id = auth.uid()))
        )
        and (is_private = false or author_id = auth.uid() or receiver_private = auth.uid())
    );

create policy "comment: ver si puedo ver el post" on public.comment
    for select using (
        exists (
            select 1 from public.post p
            join public.course_catalog c on c.course_catalog_id = p.course_catalog_id
            where p.post_id = comment.post_id
              and (c.teacher_id = auth.uid()
                   or exists (select 1 from public.enrollment e
                              where e.course_catalog_id = c.course_catalog_id
                                and e.student_id = auth.uid()))
        )
    );

-- ---------------------------------------------------------------------
-- Datos de prueba (opcional, comentar si no se quiere semilla).
-- ---------------------------------------------------------------------
-- insert into public.course_catalog (course_code, course_name, class_code, teacher_id)
-- values ('1703133', 'Introducción al Desarrollo de Nuevas Plataformas', 'ABC123', '<uuid-del-docente>');
