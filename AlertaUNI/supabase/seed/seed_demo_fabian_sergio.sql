-- Datos de demostracion para: docente ryanfabianv@gmail.com y estudiante shanccom@unsa.edu.pe.
-- Idempotente: se puede ejecutar varias veces sin duplicar (cursos por codigo, matriculas por par, anuncios por client_id).
-- Requiere que ambos usuarios ya hayan iniciado sesion una vez (para que existan sus perfiles).

-- 1) Cursos del docente (Fabian) --------------------------------------------------------------------------
insert into course_catalog (code, name, teacher_id, class_code, semester, course_type, group_type)
select 'IDNP-FABIAN', 'Introduccion al Desarrollo de Nuevas Plataformas (Fabian)', id, 'FAB001', '2026-B', 'Teoría', 'A'
  from user_profile where email = 'ryanfabianv@gmail.com'
on conflict (code) do nothing;

insert into course_catalog (code, name, teacher_id, class_code, semester, course_type, group_type)
select 'SOFT-FABIAN', 'Ingenieria de Software (Fabian)', id, 'FAB002', '2026-B', 'Laboratorio', 'B'
  from user_profile where email = 'ryanfabianv@gmail.com'
on conflict (code) do nothing;

-- 2) Matriculas: Sergio + estudiantes de ejemplo ----------------------------------------------------------
insert into student_enrollment (student_id, course_id)
select s.id, c.id
  from user_profile s, course_catalog c
 where s.email in ('shanccom@unsa.edu.pe', 'ana.perez@unsa.edu.pe', 'luis.gomez@unsa.edu.pe', 'esuarezlo@gmail.com')
   and c.code in ('IDNP-FABIAN', 'SOFT-FABIAN')
on conflict (student_id, course_id) do nothing;

-- 3) Anuncios (autor: Fabian). client_id fijo => no se duplican al repetir el script ----------------------
with t as (select id from user_profile where email = 'ryanfabianv@gmail.com'),
     sergio as (select id from user_profile where email = 'shanccom@unsa.edu.pe'),
     ana as (select id from user_profile where email = 'ana.perez@unsa.edu.pe'),
     idnp as (select id from course_catalog where code = 'IDNP-FABIAN'),
     soft as (select id from course_catalog where code = 'SOFT-FABIAN')
insert into post (course_id, author_id, recipient_id, title, content, priority, is_private, allow_comments, archived, published_date, client_id)
select * from (
  select (select id from idnp), (select id from t), null::int, 'Bienvenidos al curso',
         'Bienvenidos a IDNP. Aqui publicare los avisos, fechas de examenes y material. Cualquier duda, comenten en este anuncio.',
         'MEDIA', false, true, false, now() - interval '3 days', md5('seed-fabian-1')::uuid
  union all
  select (select id from idnp), (select id from t), null, 'Examen parcial: viernes 8:00 am',
         'El examen parcial sera el viernes a las 8:00 am en el laboratorio 3. Traer carnet y lapicero. Temas: Compose, ViewModel y Room.',
         'ALTA', false, true, false, now() - interval '1 day', md5('seed-fabian-2')::uuid
  union all
  select (select id from idnp), (select id from t), null, 'Material de la semana 5',
         'Ya esta disponible el material de la semana 5. Este anuncio tiene los comentarios desactivados.',
         'BAJA', false, false, false, now() - interval '5 hours', md5('seed-fabian-3')::uuid
  union all
  select (select id from idnp), (select id from t), (select id from sergio), 'Nota de tu laboratorio',
         'Revise tu laboratorio 2: buen trabajo con la separacion en capas. Mejora el manejo de errores y reenvialo.',
         'MEDIA', true, true, false, now() - interval '2 hours', md5('seed-fabian-4')::uuid
  union all
  select (select id from idnp), (select id from t), null, 'Cambio de aula (anuncio antiguo)',
         'La clase del lunes pasado se dicto en el aula 204. Ya no aplica.',
         'BAJA', false, true, true, now() - interval '10 days', md5('seed-fabian-5')::uuid
  union all
  select (select id from soft), (select id from t), null, 'Entrega del informe',
         'La entrega del informe del proyecto integrador es el domingo a las 23:59. Subir el PDF con capturas y el README.',
         'ALTA', false, true, false, now() - interval '20 hours', md5('seed-fabian-6')::uuid
  union all
  select (select id from soft), (select id from t), (select id from ana), 'Retroalimentacion de tu avance',
         'Ana, tu avance del backend va bien. Falta documentar los endpoints y agregar pruebas.',
         'MEDIA', true, true, false, now() - interval '4 hours', md5('seed-fabian-7')::uuid
) v
on conflict (client_id) where client_id is not null do nothing;

-- 4) Comentarios (se insertan solo si el anuncio aun no tiene ninguno de la semilla) --------------------------
insert into comment (post_id, author_id, author_name, email, content, is_private, published_date)
select p.id, u.id, trim(u.firstname || ' ' || u.surname), u.email, v.content, false, now() - v.ago
  from (values
      ('seed-fabian-1', 'shanccom@unsa.edu.pe',   'Gracias profesor, ya revise el silabo.',               interval '2 days 20 hours'),
      ('seed-fabian-1', 'ryanfabianv@gmail.com',  'De nada, cualquier duda por este medio.',              interval '2 days 19 hours'),
      ('seed-fabian-1', 'ana.perez@unsa.edu.pe',  '¿Las clases seran presenciales?',                      interval '2 days 12 hours'),
      ('seed-fabian-2', 'shanccom@unsa.edu.pe',   '¿El examen incluye Room y WorkManager?',               interval '23 hours'),
      ('seed-fabian-2', 'ryanfabianv@gmail.com',  'Room si. WorkManager lo vemos como tema practico.',    interval '22 hours'),
      ('seed-fabian-6', 'luis.gomez@unsa.edu.pe', '¿El informe puede ir en Markdown?',                    interval '18 hours')
  ) as v(seed, email, content, ago)
  join post p on p.client_id = md5(v.seed)::uuid
  join user_profile u on u.email = v.email
 where not exists (select 1 from comment c where c.post_id = p.id and c.content = v.content);

-- Resumen
select (select count(*) from course_catalog c join user_profile t on t.id = c.teacher_id where t.email = 'ryanfabianv@gmail.com') cursos_de_fabian,
       (select count(*) from student_enrollment e join user_profile s on s.id = e.student_id where s.email = 'shanccom@unsa.edu.pe') cursos_de_sergio,
       (select count(*) from post where client_id::text in (select md5('seed-fabian-' || g)::uuid::text from generate_series(1, 7) g)) anuncios_semilla,
       (select count(*) from notification n join user_profile u on u.id = n.user_id where u.email = 'shanccom@unsa.edu.pe') alertas_de_sergio;
