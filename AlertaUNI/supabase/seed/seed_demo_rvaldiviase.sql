-- Cuenta precargada: estudiante rvaldiviase@unsa.edu.pe (Ryan Valdivia).
-- El perfil queda SIN enlazar (user_uid null): al primer inicio de sesion con Google la funcion lo enlaza por correo,
-- sin pasar por la pantalla de elegir rol. Idempotente.

insert into user_profile (email, firstname, surname, role, codigo)
values ('rvaldiviase@unsa.edu.pe', 'Ryan', 'Valdivia', 'student', '20230001')
on conflict (email) do nothing;

-- Matriculas: cursos de Suarez (IDNP-2026B y laboratorio) y de Fabian
insert into student_enrollment (student_id, course_id)
select s.id, c.id
  from user_profile s, course_catalog c
 where s.email = 'rvaldiviase@unsa.edu.pe'
   and c.code in ('IDNP-2026B', 'IDNP-2026B-LAB', 'IDNP-FABIAN', 'SOFT-FABIAN')
on conflict (student_id, course_id) do nothing;

-- Un anuncio PRIVADO para el (autor: docente Suarez). Solo notifica a el; aun no tiene token, asi que no hay push.
insert into post (course_id, author_id, recipient_id, title, content, priority, is_private, allow_comments, published_date, client_id)
select c.id, t.id, r.id, 'Retroalimentacion de tu entrega',
       'Ryan, revise tu entrega del proyecto integrador: buena arquitectura y pruebas. Falta pulir la documentacion del README. Mensaje privado solo para ti.',
       'ALTA', true, true, now() - interval '30 minutes', md5('seed-rvaldiviase-1')::uuid
  from course_catalog c, user_profile t, user_profile r
 where c.code = 'IDNP-2026B' and t.email = 'esuarezlo@unsa.edu.pe' and r.email = 'rvaldiviase@unsa.edu.pe'
on conflict (client_id) where client_id is not null do nothing;

-- Un comentario suyo en un anuncio existente (se ve en el chat como "mio")
insert into comment (post_id, author_id, author_name, email, content, is_private, published_date)
select p.id, u.id, 'Ryan Valdivia', u.email, 'Profesor, ¿el examen incluye notificaciones push?', false, now() - interval '1 day 18 hours'
  from post p, user_profile u
 where p.client_id = md5('seed-suarez-2')::uuid and u.email = 'rvaldiviase@unsa.edu.pe'
   and not exists (select 1 from comment c where c.post_id = p.id and c.author_id = u.id);

select (select role from user_profile where email = 'rvaldiviase@unsa.edu.pe') rol,
       (select (user_uid is not null) from user_profile where email = 'rvaldiviase@unsa.edu.pe') enlazado,
       (select count(*) from student_enrollment e join user_profile s on s.id = e.student_id where s.email = 'rvaldiviase@unsa.edu.pe') cursos,
       (select count(*) from notification n join user_profile u on u.id = n.user_id where u.email = 'rvaldiviase@unsa.edu.pe') alertas,
       (select count(*) from auth.users where email = 'rvaldiviase@unsa.edu.pe') ya_inicio_sesion;
