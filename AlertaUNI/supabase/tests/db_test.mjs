import { PGlite } from '@electric-sql/pglite'
import fs from 'node:fs'

const db = new PGlite()
let pass = 0, fail = 0
const t = (name, cond, extra = '') => { (cond ? pass++ : fail++); console.log((cond ? 'OK   ' : 'FALLA') + ' ' + name + (cond ? '' : '  ' + extra)) }
const q = async (sql) => (await db.query(sql)).rows

// ---- Esquema base identico al de la base de tu amigo (leido con information_schema) + stubs de Supabase
await db.exec(`
create role anon nologin; create role authenticated nologin; create role service_role nologin bypassrls;
create schema auth;
create function auth.uid() returns uuid language sql stable as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
create publication supabase_realtime;
grant usage on schema public to anon, authenticated, service_role;

create table user_profile (id serial primary key, user_uid uuid unique, email text not null unique, firstname text not null, surname text not null, role text not null default 'student', created_at timestamptz not null default now());
create table course_catalog (id serial primary key, code text not null unique, name text not null, teacher_id int references user_profile(id) on delete set null, created_at timestamptz not null default now());
create table student_enrollment (id serial primary key, student_id int not null references user_profile(id) on delete cascade, course_id int not null references course_catalog(id) on delete cascade, enrolled_at timestamptz not null default now(), unique(student_id, course_id));
create table post (id serial primary key, course_id int references course_catalog(id) on delete cascade, author_id int references user_profile(id) on delete set null, recipient_id int references user_profile(id) on delete set null, title text not null, content text not null, priority text default 'MEDIA', is_private boolean not null default false, published_date timestamptz not null default now());
create table comment (id serial primary key, post_id int not null references post(id) on delete cascade, author_id int references user_profile(id) on delete set null, author_name text not null default '', email text not null default '', content text not null, is_private boolean not null default false, published_date timestamptz not null default now());

create view posts_view as select p.id, p.course_id, cc.code as course_code, p.title from post p left join course_catalog cc on cc.id = p.course_id;
create view comments_view as select c.id, c.post_id, c.content from comment c;
create view course_catalog_view as select cc.id, cc.code from course_catalog cc;
create view student_enrollment_view as select se.id, se.student_id, se.course_id from student_enrollment se;
create view student_course_view as select id, student_id from student_enrollment_view;
grant all on all tables in schema public to anon, authenticated, service_role;
grant all on all sequences in schema public to anon, authenticated, service_role;
alter default privileges in schema public grant all on tables to anon, authenticated, service_role;
alter default privileges in schema public grant all on sequences to anon, authenticated, service_role;

-- Datos de la base real
insert into user_profile (email, firstname, surname, role, user_uid) values
 ('esuarezlo@unsa.edu.pe','Ernesto','Suarez','teacher','00000000-0000-0000-0000-000000000001'),
 ('esuarezlo@gmail.com','Estudiante','UNSA','student','00000000-0000-0000-0000-000000000002'),
 ('m.torres@unsa.edu.pe','Marco','Torres','teacher','00000000-0000-0000-0000-000000000003'),
 ('ana.perez@unsa.edu.pe','Ana','Perez','student','00000000-0000-0000-0000-000000000004'),
 ('luis.gomez@unsa.edu.pe','Luis','Gomez','student','00000000-0000-0000-0000-000000000005');
insert into course_catalog (code,name,teacher_id) values ('IDNP-2026B','IDNP',1),('ING-SOFT-2026','Ing Software',3);
insert into student_enrollment (student_id,course_id) values (2,1),(2,2),(4,1),(4,2),(5,1),(5,2);
insert into post (course_id,author_id,title,content,priority) values (1,1,'Bienvenidos','Primer anuncio','ALTA');
`)

const mig = fs.readFileSync(new URL('../migrations/0005_adapt_deployed_schema.sql', import.meta.url), 'utf8')
try { await db.exec(mig); t('la migración se aplica sobre el esquema real', true) } catch (e) { t('la migración se aplica sobre el esquema real', false, e.message); process.exit(1) }
try { await db.exec(mig); t('la migración es idempotente (2.ª ejecución sin error)', true) } catch (e) { t('la migración es idempotente', false, e.message) }

