# Proyecto Integrador Parte 3: anuncios, borradores y envío sin conexión

Parte asignada a este integrante:

| Punto | Qué pide el enunciado |
|---|---|
| **1 (checklist 1)** | Crear anuncios públicos y privados |
| **3.2 (checklist 8)** | Almacenamiento automático de borradores |
| **3.3 (checklist 9, 10, 11)** | Envío sin conexión, reintento automático y prevención de duplicados |
| **6.3 (entregable 3)** | Diagrama de base de datos |

Las imágenes están en [`evidencias/`](evidencias) y los diagramas en [`diagramas/`](diagramas). Todo se probó en el emulador Pixel_36 con el **modo demo** (sin backend; ver "Qué es real y qué es simulado").

---

## 1. Resumen del cumplimiento

| N.º | Criterio | Estado | Evidencia |
|---|---|---|---|
| 1 | Crear anuncios públicos y privados | Cumple (en modo demo) | §3 |
| 8 | Guardado automático de borradores | Cumple | §4 |
| 9 | Envío de anuncios sin conexión | Cumple | §5.2 |
| 10 | Reintento automático de anuncios pendientes | Cumple | §5.2, §5.4 |
| 11 | Prevención de publicaciones duplicadas | Cumple con una limitación conocida (§5.5) | §5.4 |
| Entregable 3 | Diagrama de base de datos | Hecho | §6 |

---

## 2. Dos conceptos distintos: borrador y anuncio pendiente

El enunciado pide diferenciarlos, y en el código son dos tablas distintas de Room:

| | **Borrador** (`drafts`) | **Anuncio pendiente** (`pending_posts`) |
|---|---|---|
| Qué es | Texto que el docente **todavía no envió** | Anuncio que el docente **ya envió** y el servidor aún no confirmó |
| Cómo nace | Se guarda solo mientras escribe | Al pulsar **Publicar** |
| Se envía solo | **Nunca** | Sí, con WorkManager |
| Dónde se ve | Pantalla **Borradores (n)** | Sección **Pendientes de envío (n)** del muro |
| Al publicar | Se elimina | Pasa a `SENT` cuando el servidor confirma |

![Anuncio pendiente (arriba) y Borradores (0): son cosas distintas](evidencias/05_envio_sin_red_pendiente.png)

El anuncio pendiente tiene cuatro estados: `PENDING` (esperando), `SENDING` (en curso), `SENT` (el servidor confirmó) y `FAILED` (se agotaron los reintentos).

![PendingPostEntity](evidencias/code_5_PendingPostEntity.png)

---

## 3. Punto 1: crear anuncios públicos y privados

### Qué se hizo
- **Un solo formulario** ("Nuevo anuncio") con selector **Todo el curso** (público) o **Un estudiante** (privado), con buscador de estudiante, prioridad y un resumen "Se enviará a…" antes de publicar. Ya existía de la Parte 2.
- **Ambos tipos usan el mismo buzón de salida**: `PostViewModel.sendPost` (público) y `sendPrivatePost` (privado) guardan en Room y delegan el envío en WorkManager. Antes el público tenía un Worker propio y el privado se enviaba directo al servidor, sin guardado local ni reintento.
- **Contactos también usa el buzón.** El mensaje privado desde Contactos (`ContactViewModel.addPostPrivate`) ahora pasa por el mismo flujo.
- **Corrección de un fallo existente:** en el formulario abierto desde Contactos, elegir **Todo el curso** cerraba la pantalla **sin enviar nada** (`onPublishCourse = { ... showAddDialog.value = false }`). Ahora publica el anuncio. Se comprobó: el anuncio "Desde_Contactos_curso" llegó y el muro pasó a 44.
- **Privados solo para usuarios autorizados.** En el modo demo, `FakePostRepository.getPosts` imita al servidor (`get_posts_fun`): el docente ve todos y un estudiante solo ve los privados dirigidos a él.

![Formulario con anuncio privado](evidencias/09_privado_formulario.png)

![Privado en cola, sin red: "Privado para: Ana Torres"](evidencias/10_privado_pendiente_sin_red.png)

**Privacidad comprobada.** El docente ve 43 anuncios. La estudiante Ana Torres ve **29**, y al filtrar por *Privados* solo aparece el que dice "Para: Ana Torres".

![Estudiante: solo ve su privado](evidencias/13_estudiante_solo_sus_privados.png)

![PostViewModel: público y privado](evidencias/code_4_publico_privado.png)

---

## 4. Punto 3.2: almacenamiento automático de borradores

