-- Semilla idempotente para cuentas de prueba obligatorias y cuentas del equipo en Supabase.
-- Ejecutar después de que cada cuenta haya iniciado sesión al menos una vez en Auth (Google Sign-In),
-- para asignar su perfil (PROFESSOR/STUDENT), curso y matrículas de prueba.

insert into public.profile (id, email, firstname, surname, user_type, codigo)
select
    u.id,
    u.email,
    case lower(u.email)
        when 'esuarezlo@unsa.edu.pe' then 'Ernesto'
        when 'esuarezlo@gmail.com'   then 'Ernesto'
        when 'rvaldiviase@unsa.edu.pe' then 'Ryan'
        when 'jajra@unsa.edu.pe'     then 'Anthony'
        when 'dhuacanij@unsa.edu.pe' then 'Denise'
        when 'shanccom@unsa.edu.pe'  then 'Sergio'
        else coalesce(u.raw_user_meta_data->>'given_name', '')
    end,
    case lower(u.email)
        when 'esuarezlo@unsa.edu.pe' then 'Suárez López'
        when 'esuarezlo@gmail.com'   then 'Suárez'
        when 'rvaldiviase@unsa.edu.pe' then 'Valdivia'
        when 'jajra@unsa.edu.pe'     then 'Ajra'
        when 'dhuacanij@unsa.edu.pe' then 'Huacani'
        when 'shanccom@unsa.edu.pe'  then 'Hancco'
        else coalesce(u.raw_user_meta_data->>'family_name', '')
    end,
    case lower(u.email)
        when 'esuarezlo@unsa.edu.pe' then 'PROFESSOR'
        else 'STUDENT'
    end,
    case lower(u.email)
        when 'esuarezlo@gmail.com'     then '20200001'
        when 'rvaldiviase@unsa.edu.pe' then '20230001'
        when 'jajra@unsa.edu.pe'       then '20230002'
        when 'dhuacanij@unsa.edu.pe'   then '20230003'
        when 'shanccom@unsa.edu.pe'    then '20230004'
        else null
    end
from auth.users u
where lower(u.email) in (
    'esuarezlo@unsa.edu.pe',
    'esuarezlo@gmail.com',
    'rvaldiviase@unsa.edu.pe',
    'jajra@unsa.edu.pe',
    'dhuacanij@unsa.edu.pe',
    'shanccom@unsa.edu.pe'
)
on conflict (email) do update set
    firstname = excluded.firstname,
    surname   = excluded.surname,
    user_type = excluded.user_type,
    codigo    = excluded.codigo;

-- Crea curso base del docente obligatorio (esuarezlo@unsa.edu.pe) si existe en public.profile
insert into public.course_catalog (course_code, course_name, semester, course_type, group_type, class_code, teacher_id)
select '1703133', 'Introducción al Desarrollo de Nuevas Plataformas', '2026-B', 'Teoría', 'A', 'IDNP2026B', p.id
from public.profile p
where lower(p.email) = 'esuarezlo@unsa.edu.pe'
on conflict (class_code) do nothing;

-- Matricula al estudiante obligatorio (esuarezlo@gmail.com) y al equipo en el curso del docente
insert into public.enrollment (course_catalog_id, student_id)
select c.course_catalog_id, s.id
from public.course_catalog c
join public.profile s on lower(s.email) in (
    'esuarezlo@gmail.com',
    'rvaldiviase@unsa.edu.pe',
    'jajra@unsa.edu.pe',
    'dhuacanij@unsa.edu.pe',
    'shanccom@unsa.edu.pe'
)
where c.class_code = 'IDNP2026B'
on conflict do nothing;
