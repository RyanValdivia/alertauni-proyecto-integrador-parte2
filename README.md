# AlertaUNI — Proyecto Integrador (IDNP 2026B)

AlertaUNI es una aplicación Android (Kotlin + Jetpack Compose) para que un **docente** publique anuncios (públicos para todo un curso o privados para un estudiante) y los **estudiantes** los consulten, comenten y reciban alertas. Está construida sobre el proyecto base entregado por el docente y acumula el trabajo de las evaluaciones anteriores:

| Entrega | Contenido | Dónde está |
|---|---|---|
| Examen 1 / Actividad "Ejecución y funcionalidades" | Cómo ejecutar la app y qué hacía | [`Docs/EJECUCION_Y_FUNCIONALIDADES.md`](Docs/EJECUCION_Y_FUNCIONALIDADES.md) |
| Proyecto Parte 1 (UniPass, prototipo independiente) | Incorporación a un curso con QR dinámico (TOTP) | [`project/`](project) (no forma parte de la app AlertaUNI) |
| Proyecto Parte 2 | Muro compacto, búsqueda, filtros, privados, borradores | [`informe/INFORME_PROYECTO_2.md`](informe/INFORME_PROYECTO_2.md) |
| Actividad "Ejecución en segundo plano" | WorkManager y corrutinas | [`Actividad-Ejecucion-Segundo-Plano/`](Actividad-Ejecucion-Segundo-Plano) |
| **Proyecto Parte 3** | Autoguardado de borradores, envío sin conexión con reintentos y sin duplicados, diagrama de BD | [`Parte3-Anuncios-Borradores-Offline/README.md`](Parte3-Anuncios-Borradores-Offline/README.md) |