// ---- Columnas y datos derivados
const cc = await q(`select id, class_code from course_catalog order by id`)
t('class_code generado, de 6 caracteres y distinto por curso', cc.every(r => r.class_code?.length === 6) && cc[0].class_code !== cc[1].class_code, JSON.stringify(cc))
const cols = (await q(`select column_name from information_schema.columns where table_name='post'`)).map(r => r.column_name)
t('post tiene allow_comments y client_id', cols.includes('allow_comments') && cols.includes('client_id'))
t('post publicado en la publicación Realtime', (await q(`select 1 from pg_publication_tables where pubname='supabase_realtime' and tablename='post'`)).length === 1)

// ---- Trigger de notificaciones
const n0 = (await q(`select count(*)::int n from notification`))[0].n
await db.exec(`insert into post (course_id,author_id,title,content,is_private) values (1,1,'Examen parcial','${'x'.repeat(300)}',false)`)
const nt = await q(`select user_id, title, length(message) len, course_code from notification order by user_id`)
t('anuncio público -> 3 notificaciones (alumnos del curso, sin el autor)', nt.length - n0 === 3 && nt.map(r => r.user_id).join() === '2,4,5', JSON.stringify(nt))
t('el resumen no supera 110 caracteres y trae el código del curso', nt.every(r => r.len <= 110) && nt[0].course_code === 'IDNP-2026B')
await db.exec(`insert into post (course_id,author_id,recipient_id,title,content,is_private) values (1,1,4,'Nota privada','Solo para Ana',true)`)
const np = await q(`select user_id from notification where title='Nota privada'`)
t('anuncio privado -> solo 1 notificación, al destinatario', np.length === 1 && np[0].user_id === 4, JSON.stringify(np))

// ---- client_id: reintento no duplica
await db.exec(`insert into post (course_id,author_id,title,content,client_id) values (1,1,'Con id','c','11111111-1111-1111-1111-111111111111')`)
let dup = false
try { await db.exec(`insert into post (course_id,author_id,title,content,client_id) values (1,1,'Con id','c','11111111-1111-1111-1111-111111111111')`) } catch (e) { dup = e.code === '23505' || /unique/i.test(e.message) }
t('mismo client_id dos veces -> el 2.º insert es rechazado (sin duplicado)', dup)

// ---- RLS / visibilidad
const as = async (uid, sql) => { await db.exec(`set role authenticated; select set_config('request.jwt.claim.sub','${uid}',false);`); try { return await q(sql) } finally { await db.exec(`reset role`) } }
const U = n => `00000000-0000-0000-0000-00000000000${n}`
const titles = rows => rows.map(r => r.title).sort().join('|')
t('docente 1 ve los 4 anuncios de su curso (incluye el privado)', (await as(U(1), `select title from post`)).length === 4)
t('docente 3 (otro curso) no ve ninguno', (await as(U(3), `select title from post`)).length === 0)
const ana = await as(U(4), `select title from post`)
t('Ana ve los públicos + su privado', ana.length === 4 && titles(ana).includes('Nota privada'), titles(ana))
const luis = await as(U(5), `select title from post`)
t('Luis NO ve el privado de Ana', luis.length === 3 && !titles(luis).includes('Nota privada'), titles(luis))
t('un usuario sin perfil (uuid desconocido) no ve nada', (await as('99999999-9999-9999-9999-999999999999', `select title from post`)).length === 0)
t('notification: cada usuario solo ve las suyas', (await as(U(4), `select user_id from notification`)).every(r => r.user_id === 4))

// ---- anon / acceso directo
await db.exec(`set role anon`)
for (const tab of ['post', 'comment', 'user_profile', 'course_catalog', 'student_enrollment', 'notification', 'posts_view', 'comments_view', 'course_catalog_view', 'student_enrollment_view', 'student_course_view']) {
  let n = -1; try { n = (await q(`select count(*)::int n from ${tab}`))[0].n } catch { n = 0 }
  t(`anon no ve filas de ${tab}`, n === 0, `vio ${n}`)
}
let wrote = false; try { await db.exec(`insert into post (course_id,author_id,title,content) values (1,1,'hack','hack')`); wrote = true } catch {}
t('anon no puede insertar en post', !wrote)
await db.exec(`reset role`)

// ---- service_role (las Edge Functions) sí accede a todo
await db.exec(`set role service_role`)
t('service_role (Edge Functions) ve todos los datos', (await q(`select count(*)::int n from post`))[0].n === 4)
await db.exec(`reset role`)

console.log(`\n${pass} correctas, ${fail} fallidas`)
process.exit(fail ? 1 : 0)
