# Backend de AlertaUNI (Supabase)

Esquema objetivo (ya existe en el proyecto): `user_profile`, `course_catalog`, `student_enrollment`, `post`, `comment` (ids enteros) y sus vistas.

| Carpeta | Contenido |
|---|---|
| `migrations/0005_adapt_deployed_schema.sql` | Migración **aditiva e idempotente** sobre ese esquema: columnas nuevas, tabla `notification` + trigger, RLS, política Realtime y publicación Realtime de `post` |
| `migrations/0006_post_archived.sql` | Columna `post.archived` (anuncios archivados) |
| `migrations/0007_push_on_notification.sql` | Trigger que dispara el push FCM al crearse una alerta (sin secretos; usan Vault) |
| `functions/` | 20 Edge Functions (`service-*`) y utilidades compartidas en `_shared/` |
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

## Notificaciones push (FCM)
Al insertarse una alerta en `notification`, el trigger `tr_push_on_notification` (migración `0007`) llama con `pg_net` a la función `service-push-send`, que envía el push al `fcm_token` del destinatario. La URL de la función y el secreto compartido viven en Supabase **Vault** (`push_function_url`, `push_webhook_secret`) y la función los verifica con su secreto `PUSH_WEBHOOK_SECRET`; ninguno está en el repo.

**Para activar el envío real** falta un único secreto, la clave de la cuenta de servicio de Firebase (del mismo proyecto cuyo `google-services.json` usa el APK):
```bash
# Firebase Console > Configuración del proyecto > Cuentas de servicio > Generar nueva clave privada  (NO la subas al repo)
npx supabase secrets set --project-ref scjqnfyziuzhogebsmnx FCM_SERVICE_ACCOUNT="$(cat ruta/a/la-clave.json)"
# o en el panel: Edge Functions > Secrets > FCM_SERVICE_ACCOUNT
```
**Estado actual: el secreto ya está configurado** y Firebase aceptó los envíos de prueba. Sin él la función responde `{"skipped":"no_credentials"}` y las alertas siguen funcionando dentro de la app. No hace falta recompilar el APK.

**Prueba rápida** (con el secreto ya configurado): crea un anuncio de un docente para un estudiante con token y comprueba que le llega el aviso; `select status_code, content from net._http_response order by id desc limit 5;` muestra la respuesta de la función.
