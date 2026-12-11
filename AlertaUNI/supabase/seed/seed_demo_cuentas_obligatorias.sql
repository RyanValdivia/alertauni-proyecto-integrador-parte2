-- Datos de demostracion para las CUENTAS OBLIGATORIAS del enunciado:
--   docente    esuarezlo@unsa.edu.pe  (dicta IDNP-2026B y un laboratorio nuevo)
--   estudiante esuarezlo@gmail.com    (matriculado en ambos)
-- Idempotente: cursos por codigo, matriculas por par, anuncios por client_id fijo, comentarios por texto.
-- El push FCM se desactiva SOLO durante la carga para no enviar avisos reales a quien ya tenga token;
-- las alertas internas (notification) si se crean.

alter table public.notification disable trigger tr_push_on_notification;

-- 1) Un curso mas para el docente (laboratorio) ----------------------------------------------------------------
insert into course_catalog (code, name, teacher_id, class_code, semester, course_type, group_type)
select 'IDNP-2026B-LAB', 'Introduccion al Desarrollo de Nuevas Plataformas - Laboratorio', id, 'IDNPLB', '2026-B', 'Laboratorio', 'B'
  from user_profile where email = 'esuarezlo@unsa.edu.pe'
on conflict (code) do nothing;

-- 2) Matriculas en el laboratorio (el curso IDNP-2026B ya tiene a sus estudiantes) ------------------------------
insert into student_enrollment (student_id, course_id)
select s.id, c.id
  from user_profile s, course_catalog c
 where s.email in ('esuarezlo@gmail.com', 'ana.perez@unsa.edu.pe', 'luis.gomez@unsa.edu.pe', 'shanccom@unsa.edu.pe')
   and c.code = 'IDNP-2026B-LAB'
on conflict (student_id, course_id) do nothing;

-- 3) Anuncios (autor: docente esuarezlo@unsa.edu.pe) -----------------------------------------------------------
with t as (select id from user_profile where email = 'esuarezlo@unsa.edu.pe'),
     est as (select id from user_profile where email = 'esuarezlo@gmail.com'),
     ana as (select id from user_profile where email = 'ana.perez@unsa.edu.pe'),
     a as (select id from course_catalog where code = 'IDNP-2026B'),
     b as (select id from course_catalog where code = 'IDNP-2026B-LAB')
insert into post (course_id, author_id, recipient_id, title, content, priority, is_private, allow_comments, archived, published_date, client_id)
select * from (
  select (select id from a), (select id from t), null::int, 'Silabo y reglas del curso',
         'Ya esta disponible el silabo del curso. Revisen las fechas de evaluacion y las reglas de entrega de laboratorios y del proyecto integrador.',
         'MEDIA', false, true, false, now() - interval '6 days', md5('seed-suarez-1')::uuid
  union all
  select (select id from a), (select id from t), null, 'Examen parcial: viernes 8:00 am',
         'El examen parcial sera el viernes a las 8:00 am en el laboratorio 3. Traer carnet y lapicero. Temas: Compose, ViewModel, Room y WorkManager.',
         'ALTA', false, true, false, now() - interval '2 days', md5('seed-suarez-2')::uuid
  union all
  select (select id from a), (select id from t), null, 'Rubrica del proyecto integrador',
         'Publique la rubrica de evaluacion del proyecto integrador: funcionalidad, buenas practicas, documentacion y sustentacion.',
         'MEDIA', false, true, false, now() - interval '20 hours', md5('seed-suarez-3')::uuid
  union all
  select (select id from a), (select id from t), null, 'Material de la semana 6',
         'Diapositivas y ejemplos de la semana 6 (corrutinas y dispatchers). Este anuncio tiene los comentarios desactivados.',
         'BAJA', false, false, false, now() - interval '4 hours', md5('seed-suarez-4')::uuid
  union all
  select (select id from a), (select id from t), (select id from est), 'Retroalimentacion de tu Parte 2',
         'Revise tu entrega de la Parte 2: buena separacion en capas y UI. Falta cubrir el reintento de envios sin conexion. Mensaje privado solo para ti.',
         'ALTA', true, true, false, now() - interval '1 hour', md5('seed-suarez-5')::uuid
  union all
  select (select id from a), (select id from t), null, 'Cambio de aula (anuncio antiguo)',
         'La clase del lunes pasado se dicto en el aula 204. Este anuncio esta archivado y ya no aplica.',
         'BAJA', false, true, true, now() - interval '12 days', md5('seed-suarez-6')::uuid
  union all
  select (select id from b), (select id from t), null, 'Laboratorio 3: WorkManager',
         'En el laboratorio 3 implementaremos el envio de anuncios pendientes con WorkManager. Lleven su proyecto compilando y el emulador listo.',
         'ALTA', false, true, false, now() - interval '1 day', md5('seed-suarez-7')::uuid
  union all
  select (select id from b), (select id from t), (select id from ana), 'Revision de tu laboratorio 2',
         'Ana, tu laboratorio 2 esta completo. Agrega pruebas unitarias para el repositorio y vuelve a subirlo.',
         'MEDIA', true, true, false, now() - interval '3 hours', md5('seed-suarez-8')::uuid
) v
on conflict (client_id) where client_id is not null do nothing;

