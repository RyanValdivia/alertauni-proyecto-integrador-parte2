# Backend de AlertaUNI (Supabase)

Esquema objetivo (ya existe en el proyecto): `user_profile`, `course_catalog`, `student_enrollment`, `post`, `comment` (ids enteros) y sus vistas.

| Carpeta | Contenido |
|---|---|
| `migrations/0005_adapt_deployed_schema.sql` | Migración **aditiva e idempotente** sobre ese esquema: columnas nuevas, tabla `notification` + trigger, RLS, política Realtime y publicación Realtime de `post` |
| `migrations/0006_post_archived.sql` | Columna `post.archived` (anuncios archivados) |
| `functions/` | 19 Edge Functions (`service-*`) y utilidades compartidas en `_shared/` |
| `legacy_migrations/` | Migraciones antiguas del equipo (esquema `profile`/`post` con uuid) que **no** corresponden a la base desplegada |

## Aplicar (una sola vez, con el proyecto enlazado)

```bash
export SUPABASE_ACCESS_TOKEN=<tu token personal>      # PowerShell: $env:SUPABASE_ACCESS_TOKEN="..."
cd AlertaUNI

# 1) Migración (SQL Editor de Supabase, o:)
npx supabase db query --linked -f supabase/migrations/0005_adapt_deployed_schema.sql   # si tu CLI lo soporta;
# alternativa: pegar el contenido del archivo en Dashboard > SQL Editor > Run

# 2) Funciones (verify_jwt desactivado: cada función valida el JWT por su cuenta)
for f in supabase/functions/service-*; do
  npx supabase functions deploy "$(basename $f)" --project-ref scjqnfyziuzhogebsmnx --no-verify-jwt --use-api
done
```

## Pendiente del lado del proyecto Supabase
- **Authentication → Providers → Google**: habilitarlo con el Client ID/Secret de Google (hoy está desactivado y sin él no hay inicio de sesión con Google).
- Poner el mismo Client ID web en `local.properties` como `GOOGLE_WEB_CLIENT_ID`.
- Los perfiles precargados (`esuarezlo@unsa.edu.pe` docente, `esuarezlo@gmail.com` estudiante) se enlazan solos con `user_uid` en el primer inicio de sesión (por correo).

## Pruebas locales (sin tocar el proyecto real)
```bash
cd AlertaUNI/supabase/tests
npm i @electric-sql/pglite
node db_test.mjs                       # migración + triggers + RLS sobre un Postgres (PGlite) con el esquema real: 28 comprobaciones
deno test --no-check fn_test.ts        # lógica pura de las funciones: 6 pruebas
deno check ../functions/service-*/index.ts   # tipos de las 18 funciones
```
Cubren la migración, las notificaciones, la privacidad y el contrato JSON; **no** ejecutan las funciones contra un Supabase real.