### Cómo funciona
En `NewAnnouncementSheet`:
- **Debounce:** un `LaunchedEffect` que depende de curso, audiencia, estudiante, prioridad, título y contenido. Cada cambio lo reinicia, y a los **700 ms sin escribir** guarda el borrador en Room. Debajo del formulario aparece "Borrador guardado automáticamente".
- **Una sola fila por borrador:** el primer guardado devuelve el `id`, y los siguientes actualizan esa misma fila.
- **Al salir:** un `DisposableEffect` guarda lo último escrito cuando el formulario se cierra (botón Cancelar, deslizar o cambiar de pantalla). Usa el scope del `ViewModel`, que no muere con el formulario.
- **Al enviar:** se marca como publicado y se **borra** el borrador. Ya no es borrador, es un anuncio pendiente.
- **Nunca se publica solo:** ningún Worker lee la tabla `drafts`.
- **Por cuenta:** cada borrador guarda `ownerKey = correo|rol`, así que otra cuenta no ve los del docente.
- **Desde Contactos** funciona igual: se conectó el mismo autoguardado.

![Se escribió título y contenido, sin pulsar guardar: aparece "Borrador guardado automáticamente" y el encabezado marca Borradores (1)](evidencias/03_autoguardado_formulario.png)

**Recuperación tras cerrar la app.** Se cerró el proceso con `force-stop`, se volvió a abrir y el borrador seguía ahí. No apareció en el muro: no se publicó.

![Borrador recuperado después de cerrar la app](evidencias/04_borrador_recuperado.png)

![Autoguardado en el código](evidencias/code_3_autoguardado.png)

### Migración de la base de datos
Se agregó la tabla `pending_posts` y se subió la versión de Room de 5 a 6 con una **migración real** (`MIGRATION_5_6`) en vez de borrar los datos. Se comprobó instalando la versión nueva encima de la anterior: las notificaciones previas (incluidas las del 27/11) siguieron ahí, de 17 a 19 sin leer por las 2 sincronizaciones nuevas.

![Antes (v5)](evidencias/01_migracion_antes_v5.png)
![Después (v6)](evidencias/02_migracion_despues_v6.png)

---

## 5. Punto 3.3: envío sin conexión, reintento y sin duplicados

### 5.1 Flujo
```
Publicar ──► Room: pending_posts (PENDING) ──► WorkManager (con red, 1 trabajo por anuncio)
                                                      │
                                    OutboxRepository.deliver(clientId)
                                                      │
                  éxito ─► SENT (+ id del servidor)    fallo ─► PENDING + reintento con backoff
                                                                  tras 8 intentos ─► FAILED + botón "Reintentar"
```
- **Primero se guarda, después se envía.** Si no hay red, el anuncio ya está en el dispositivo.
- **Sobrevive al cierre de la app:** el trabajo vive en WorkManager y la fila en Room.
- **El estado se actualiza** cuando el servidor confirma: la fila pasa a `SENT`, desaparece de "Pendientes", el muro se refresca y aparece "Anuncio publicado".

### 5.2 Envío sin red, con la app cerrada
1. Con el modo avión activado, el docente publica. La app dice "Anuncio en cola…", el muro sigue en 43 y aparece la tarjeta **Pendiente de envío**.
2. Se cierra el proceso (`am kill`; `pidof` no devuelve nada).
3. Se devuelve la red: WorkManager reinicia la app y envía.
4. Al abrir, el muro tiene **44** anuncios, con el nuevo arriba, y la tarjeta pendiente ya no está.

![Pendiente, sin red, con el icono de avión](evidencias/05_envio_sin_red_pendiente.png)

![Log: guardado como PENDING, la app se cierra, y al volver la red se envía y queda SENT](evidencias/log_1_envio_sin_red.png)

![Después: 44 anuncios, el nuevo arriba](evidencias/06_enviado_con_app_cerrada.png)

El anuncio **privado** hizo lo mismo (en cola con "Privado para: Ana Torres" y enviado al volver la red):

![Privado enviado](evidencias/11_privado_enviado.png)

### 5.3 Código de la entrega
![deliver()](evidencias/code_1_deliver.png)

### 5.4 Prevención de duplicados: tres capas
| Capa | Qué evita | Dónde |
|---|---|---|
| **1. Un trabajo por anuncio** | Dos Workers enviando el mismo anuncio a la vez | `enqueueUniqueWork("send-pending-<clientId>", KEEP)`; el `clientId` (UUID) se genera una sola vez al pulsar Publicar |
| **2. Estado en Room** | Reenviar algo ya confirmado | `deliver()` devuelve `Done` si la fila ya es `SENT` |
| **3. Comprobar antes de reintentar** | Respuesta perdida: el servidor guardó el anuncio pero la app no se enteró | Si ya hubo un intento, se busca en la lista del servidor un anuncio igual (curso, tipo, título y contenido) publicado desde que se pulsó Publicar |

El intento se anota en Room **antes** de enviar; así, si el proceso muere a mitad, el siguiente intento sabe que pudo haber llegado y lo comprueba.

**Prueba de la capa 3.** Se simuló una respuesta perdida (`--ez drop_response true`): el "servidor" guarda el anuncio pero la app recibe un error. A los 10 s WorkManager reintenta, detecta que el anuncio ya estaba y lo marca `SENT` **sin reenviar**. El muro queda en **44**, no en 45.