-- 4) Comentarios --------------------------------------------------------------------------------------------------
insert into comment (post_id, author_id, author_name, email, content, is_private, published_date)
select p.id, u.id, trim(u.firstname || ' ' || u.surname), u.email, v.content, false, now() - v.ago
  from (values
      ('seed-suarez-1', 'esuarezlo@gmail.com',    'Gracias profesor, ya revise el silabo.',                    interval '5 days 20 hours'),
      ('seed-suarez-1', 'esuarezlo@unsa.edu.pe',  'Perfecto. Cualquier duda la resolvemos por este medio.',    interval '5 days 19 hours'),
      ('seed-suarez-2', 'luis.gomez@unsa.edu.pe', '¿El examen incluye WorkManager?',                           interval '1 day 22 hours'),
      ('seed-suarez-2', 'esuarezlo@unsa.edu.pe',  'Si: periodico, unico y reintentos con backoff.',            interval '1 day 21 hours'),
      ('seed-suarez-2', 'esuarezlo@gmail.com',    'Entendido, gracias.',                                       interval '1 day 20 hours'),
      ('seed-suarez-3', 'ana.perez@unsa.edu.pe',  '¿La rubrica pondera la documentacion?',                     interval '18 hours'),
      ('seed-suarez-7', 'shanccom@unsa.edu.pe',   '¿Hay que llevar el APK instalado?',                         interval '22 hours')
  ) as v(seed, email, content, ago)
  join post p on p.client_id = md5(v.seed)::uuid
  join user_profile u on u.email = v.email
 where not exists (select 1 from comment c where c.post_id = p.id and c.content = v.content);

alter table public.notification enable trigger tr_push_on_notification;

-- Resumen (y comprobacion de que el trigger de push quedo activo: 'O' = habilitado)
select (select count(*) from course_catalog c join user_profile t on t.id = c.teacher_id where t.email = 'esuarezlo@unsa.edu.pe') cursos_del_docente,
       (select count(*) from post p join course_catalog c on c.id = p.course_id join user_profile t on t.id = c.teacher_id where t.email = 'esuarezlo@unsa.edu.pe') anuncios_del_docente,
       (select count(*) from student_enrollment e join user_profile s on s.id = e.student_id where s.email = 'esuarezlo@gmail.com') cursos_del_estudiante,
       (select count(*) from notification n join user_profile u on u.id = n.user_id where u.email = 'esuarezlo@gmail.com') alertas_del_estudiante,
       (select tgenabled from pg_trigger where tgname = 'tr_push_on_notification') trigger_push;