> **Alcance honesto de esta versión.** El código está probado **en modo demo** (datos en memoria, sin backend). La app conserva todo el código de red contra Supabase (`*RepositoryImpl`, `*DataSource`), pero **no se ha ejecutado contra un Supabase real** por falta de credenciales. Los apartados [§10](#10-estado-de-cumplimiento-del-enunciado-parte-3) y [§11](#11-limitaciones-conocidas) detallan qué está terminado, qué es parcial y qué falta.

## Índice
1. [Requisitos](#1-requisitos)
2. [Configuración del entorno](#2-configuración-del-entorno)
3. [Compilar y ejecutar](#3-compilar-y-ejecutar)
4. [Backend (Supabase) y servicios externos](#4-backend-supabase-y-servicios-externos)
5. [Arquitectura y tecnologías](#5-arquitectura-y-tecnologías)
6. [Estructura del repositorio](#6-estructura-del-repositorio)
7. [Módulos de la aplicación](#7-módulos-de-la-aplicación)
8. [Base de datos](#8-base-de-datos)
9. [Cuentas de prueba, modo demo y pruebas](#9-cuentas-de-prueba-modo-demo-y-pruebas)
10. [Estado de cumplimiento del enunciado (Parte 3)](#10-estado-de-cumplimiento-del-enunciado-parte-3)
11. [Limitaciones conocidas](#11-limitaciones-conocidas)
12. [Evidencias (capturas)](#12-evidencias-capturas)

---

## 1. Requisitos

Valores tomados de `AlertaUNI/app/build.gradle.kts`, `gradle/libs.versions.toml` y `gradle-wrapper.properties`:

| Herramienta | Versión / valor |
|---|---|
| JDK para ejecutar Gradle | **17** (probado con `C:\Program Files\Java\jdk-17`; con un JDK 25 en el `PATH` Gradle debe apuntarse al 17 vía `JAVA_HOME`) |
| Gradle | 9.5.0 (lo descarga el wrapper `gradlew`) |
| Android Gradle Plugin / Kotlin | 8.12.0 / 2.0.21 |
| `compileSdk` / `targetSdk` / `minSdk` | 36 / 36 / **28** (Android 9+) |
| Compatibilidad Java del código | 11 |
| Android SDK | plataforma 36 y herramientas (`platform-tools`, `emulator`) |
| Emulador usado en las pruebas | AVD `Pixel_36` (Android 36, x86_64, Google APIs) |

El primer build descarga dependencias (≈7 min en la máquina de pruebas); los siguientes tardan ≈25 s.

## 2. Configuración del entorno

### 2.1 Obtener el código
```bash
git clone https://github.com/RyanValdivia/alertauni-proyecto-integrador-parte2.git
cd alertauni-proyecto-integrador-parte2
```
La app está en `AlertaUNI/`. Todos los comandos de Gradle se ejecutan desde esa carpeta.

### 2.2 Variables de entorno (Windows / PowerShell)
```powershell
$env:JAVA_HOME    = "C:\Program Files\Java\jdk-17"
$env:ANDROID_HOME = "C:\Android"        # ajustar a la ruta de tu SDK
```

### 2.3 `AlertaUNI/local.properties` (no se versiona; está en `.gitignore`)
```properties
sdk.dir=C\:\\Android

# Solo para ejecutar contra un Supabase real (modo demo no los necesita):
SUPABASE_URL=https://<tu-proyecto>.supabase.co
SUPABASE_ANON_KEY=<anon key>
GOOGLE_WEB_CLIENT_ID=<id de cliente web de Google>
```
`app/build.gradle.kts` lee esas tres claves y las expone como `BuildConfig.SUPABASE_URL`, `SUPABASE_ANON_KEY` y `GOOGLE_WEB_CLIENT_ID`. Si faltan, valen cadena vacía.

### 2.4 Firebase
El plugin `com.google.gms.google-services` está aplicado, por lo que el build **falla sin `app/google-services.json`**. El repositorio incluye uno **ficticio** (`project_id: demo-alertauni`) que solo permite compilar y ejecutar en modo demo. Para recibir notificaciones push reales hay que reemplazarlo por el `google-services.json` de un proyecto Firebase con el paquete `com.erns.alertauni`.

### 2.5 Dependencias
Se resuelven solas con Gradle (repositorios `google()` y `mavenCentral()`). Principales (versiones de `build.gradle.kts` / `libs.versions.toml`):

| Área | Librerías |
|---|---|
| UI | Compose BOM 2025.02.00, Material 3, Material Icons Extended, `hilt-navigation-compose` 1.1.0 |
| Inyección | Hilt 2.55 (`kapt`) |
| Local | Room 2.7.0-alpha11 (`kapt`), DataStore Preferences 1.0.0, `security-crypto` 1.1.0 |
| Segundo plano | WorkManager 2.9.1 (`work-runtime-ktx`), `hilt-work` 1.2.0 |
| Red | Supabase-kt 2.5.0 (`functions`, `postgrest`, `gotrue`, `realtime`), Ktor 2.3.11, Retrofit 2.9.0, OkHttp 4.10.0, Gson |
| Firebase | BOM 34.1.0: Messaging, Auth, Analytics; Firestore; Data Connect |
| Autenticación | Credential Manager 1.5.0, `googleid` 1.1.1, Play Services Auth |
| QR | CameraX 1.4.2 + ZXing core 3.5.2 |

## 3. Compilar y ejecutar

### 3.1 Desarrollo (debug, modo demo)
```powershell
cd AlertaUNI
.\gradlew.bat :app:assembleDebug            # Linux/macOS/Git Bash: ./gradlew :app:assembleDebug
```
APK resultante: `AlertaUNI/app/build/outputs/apk/debug/app-debug.apk`.

```powershell
# Emulador (o conectar un dispositivo con depuración USB)
C:\Android\emulator\emulator.exe -avd Pixel_36

# Instalar y abrir
C:\Android\platform-tools\adb.exe install -r app\build\outputs\apk\debug\app-debug.apk
C:\Android\platform-tools\adb.exe shell am start -n com.erns.alertauni/.MainActivity
```
En la pantalla de login pulsar **Entrar como Docente** o **Entrar como Estudiante** (botones «MODO DEMO»).  Alternativa: abrir el proyecto en Android Studio y ejecutar la configuración `app`.

Parámetros opcionales del `Intent` que lee `MainActivity` (útiles para pruebas):

| Extra | Efecto |
|---|---|
| `--ez drop_response true` | El siguiente envío de anuncio se guarda en el «servidor» demo pero la app recibe un error (simula respuesta perdida; sirve para probar la prevención de duplicados) |
| `--es alt A\|B\|C`, `--es p2 A\|B\|C` | Variantes de diseño del Examen 2 (por defecto `B`) |
| `--es q <texto>`, `--es course <código>`, `--es vis all\|public\|private`, `--es sort recent\|oldest`, `--ei detail <id>` | Estado inicial del muro (capturas reproducibles) |

Ejemplo: `adb shell am start -n com.erns.alertauni/.MainActivity --ez drop_response true`.

### 3.2 Producción (release)
```powershell
.\gradlew.bat :app:assembleRelease
```
Salida: `app/build/outputs/apk/release/`. **No hay `signingConfig`** en el proyecto, de modo que el APK de release sale **sin firmar** y no es instalable hasta firmarlo (`apksigner`) o definir una configuración de firma. `isMinifyEnabled = false` (sin R8). *Este comando no se ejecutó durante la elaboración del README;* sí se verificó `:app:assembleDebug`.

### 3.3 Pruebas automatizadas
```powershell
.\gradlew.bat :app:testDebugUnitTest         # pruebas unitarias
.\gradlew.bat :app:connectedDebugAndroidTest # instrumentadas (requieren dispositivo)
```
Solo existen las plantillas `ExampleUnitTest` y `ExampleInstrumentedTest`: **no hay pruebas automatizadas de la lógica**. La verificación fue manual en el emulador (ver §9).

### 3.4 Ejecutar contra un backend real (no verificado)
1. Completar `local.properties` (§2.3) y colocar el `google-services.json` real.
2. En `data/di/RepositoryModule.kt` cambiar cada `@Binds` de `Fake…` a su `…Impl` (`PostRepositoryImpl`, `CommentRepositoryImpl`, `AuthRepositoryImpl`, `AccountRepositoryImpl`, `CourseRepositoryImpl`, `StudentRepositoryImpl`, `ContactRepositoryImpl`, `AnnounceRepositoryImpl`, `NotificationRepositoryImpl`).
3. Iniciar sesión con **Autenticación con Google**.

## 4. Backend (Supabase) y servicios externos

La app **no tiene API REST propia**: consume **Edge Functions de Supabase** con `supabaseClient.functions.invoke(...)`. Los nombres están centralizados en `data/remote/api/ApiConstants.kt`:

| Constante | Función | Usada para |
|---|---|---|
| `service-check-profile`, `service-update-profile`, `service-create-account` | perfil | login / elección de rol |
| `service-update-fcm-token` | token FCM | registrar el dispositivo |
| `service-posts`, `service-post-add`, `service-post-private-add` | anuncios | listar, crear público, crear privado |
| `service-course-catalog` | cursos | catálogo (docente) |
| `service-comments`, `service-comment-add`, `service-comment-add-private` | comentarios | listar / crear |
| `service-student-enrollment`, `service-find-course-catalog`, `service-course-enroll`, `service-course-student` | cursos y contactos | cursos del estudiante, buscar por código, inscribirse, estudiantes de un curso |
| `service-notifications`, `service-notification-read`, `service-notification-delete` | alertas | centro de notificaciones |

Dónde está el código del servidor:

| Carpeta | Contenido | Origen |
|---|---|---|
| `Backend/supabase/functions/` | 11 funciones del **backend del docente** (Deno/TypeScript) + `_shared/` (`auth.ts`, `auth2.ts`, `tools.ts`), `config.toml` (`project_id`, `verify_jwt = false` por función) | Entregado por el docente |
| `AlertaUNI/supabase/functions/` | 18 funciones: las anteriores más `course-enroll`, `student-enrollment`, `update-fcm-token`, `notifications`, `notification-read/delete`, `comment-add-private` | Del equipo |
| `AlertaUNI/supabase/migrations/` | `0001_init.sql`, `0002_fcm_token.sql`, `0003_notifications.sql` | Del equipo |

> **Inconsistencia a tener en cuenta:** las migraciones del equipo definen tablas `profile`, `course_catalog`, `enrollment`, `post`, `comment`, `notification`, mientras que las funciones del docente consultan `user_profile`, `student`, `professor`, `student_enrollment`, etc. (esquema de [`Docs/Modelo base datos.png`](Docs/Modelo%20base%20datos.png)). El diagrama de este README usa el esquema del docente (el realmente desplegado según sus funciones). Las migraciones `000x` fueron "deducidas de los modelos Kotlin" y no se ejecutaron en esta entrega.

Despliegue de funciones (CLI de Supabase, **no ejecutado aquí**): `supabase functions deploy <nombre>` dentro de la carpeta que contiene `supabase/`. La función `service-posts` llama a la RPC `get_posts_fun(course_ids, receiver_sender)`, que filtra los anuncios privados en el servidor.

**Firebase Cloud Messaging:** la app implementa la *recepción* (`MiFirebaseService`) y el registro del token. **No hay en el repositorio ningún componente que envíe pushes** (ver §11).

## 5. Arquitectura y tecnologías

```
UI (Jetpack Compose)  ──collectAsState──▶  ViewModel (Hilt, StateFlow)
                                                │  Result<T>
                                                ▼
                                    Repository (interfaz + Impl / Fake)
                                       │                     │
                               DataSource (Supabase)     Room / DataStore
                               Edge Functions            (borradores, buzón, notificaciones, sesión)
                                                │
                               WorkManager (Workers con Hilt) ◀── Repository (OutboxRepository)
```

- **MVVM + repositorios.** Cada pantalla tiene un `@HiltViewModel` que expone `StateFlow`; la UI usa `collectAsState()`. Los repositorios devuelven `Result<T>`.
- **Inyección:** `AppModule` (DataStore, `AppDatabase`, `NotificacionDao`), `DatabaseModule` (`DraftDao`, `PendingPostDao`), `SupabaseModule` (cliente Supabase con `Functions` y `Auth`), `RepositoryModule` (interfaz → implementación; **actualmente enlaza las implementaciones demo**), `NetworkModule` (vacío).
- **Side effects:** `LaunchedEffect` (recolectar estados, refrescar al entrar, autoguardado con *debounce*), `DisposableEffect` (volcar el borrador al salir de la pantalla), `rememberCoroutineScope` para *snackbars*.
- **Corrutinas y *dispatchers*:** `viewModelScope` para la lógica de pantalla; `Dispatchers.IO` + `withContext` para red y disco (p. ej. `CourseViewModel.findCourse`, que además cancela la búsqueda previa).
- **Segundo plano:** WorkManager con `@HiltWorker` (`AlertUniApp` implementa `Configuration.Provider` con `HiltWorkerFactory` y se desactiva el inicializador automático en el manifest).
- **Sesión:** `DataStoreHelper` (`auth_prefs`): correo, nombre, apellido, rol, token FCM, «recordar cuenta».

## 6. Estructura del repositorio

```
.
├── AlertaUNI/                       # App Android (módulo :app)
│   ├── app/src/main/java/com/erns/alertauni/
│   │   ├── AlertUniApp.kt           # Application: Hilt + WorkManager + sync periódica
│   │   ├── MainActivity.kt          # Actividad única (Compose); lee los extras de prueba
│   │   ├── navigation/              # MainAppNavigation, RouteMainMenu, RouteScreen
│   │   ├── screen/                  # login/ post/ proposal/ course/ contact/ notifications/ common/ home/
│   │   ├── data/
│   │   │   ├── model/               # Entidades Room, DTOs de las Edge Functions
│   │   │   ├── local/               # AppDatabase, DAOs
│   │   │   ├── remote/              # DataSources (Supabase), ApiConstants
│   │   │   ├── repository/          # Interfaces + Impl; OutboxRepository, DraftRepository
│   │   │   ├── demo/                # Repositorios en memoria (modo demo)
│   │   │   └── di/                  # Módulos Hilt
│   │   ├── work/                    # BackgroundWork + 3 Workers
│   │   ├── services/                # MiFirebaseService (FCM)
│   │   ├── domain/manager/          # DataStoreHelper
│   │   ├── security/                # CryptoManager, SessionRepository (sin uso, ver §7.1)
│   │   └── ui/theme/, common/
│   ├── app/src/main/kotlin/...      # Código generado de Firebase Data Connect (plantilla, sin uso)
│   ├── supabase/                    # Funciones y migraciones del equipo
│   └── docs/P1Auth-Sesion-Seguridad.md
├── Backend/supabase/                # Backend del docente (Edge Functions + config.toml)
├── Docs/                            # Actividad 1: ejecución, capturas, diagramas, «Modelo base datos.png», PDF
├── informe/                         # Informe de la Parte 2
├── capturas/                        # Capturas de la Parte 2
├── Actividad-Ejecucion-Segundo-Plano/   # Informe y evidencias WorkManager / corrutinas
├── Parte3-Anuncios-Borradores-Offline/  # Informe, evidencias y diagramas de la Parte 3
└── project/                         # UniPass (Parte 1): app independiente + servidor Python
```

## 7. Módulos de la aplicación

La barra inferior depende del rol (`MainMenuScreen`): **Docente** → Posts · Contactos · Cursos · Alertas; **Estudiante** → Posts · Contactos · Cursos · Alertas.

### 7.1 Autenticación, perfil y sesión
- **Archivos:** `screen/login/LoginScreen.kt`, `ProfileScreen.kt`, `LoginViewModel.kt`; `data/repository/AuthRepository(Impl)`, `data/remote/AuthDataSource.kt`, `domain/manager/DataStoreHelper.kt`.
- **Propósito:** identificar al usuario y su rol (`PROFESSOR` / `STUDENT`).
- **Flujo real (backend):** «Autenticación con Google» → `CredentialManager` con `GOOGLE_WEB_CLIENT_ID` obtiene un `idToken` → `signInSupaWithGoogle` lo canjea en Supabase Auth → se guardan correo, nombre y apellido en DataStore → `checkProfile` (`service-check-profile`). Si el perfil existe se guarda el rol y se pasa al menú; si no, `IncompleteProfile` lleva a `ProfileScreen`, donde se elige Docente/Estudiante (`service-update-profile`).
- **Flujo demo:** `startDemoSession(rol)` guarda nombre (Docente = «Rosa Quispe», Estudiante = «Ana Torres»), correo `demo@alertauni.test` y rol, y marca `Authenticated`.
- **Validaciones:** si no hay rol guardado se muestra «No se encontro el tipo de usuario»; en `ProfileScreen` no se crea el perfil sin elegir rol.
- **Salidas:** `onLoginSuccess(rol)` que habilita `MainMenuScreen`; registro del token FCM en segundo plano (§7.9).
- **Notas:** el checkbox «Recordar cuenta» guarda el valor pero **no restaura la sesión** al reabrir la app. `LoginViewModel.init` borra el rol guardado en cada arranque. `security/CryptoManager.kt` y `SessionRepository.kt` (AES-GCM con AndroidKeyStore) existen pero **ningún código los usa**.

### 7.2 Muro de anuncios (Posts)
- **Archivos:** `screen/post/PostScreen.kt`, `PostViewModel.kt`; `screen/proposal/Problem2Board.kt`; `data/repository/PostRepository(Impl)`, `PostDataSource`.
- **Propósito:** listar los anuncios del usuario y publicar nuevos.
- **Datos:** `PostEntity` (curso, título, contenido, fecha `dd/MM/yyyy`, autor, privado/público, destinatario, prioridad, comentarios). Al crear `PostViewModel` se cargan el catálogo de cursos y los anuncios (`service-posts`); el servidor decide cuáles corresponden al usuario (privados solo para docente y destinatario).
- **Interfaz (Parte 2):** buscador siempre visible; filtros por curso y tipo (Todos/Públicos/Privados); orden Más recientes/Más antiguos; tarjetas con vista previa y acciones **Ver detalle** y **Comentarios**; pantalla de detalle; mensaje «No se encontraron anuncios» con «Limpiar filtros».
- **Búsqueda** (`applyCriteria`): coincidencia parcial en título, contenido, código y nombre de curso, ignorando mayúsculas y tildes; se combina con curso, tipo y rango de fechas. Los criterios viven en el `PostViewModel` (`query`, `course`, `vis`, `sort`).
- **Orden:** por defecto *recent*; la fecha del servidor llega como texto `dd/MM/yyyy` y se normaliza a `aaaaMMdd` para ordenar.
- **Feedback:** *snackbars* «Anuncio en cola: se publicará cuando haya conexión» y «Anuncio publicado» (este último al confirmar el servidor).
- **Actualización del muro:** se recarga al entrar a la pantalla (`LaunchedEffect(Unit) { refresh() }`) y cada vez que el buzón de salida confirma un envío (`observeConfirmedPosts`). **No hay actualización automática por anuncios de otros usuarios** (§11).
- **Pendiente:** un estudiante ve también el botón «+» (la UI no comprueba el rol; no se verificó si el backend lo rechaza).

### 7.3 Creación de anuncios (público y privado)
- **Archivos:** `screen/proposal/NewAnnouncementSheet.kt`, `screen/post/AddPostDialog.kt` (diálogo original), `PostViewModel.sendPost/sendPrivatePost`, `OutboxRepository`.
- **Formulario único** (`ModalBottomSheet`) con selector **Todo el curso** / **Un estudiante**; curso, estudiante (con buscador), prioridad (alta/media/baja), título y contenido (máx. **280** caracteres con contador). Un resumen «Se enviará a: …» confirma el destino.
- **Validaciones:** «Publicar» se habilita solo con curso, título y contenido no vacíos (y estudiante elegido si es privado); al cambiar de curso se reinicia el estudiante.
- **Salida:** no se llama al servidor directamente: se crea una fila en el buzón de salida (§7.5) y se muestra «en cola». El anuncio público viaja con `is_private=false`, `allow_comments=true`; el privado por `service-post-private-add`.
- **Contactos:** el docente también puede enviar un privado (o «Todo el curso») desde la pestaña Contactos; ambas rutas usan el mismo buzón.
- **Prioridad:** el campo existe en la app y en el modo demo, pero **las funciones del servidor del docente no lo guardan**.

### 7.4 Borradores (almacenamiento automático)
- **Archivos:** `data/model/DraftEntity.kt`, `data/local/DraftDao.kt`, `data/repository/DraftRepository.kt`, `screen/post/DraftViewModel.kt`, `NewAnnouncementSheet.kt`, `Problem2Board.kt` (lista «Borradores (n)»).
- **Funcionamiento:** mientras se redacta, el formulario guarda en Room con un *debounce* de 700 ms (`LaunchedEffect` con las cuatro entradas como llave) y vuelca el contenido al salir (`DisposableEffect`). Etiqueta «Borrador guardado automáticamente». El borrador se elimina al pulsar **Publicar** o con la X; **nunca se publica solo**.
- **Pertenencia:** `ownerKey = correo|rol`, por lo que otra cuenta no ve los borradores.
- **Recuperación:** tocar un borrador lo reabre; persiste tras cerrar la app (probado con `force-stop`).

### 7.5 Envío sin conexión (buzón de salida)
- **Archivos:** `data/model/PendingPostEntity.kt`, `data/local/PendingPostDao.kt`, `data/repository/OutboxRepository.kt`, `work/SendPendingPostWorker.kt`, `work/BackgroundWork.kt`.
- **Diferencia clave:** *borrador* = aún no enviado (tabla `drafts`); *anuncio pendiente* = ya se pulsó Enviar y falta la confirmación del servidor (tabla `pending_posts`).
- **Flujo:** Publicar → fila `PENDING` en Room → `BackgroundWork.sendPending` (un `OneTimeWork` por anuncio, restricción `NetworkType.CONNECTED`, backoff exponencial desde 10 s) → `OutboxRepository.deliver` marca `SENDING`, envía y pasa a `SENT` (con el `post_id` del servidor) o, si falla, vuelve a `PENDING`. Tras **8** intentos queda `FAILED` y la UI ofrece **Reintentar** / **Descartar**.
- **Sin duplicados (3 capas):** (1) `clientId` UUID y trabajo único `send-pending-<clientId>` (`KEEP`); (2) un anuncio `SENT` nunca se reenvía; (3) antes de reintentar se consulta al servidor si ya existe un anuncio idéntico (curso, tipo, título, contenido y fecha ≥ día de creación). El intento se registra antes de enviar para detectar procesos interrumpidos.
- **UI:** sección «Pendientes de envío (n)» con chips de estado. Las filas `SENT` se purgan tras 24 h.
- **Limitación de la capa 3:** el servidor no recibe un identificador del cliente, así que la comparación es por contenido (dos anuncios idénticos el mismo día podrían confundirse).

### 7.6 Comentarios
- **Archivos:** `screen/post/PostCommentScreen.kt`, `PostCommentViewModel.kt`; `CommentRepository(Impl)`, `CommentDataSource`.
- **Flujo:** al abrir un anuncio se descargan **solo sus comentarios** (`service-comments`, parámetro `post_id`); la lista se muestra en burbujas (propios a la derecha). Enviar llama a `service-comment-add` y, si el servidor confirma, añade el comentario localmente (autor «Tú», fecha «Ahora», id 0).
- **No implementado:** actualización en tiempo real, orden/desplazamiento estilo mensajería con nuevos mensajes de otros, liberación de suscripciones (no existen suscripciones). El código de Realtime de `MainActivity.test()` está comentado y sin uso.

### 7.7 Cursos
- **Archivos:** `screen/course/StudentCourseScreen.kt`, `AddCourseDialog.kt`, `QrScannerDialog.kt`, `CourseViewModel.kt`; `StudentRepository(Impl)`, `StudentDataSource`.
- **Lista:** cursos matriculados (código, nombre, tipo, grupo, docente) vía `service-student-enrollment`.
- **Agregar curso:** escribir o escanear (CameraX + ZXing; permiso `CAMERA`, opcional) un **código de clase** → `findCourse` (`service-find-course-catalog`) muestra el curso → «Registrarme» llama `courseEnroll` y recarga la lista. Si el código no existe se emite `CourseNotFound` y el diálogo muestra el error. `findCourse` corre en `Dispatchers.IO` y **cancela la búsqueda anterior** si llega otro código.
- **Modo demo:** el código `ABC123` encuentra un curso.
- **Nota:** el QR es el del **código de clase** (texto). El QR dinámico TOTP pertenece al prototipo independiente `project/` (UniPass), no a esta app.

### 7.8 Contactos
- **Archivos:** `screen/contact/TeacherContactScreen.kt`, `ContactViewModel.kt`, `AddCommentPrivateDialog.kt`; `ContactRepository(Impl)`, `AnnounceRepository(Impl)`.
- **Docente:** selecciona un curso (chips) y ve sus estudiantes (`service-course-student`); desde cada estudiante envía un **anuncio privado**, y desde el mismo formulario puede publicar «Todo el curso». Ambos usan el buzón de salida.
- **Estudiante:** `StudentContactScreen` es una **pantalla vacía** (sin implementar).

### 7.9 Notificaciones y servicios en segundo plano
- **Archivos:** `screen/notifications/NotificationCenterScreen.kt`, `NotificationCenterViewModel.kt`; `NotificationRepository(Impl)`, `NotificationDataSource`; `services/MiFirebaseService.kt`; `work/SyncNotificationsWorker.kt`, `work/RegisterFcmTokenWorker.kt`; `data/local/NotificacionDao.kt`, `NotificacionEntity.kt`.
- **Centro de alertas:** lista local (Room) con filtros Todas / No leídas / Leídas, búsqueda, marcar leída/no leída, marcar todas, eliminar y vaciar; los cambios se reflejan en el servidor (`service-notification-read/delete`) cuando hay red.
- **Recepción FCM:** `MiFirebaseService.onMessageReceived` toma título y cuerpo (de `notification` o de `data`; admite cuerpo JSON con `mensaje`, `fechahora`, `cursoId`), muestra una notificación local en el canal `moodle_notificaciones` y la guarda en Room. `POST_NOTIFICATIONS` se solicita al abrir en Android 13+.
- **Sincronización:** `SyncNotificationsWorker` (periódico cada 15 min con red + una al iniciar) refresca el centro desde `service-notifications`; reintenta con backoff y se rinde tras 3 intentos.
- **Registro del token:** `RegisterFcmTokenWorker` envía el token a `service-update-fcm-token` con reintento hasta lograrlo (`onNewToken` y tras el login).
- **No implementado:** al tocar la notificación **no se abre el anuncio** (la notificación no lleva `PendingIntent`); la notificación se emite con el texto recibido, sin lógica propia de «título + resumen».

### 7.10 Código sin uso
`navigation/AppNavigation.kt` y `screen/home/*` (flujo alterno), `data/model/ChatMessage*.kt` + `ChatApiService`, `data/remote/AuthInterceptor`/`FirebaseTokenProvider`, `security/*`, y los paquetes generados de Firebase Data Connect en `src/main/kotlin`. Se conservan del proyecto base; ninguno interviene en el flujo actual.

## 8. Base de datos

**Local (Room, `notificaciones-db`, versión 6)** — `AppDatabase`:

| Tabla | Entidad | Contenido |
|---|---|---|
| `notificaciones` | `NotificacionEntity` | Alertas (id, título, cursoId, mensaje, fecha, leída, `remoteId` único) |
| `drafts` | `DraftEntity` | Borradores por cuenta (`ownerKey`, curso, audiencia, estudiante, prioridad, título, contenido) |
| `pending_posts` | `PendingPostEntity` | Buzón de salida (`clientId` PK, estado, intentos, `serverPostId`, `lastError`, fechas) |

`MIGRATION_5_6` crea `pending_posts` sin tocar las otras; si falta otra migración se usa `fallbackToDestructiveMigration()` (borra los datos locales). Preferencias de sesión en DataStore (`auth_prefs`).

**Remota (Supabase):** esquema del docente en [`Docs/Modelo base datos.png`](Docs/Modelo%20base%20datos.png). Diagramas generados para la Parte 3 (entregable 3):

| Remota | Local (Room v6) |
|---|---|
| ![](Parte3-Anuncios-Borradores-Offline/diagramas/bd_remota.png) | ![](Parte3-Anuncios-Borradores-Offline/diagramas/bd_local.png) |

Fuentes Mermaid: `Parte3-Anuncios-Borradores-Offline/diagramas/*.mmd`.

## 9. Cuentas de prueba, modo demo y pruebas

- **Cuentas obligatorias del enunciado** (docente `esuarezlo@unsa.edu.pe`, estudiante `esuarezlo@gmail.com`): requieren el backend real con inicio de sesión de Google. **No pudieron probarse** (sin credenciales). En el modo demo se entra con los botones de login.
- **Modo demo** (`data/demo/`): `DemoStore` con cursos, estudiantes y 43 anuncios de ejemplo (públicos/privados, prioridades, fechas de agosto a octubre), comentarios y notificaciones en memoria. Los datos **se reinician al cerrar la app**; lo guardado en Room (borradores, buzón) **sí persiste**. `FakePostRepository.getPosts` imita al servidor: el docente ve todo; un estudiante, los públicos y los privados dirigidos a él.
- **Pruebas manuales realizadas** (emulador `Pixel_36`): búsqueda/filtros/orden; publicar al curso y a un estudiante; borradores (guardar, reabrir, eliminar, persistir tras `force-stop`, aislamiento por cuenta); envío en modo avión y con la app cerrada (`am kill`); reintento automático al volver la red; prevención de duplicados con `drop_response`; privacidad docente/estudiante; migración Room 5→6 conservando notificaciones. Evidencia en `Parte3-Anuncios-Borradores-Offline/evidencias/` y `Actividad-Ejecucion-Segundo-Plano/evidencias/`.
- **No probado:** backend real, estado `FAILED` y botón Reintentar, reinicio del dispositivo, pruebas unitarias.

## 10. Estado de cumplimiento del enunciado (Parte 3)

Lista de verificación del enunciado (`CONT3 2026B IDNP_PROY03_ENUNCIADO.pdf`). «Demo» = verificado en el emulador con datos simulados.

| N | Criterio | Estado | Detalle |
|---|---|---|---|
| 1 | Crear anuncios públicos y privados | ✅ Implementado (demo) | §7.3 |
| 2 | Muro de anuncios del docente | ✅ Implementado (demo) | §7.2 |
| 3 | Comentarios del docente | 🟡 Parcial | Consultar y publicar sí; sin tiempo real (§7.6) |
| 4 | Muro de anuncios del estudiante | ✅ Implementado (demo) | Mismo muro; privados filtrados por destinatario |
| 5 | Comentarios del estudiante | 🟡 Parcial | Igual que el 3 |
| 6 | Visualización de cursos registrados | ✅ Implementado (demo) | §7.7 |
| 7 | Actualización automática del muro | 🟡 Parcial | Se refresca al entrar y al confirmarse un envío propio; no incorpora anuncios de otros usuarios en vivo |
| 8 | Guardado automático de borradores | ✅ Implementado | §7.4 |
| 9 | Envío de anuncios sin conexión | ✅ Implementado (demo) | §7.5 |
| 10 | Reintento automático de pendientes | ✅ Implementado (demo) | WorkManager + backoff |
| 11 | Prevención de publicaciones duplicadas | ✅ Implementado (demo) | 3 capas; la 3.ª es por contenido |
| 12 | Actualización automática de comentarios | ❌ No implementado | |
| 13 | Liberación de recursos al salir de comentarios | ❌ No aplica / no implementado | No hay suscripciones en tiempo real que liberar |
| 14 | Descarga de anuncios tras iniciar sesión | ✅ Implementado | `PostViewModel.init` → `service-posts` |
| 15 | Descarga de comentarios al ingresar a su interfaz | ✅ Implementado | `PostCommentViewModel.init` |
| 16 | Notificaciones de nuevos anuncios | 🟡 Parcial | Recepción FCM, Room, centro de alertas y sync periódica; **no hay emisor de push en el repo** y no se probó de extremo a extremo |
| 17 | Notificaciones con título y resumen | 🟡 Parcial | Se muestran título y mensaje del payload recibido |
| 18 | Navegación al anuncio desde la notificación | ❌ No implementado | Falta `PendingIntent` |
| 19 | Buenas prácticas y mecanismos técnicos | ✅ Mayormente | ViewModel, `LaunchedEffect`/`DisposableEffect`, corrutinas con *dispatchers*, WorkManager y Room |

Parte 3, §3.2 y §3.3 y entregable de diagrama de BD: ver [`Parte3-Anuncios-Borradores-Offline/README.md`](Parte3-Anuncios-Borradores-Offline/README.md).

## 11. Limitaciones conocidas
- Probado solo en modo demo; los repositorios reales y las Edge Functions no se ejecutaron en esta entrega.
- Sin actualización en tiempo real de muro ni comentarios (Supabase Realtime está declarado como dependencia, pero no se usa).
- Sin emisor de notificaciones push ni apertura del anuncio desde la notificación; en el emulador el token FCM no se obtiene porque `google-services.json` es ficticio.
- La prioridad del anuncio no se guarda en el servidor del docente.
- La fecha de los anuncios solo trae día (sin hora).
- `StudentContactScreen` vacía; «Recordar cuenta» no restaura la sesión; un estudiante ve el botón de crear anuncio.
- `usesCleartextTraffic="true"` y `network_security_config` con IP locales de desarrollo.
- APK de release sin firmar y sin pruebas automatizadas.
- Las migraciones SQL del equipo no coinciden con el esquema del docente (§4).

## 12. Evidencias (capturas)

**Parte 2** (emulador Pixel 36):

| Muro con 43 anuncios | Búsqueda «examen» | Filtro Privados |
|---|---|---|
| ![](capturas/01_muro.png) | ![](capturas/02_busqueda.png) | ![](capturas/14_filtro_privados.png) |

| Sin resultados | Formulario privado | Privado publicado |
|---|---|---|
| ![](capturas/13_sin_resultados.png) | ![](capturas/06_form_privado.png) | ![](capturas/11_publicado_privado.png) |

| Borrador guardado | Borrador tras cerrar la app | Borrador reabierto | Otra cuenta: sin borradores |
|---|---|---|---|
| ![](capturas/08_borradores.png) | ![](capturas/09_borrador_persiste.png) | ![](capturas/10_borrador_reabierto.png) | ![](capturas/12_otra_cuenta.png) |

**Parte 3 y segundo plano:** capturas, registros de `logcat` y fragmentos de código en [`Parte3-Anuncios-Borradores-Offline/evidencias/`](Parte3-Anuncios-Borradores-Offline/evidencias) y [`Actividad-Ejecucion-Segundo-Plano/evidencias/`](Actividad-Ejecucion-Segundo-Plano/evidencias).

**Decisiones de diseño de la Parte 2 (qué se mantuvo y qué cambió respecto al examen):** se mantuvo el formulario único con selector de audiencia, el resumen de destinatario, el reinicio del estudiante al cambiar de curso, el muro compacto con búsqueda visible, la tarjeta con acciones separadas y el mensaje de vacío con «Limpiar filtros». Cambió: (1) el orden se aplica sobre fechas normalizadas a `aaaaMMdd`; (2) la búsqueda también compara código y nombre del curso; (3) se añadió **Borradores (n)** en la cabecera; (4) los filtros usan `FilterChip` + menús en filas fijas en vez de `LazyRow`. La prueba de usabilidad con personas ajenas al equipo **queda pendiente de registrar por el equipo**. Más detalle en [`informe/INFORME_PROYECTO_2.md`](informe/INFORME_PROYECTO_2.md).