![Primer intento falló: "Se reintentará automáticamente (intento 1)"](evidencias/07_duplicados_intento1_fallo.png)

![Log: "ya estaba en el servidor: se marca SENT sin reenviar"](evidencias/log_2_sin_duplicados.png)

![Resultado: 44 anuncios, una sola copia](evidencias/08_duplicados_resultado.png)

![comprobación al servidor](evidencias/code_2_alreadyOnServer.png)

### 5.5 Limitación de la capa 3
El backend del docente (`Backend/supabase/functions/service-post-add`) **no recibe ningún identificador del cliente**, y no se puede modificar. Por eso la capa 3 compara el contenido. Si el docente publica **dos anuncios idénticos el mismo día** y el primero tiene que reintentarse, el reintento podría darlo por enviado al ver el otro. Una solución completa exigiría un campo de idempotencia en el servidor (por ejemplo un `client_id` único), que habría que pedir al docente.

---

## 6. Entregable 3: diagrama de base de datos

### Base de datos remota (Supabase del curso)
Construido a partir del modelo del docente (`Docs/Modelo base datos.png`) y comprobado con las Edge Functions de `Backend/`. Las líneas **continuas** son claves foráneas del modelo; las **punteadas** son relaciones lógicas deducidas del código (`post.course_catalog_id`, `post.author_id`, `post.receiver_private`) que no figuran como FK.

![Base de datos remota](diagramas/bd_remota.png)

### Base de datos local (Room, versión 6)
Tablas de la app. Las referencias a la base remota son lógicas (no hay claves foráneas entre ambas).

![Base de datos local](diagramas/bd_local.png)

Código fuente de los diagramas (Mermaid): [`bd_remota.mmd`](diagramas/bd_remota.mmd) y [`bd_local.mmd`](diagramas/bd_local.mmd).

**Notas:**
- Las tablas `notification` y la columna `profile.fcm_token` de `AlertaUNI/supabase/migrations` son scripts del equipo, no del modelo del docente, y por eso no están en el diagrama remoto.
- El campo `priority` que usa la app **no existe en el servidor del docente** (`service-post-add` no lo guarda): solo se persiste en modo demo.

---

## 7. Qué es real y qué es simulado

| Elemento | Estado |
|---|---|
| Borradores, autoguardado, buzón de salida, estados, WorkManager, migración de Room | **Reales** |
| Envío al servidor, lista de anuncios y estudiantes | **Simulados**: el modo demo usa repositorios en memoria (`DemoRepositories.kt`) porque este repo no tiene credenciales de Supabase. Los datos se reinician al reiniciar la app |
| Respuesta perdida | **Simulada** con `DemoConfig.dropNextResponse` |
| Visibilidad de privados | **Simulada** en demo; en producción la decide el servidor |

Para usar el backend real hay que volver a enlazar las clases `*RepositoryImpl` en `RepositoryModule.kt` y poner las credenciales en `local.properties`. **No se probó contra el backend real.**

## 8. Lo que no se probó o queda pendiente
- **Estado `FAILED`:** el código y el botón "Reintentar" existen, pero no se llegó a mostrar en pantalla (requeriría agotar 8 reintentos).
- **Reinicio del dispositivo:** WorkManager y Room persisten tras un reinicio, pero no se probó.
- **Pruebas automatizadas:** no hay pruebas unitarias de `deliver()`.
- **Dos anuncios idénticos el mismo día:** ver §5.5.
- **`PublishPostWorker`** (de la actividad de segundo plano, Op. 3) fue **reemplazado** por `SendPendingPostWorker`, que además guarda el estado en Room. Las capturas de ese Worker antiguo siguen en `Actividad-Ejecucion-Segundo-Plano/`.
- **Archivos fuera de esta carpeta:** el resto de requisitos de la Parte 3 (muro en tiempo real, comentarios, notificaciones, etc.) corresponden a otros integrantes.

## 9. Archivos principales
| Archivo | Rol |
|---|---|
| `data/model/PendingPostEntity.kt`, `data/local/PendingPostDao.kt` | Tabla y consultas del buzón de salida |
| `data/repository/OutboxRepository.kt` | Encolar, entregar, reintentar, evitar duplicados |
| `work/SendPendingPostWorker.kt`, `work/BackgroundWork.kt` | Envío en segundo plano con WorkManager |
| `data/local/AppDatabase.kt` | Room v6 y migración 5→6 |
| `screen/proposal/NewAnnouncementSheet.kt` | Formulario y autoguardado |
| `screen/post/PostViewModel.kt`, `screen/post/DraftViewModel.kt` | Estado y envío |
| `screen/proposal/Problem2Board.kt` | Sección "Pendientes de envío" |
| `screen/contact/ContactViewModel.kt`, `TeacherContactScreen.kt` | Contactos usa el mismo buzón y corrige el envío "Todo el curso" |
| `data/demo/DemoRepositories.kt` | Modo demo: privacidad y respuesta perdida simulada |
