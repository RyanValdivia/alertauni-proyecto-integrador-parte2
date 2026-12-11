# AlertaUNI — Proyecto Integrador (IDNP 2026B)

AlertaUNI es una aplicación Android (Kotlin + Jetpack Compose) para que un **docente** publique anuncios (públicos para todo un curso o privados para un estudiante) y los **estudiantes** los consulten, comenten y reciban alertas. Está construida sobre el proyecto base entregado por el docente y acumula el trabajo de las evaluaciones anteriores:

| Entrega | Contenido | Dónde está |
|---|---|---|
| Examen 1 / Actividad "Ejecución y funcionalidades" | Cómo ejecutar la app y qué hacía | [`Docs/EJECUCION_Y_FUNCIONALIDADES.md`](Docs/EJECUCION_Y_FUNCIONALIDADES.md) |
| Proyecto Parte 1 (UniPass, prototipo independiente) | Incorporación a un curso con QR dinámico (TOTP) | [`project/`](project) (no forma parte de la app AlertaUNI) |
| Proyecto Parte 2 | Muro compacto, búsqueda, filtros, privados, borradores | [`informe/INFORME_PROYECTO_2.md`](informe/INFORME_PROYECTO_2.md) |
| Actividad "Ejecución en segundo plano" | WorkManager y corrutinas | [`Actividad-Ejecucion-Segundo-Plano/`](Actividad-Ejecucion-Segundo-Plano) |
| **Proyecto Parte 3** | Autoguardado de borradores, envío sin conexión con reintentos y sin duplicados, diagrama de BD | [`Parte3-Anuncios-Borradores-Offline/README.md`](Parte3-Anuncios-Borradores-Offline/README.md) |

> **Estado de esta versión.** La app compila, tiene **49 pruebas unitarias en verde** y fue **probada en un emulador contra el Supabase real del equipo** (proyecto `scjqnfyziuzhogebsmnx`) con sesión real, incluido el inicio de sesión con Google: publicar, privados, envío sin conexión con la app cerrada, muro y comentarios en vivo, notificaciones, matrícula por código, archivar anuncios y activar/desactivar comentarios (capturas en [`AlertaUNI/supabase/tests/evidencias-android/`](AlertaUNI/supabase/tests/evidencias-android)). Sin credenciales de Supabase la app arranca en **modo demo** (datos en memoria). Lo que **no** está hecho se detalla en [§10](#10-estado-de-cumplimiento-del-enunciado-parte-3) y [§11](#11-limitaciones-conocidas); lo principal: el **push real (FCM)** está implementado y Firebase lo acepta (§4), pero la llegada al teléfono la confirman solo quienes tienen el APK.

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
| JDK para ejecutar Gradle | **22** según la configuración actual del repo (`gradle.properties` y `gradle/gradle-daemon-jvm.properties`, ver nota). Con **JDK 17** también compila si se omite esa configuración (verificado) |
| Gradle | 9.5.0 (lo descarga el wrapper `gradlew`) |
| Android Gradle Plugin / Kotlin | 8.12.0 / 2.0.21 |
| `compileSdk` / `targetSdk` / `minSdk` | 36 / 36 / **28** (Android 9+) |
| Compatibilidad Java del código | 11 |
| Android SDK | plataforma 36 y herramientas (`platform-tools`, `emulator`) |
| Emulador usado en las pruebas | AVD `Pixel_36` (Android 36, x86_64, Google APIs) |

> **Nota sobre el JDK.** `AlertaUNI/gradle.properties` fija `org.gradle.java.home=C:\\Program Files\\Java\\jdk-22` y `gradle-daemon-jvm.properties` pide `toolchainVersion=22`. En una máquina sin JDK 22 en esa ruta el build falla (`Java home supplied is invalid`). Opciones: instalar el JDK 22 en esa ruta, o ajustar localmente esas dos configuraciones. Con JDK 17, tras quitar temporalmente `gradle-daemon-jvm.properties`, `./gradlew :app:assembleDebug -Dorg.gradle.java.home=<ruta-jdk17>` compila correctamente (verificado).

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
$env:JAVA_HOME    = "C:\Program Files\Java\jdk-22"   # ver nota del JDK en §1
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
En la pantalla de login elegir una de las **cuentas de prueba** de la tarjeta de modo demo (docente y estudiante obligatorios, más cuatro estudiantes del equipo; ver §9). Alternativa: abrir el proyecto en Android Studio y ejecutar la configuración `app`.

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
Hay **49 pruebas unitarias, todas en verde** (`:app:testDebugUnitTest`): `PostAuthorizationTest`, `PostOrderingTest`, `TestAccountsCatalogTest`, `CourseFilterTest`, `NotificationSummaryFormatterTest`, `BackendContractTest` (respuestas reales del servidor), `CommentMergeTest`, `ArchivedFilterTest` y la plantilla `ExampleUnitTest`. No hay pruebas de UI (solo la plantilla `ExampleInstrumentedTest`). Lo demás se verificó manualmente en el emulador (ver §9).

### 3.4 Ejecutar contra el backend real (Supabase)
1. Crear `AlertaUNI/local.properties` con `SUPABASE_URL`, `SUPABASE_ANON_KEY` y `GOOGLE_WEB_CLIENT_ID` (§2.3). **Con esas claves presentes la app usa el backend real; sin ellas usa el modo demo** (`data/di/RepositoryModule.kt` elige al arrancar). Ya no hay que editar código.
2. Tener el backend aplicado (migraciones y funciones, ver [`AlertaUNI/supabase/README.md`](AlertaUNI/supabase/README.md)) y el proveedor Google activado en Supabase (§4).
3. Iniciar sesión con **Continuar con Google**. En builds **debug** con backend configurado existe además una tarjeta «ACCESO DE PRUEBAS (SOLO DEBUG)» para entrar con correo y contraseña de Supabase Auth; **no existe en release**.

## 4. Backend (Supabase) y servicios externos

La app **no tiene API REST propia**: consume **Edge Functions de Supabase** con `supabaseClient.functions.invoke(...)`; los nombres están en `data/remote/api/ApiConstants.kt`. El código del servidor y sus pruebas viven en [`AlertaUNI/supabase/`](AlertaUNI/supabase) (instrucciones de despliegue en su `README.md`).

| Función | Uso |
|---|---|
| `service-check-profile`, `service-update-profile`, `service-create-account` | perfil y rol (primer inicio de sesión) |
| `service-update-fcm-token` | guardar el token FCM del dispositivo |
| `service-posts` | anuncios del usuario (con `{post_id}` devuelve uno solo) |
| `service-post-add`, `service-post-private-add` | crear anuncio público / privado (idempotentes por `client_id`) |
| `service-post-update` | **docente**: archivar/desarchivar y activar/desactivar comentarios |
| `service-course-catalog`, `service-student-enrollment` | cursos del usuario |
| `service-find-course-catalog`, `service-course-enroll`, `service-course-student` | buscar por código, matricularse, estudiantes de un curso |
| `service-comments`, `service-comment-add`, `service-comment-add-private` | comentarios |
| `service-notifications`, `service-notification-read`, `service-notification-delete` | centro de alertas |
| `service-push-send` | envía el push FCM de una notificación (lo invoca el *trigger* de la base con un secreto compartido; no lo llama la app) |

**Esquema real** (proyecto de Supabase del equipo, ids enteros): `user_profile`, `course_catalog`, `student_enrollment`, `post`, `comment`, `notification` (+ vistas). Las migraciones **aditivas** `0005_adapt_deployed_schema.sql` (columnas nuevas, `notification` con su *trigger*, RLS, política y publicación Realtime sobre `post`, índice único `client_id`) y `0006_post_archived.sql` (`post.archived`) ya están aplicadas en ese proyecto. Las migraciones antiguas del equipo (`profile`/`post` con uuid) quedaron en `AlertaUNI/supabase/legacy_migrations/` porque **no** corresponden a la base real. El esquema base no está en un archivo SQL del repo.

**Seguridad.** Las funciones validan el JWT del usuario y acceden con la *service role* aplicando las reglas de rol en el servidor (solo el docente publica/archiva; los privados solo los ve su destinatario y el docente; se comprueba la matrícula). RLS está activado en todas las tablas y vistas, de modo que la *anon key* sola no lee ni escribe datos. `verify_jwt` está desactivado en el gateway porque cada función valida el token.

**Supabase Realtime.** `post` está en la publicación `supabase_realtime`; una política RLS hace que cada usuario reciba solo los anuncios que le corresponden. La app usa el evento solo como aviso y pide el anuncio completo a `service-posts`.

**Inicio de sesión con Google.** Activado en Authentication → Providers → Google con el Client ID web de `local.properties` y *Skip nonce checks* (la app pide el token sin nonce). En Google Cloud debe existir además un cliente Android con el paquete `com.erns.alertauni` y el SHA-1 de la clave de firma usada.

**Notificaciones push (FCM).** La app recibe pushes de tipo *datos* (`title`, `summary`, `postId`, `courseCode`, `notificationId`), muestra el aviso y al tocarlo abre el anuncio. El envío lo hace el servidor: al insertarse una fila en `notification`, un *trigger* (`0007_push_on_notification.sql`, con `pg_net`) llama a la función `service-push-send`, que envía el push FCM v1 al `fcm_token` del destinatario y descarta los tokens inválidos. Está **desplegado y configurado**: el secreto `FCM_SERVICE_ACCOUNT` (clave de la cuenta de servicio `firebase-adminsdk-fbsvc@alertauni-11350…`, que **no** está en el repositorio) ya está cargado y Firebase aceptó los envíos de prueba (HTTP 200). El APK debe compilarse con el `google-services.json` real del proyecto `alertauni-11350`; con el ficticio el teléfono no obtiene token. No hace falta recompilar la app para recibir pushes. Si la clave se revoca o falta, la función responde `skipped: no_credentials` y las alertas siguen viéndose dentro de la app.

**Pruebas del backend** (`AlertaUNI/supabase/tests/`): `fcm_test.ts` (firma del JWT, mensaje FCM y descarte de tokens), `db_test.mjs` (migración, *triggers* y RLS sobre un Postgres local, 28 comprobaciones), `fn_test.ts` (lógica de las funciones) y `deno check` de los tipos. Además se ejecutó, contra el proyecto real y con usuarios temporales ya eliminados, una batería de 62 llamadas a las funciones, 5 de Realtime y 17 de `service-post-update`.

> **Backend del docente (`Backend/supabase/`).** Es la copia original entregada por el docente (11 funciones sobre un esquema `user_profile`/`student`/`professor`). Las funciones **desplegadas hoy en el proyecto son las de `AlertaUNI/supabase/functions`**, no estas.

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
- **Inyección:** `AppModule` (DataStore, `AppDatabase`, `NotificacionDao`), `DatabaseModule` (`DraftDao`, `PendingPostDao`), `SupabaseModule` (cliente Supabase con `Functions`, `Auth` y `Realtime`), `RepositoryModule` (interfaz → implementación; **enlaza las implementaciones demo salvo `CommentRepository`, que usa la real**), `NetworkModule` (vacío).
- **Side effects:** `LaunchedEffect` (recolectar estados, refrescar al entrar, autoguardado con *debounce*), `DisposableEffect` (volcar el borrador al salir de la pantalla), `rememberCoroutineScope` para *snackbars*.
- **Corrutinas y *dispatchers*:** `viewModelScope` para la lógica de pantalla; `Dispatchers.IO` + `withContext` para red y disco (p. ej. `CourseViewModel.findCourse`, que además cancela la búsqueda previa).
- **Tiempo real:** anuncios por Supabase Realtime (`callbackFlow`); comentarios por sondeo cada 4 s mientras la pantalla está visible.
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
│   │   ├── work/                    # BackgroundWork + 4 Workers (envío, sync, token FCM, push demo)
│   │   ├── services/                # MiFirebaseService, AnnouncementNotificationHelper, NotificationSummaryFormatter
│   │   ├── domain/manager/          # DataStoreHelper
│   │   ├── security/                # CryptoManager, SessionRepository (sin uso, ver §7.1)
│   │   └── ui/theme/, common/       # common/PostOrdering (orden y fusión de anuncios)
│   ├── app/src/test/                # Pruebas unitarias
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
- **Archivos:** `screen/login/LoginScreen.kt`, `ProfileScreen.kt`, `LoginViewModel.kt`; `screen/common/AccountMenuButton.kt`; `data/repository/AuthRepository(Impl)`, `data/remote/AuthDataSource.kt`, `domain/manager/DataStoreHelper.kt`; `data/demo/DemoRepositories.kt` (`TestAccountsCatalog`).
- **Propósito:** identificar al usuario y su rol (`PROFESSOR` / `STUDENT`).
- **Flujo real (backend):** «Autenticación con Google» → `CredentialManager` con `GOOGLE_WEB_CLIENT_ID` obtiene un `idToken` → `signInSupaWithGoogle` lo canjea en Supabase Auth → se guardan uid, correo, nombre y apellido en DataStore → `checkProfile` (`service-check-profile`). Si el perfil existe se guarda el rol y se pasa al menú; si no, `IncompleteProfile` lleva a `ProfileScreen`, donde se elige Docente/Estudiante (`service-update-profile`).
- **Descarga posterior al login (enunciado 3.5):** tras autenticarse, `LoginViewModel` llama a `PostRepository.prefetchPosts()`; el muro consume esa caché (`consumePrefetchedPosts`) y evita una segunda descarga. No se descargan comentarios en este paso.
- **Flujo demo:** la pantalla de login muestra una tarjeta con las **cuentas de prueba** (`TestAccountsCatalog`): docente `esuarezlo@unsa.edu.pe`, estudiante `esuarezlo@gmail.com` y cuatro estudiantes del equipo. `startDemoAccount(cuenta)` guarda sus datos en DataStore (en `Dispatchers.IO`) y marca `Authenticated`.
- **Cierre de sesión:** el menú de cuenta (`AccountMenuButton`) abre un diálogo de confirmación; `logout()` limpia en DataStore el rol, correo, uid y token de sesión y vuelve al login.
- **Validaciones:** si no hay rol guardado se muestra «No se encontro el tipo de usuario»; en `ProfileScreen` no se crea el perfil sin elegir rol.
- **Salidas:** `onLoginSuccess(rol)` que habilita `MainMenuScreen`; registro del token FCM en segundo plano (§7.9).
- **Notas:** `security/CryptoManager.kt` y `SessionRepository.kt` (AES-GCM con AndroidKeyStore) existen pero **ningún código los usa**. No se verificó si «Recordar cuenta» restaura la sesión al reabrir (el rol se borra al iniciar el `LoginViewModel`).

### 7.2 Muro de anuncios (Posts)
- **Archivos:** `screen/post/PostScreen.kt`, `PostViewModel.kt`; `screen/proposal/Problem2Board.kt`; `data/repository/PostRepository(Impl)`, `PostDataSource`.
- **Propósito:** listar los anuncios del usuario y publicar nuevos.
- **Datos:** `PostEntity` (curso, título, contenido, fecha `dd/MM/yyyy`, autor, privado/público, destinatario, prioridad, comentarios). Al crear `PostViewModel` se cargan el catálogo de cursos y los anuncios: primero se intenta la caché del login (`consumePrefetchedPosts`) y, si no hay, `service-posts`; el servidor decide cuáles corresponden al usuario (privados solo para docente y destinatario).
- **Interfaz (Parte 2):** buscador siempre visible; filtros por curso y tipo (Todos/Públicos/Privados); orden Más recientes/Más antiguos; tarjetas con vista previa y acciones **Ver detalle** y **Comentarios**; pantalla de detalle; mensaje «No se encontraron anuncios» con «Limpiar filtros».
- **Búsqueda** (`applyCriteria`): coincidencia parcial en título, contenido, código y nombre de curso, ignorando mayúsculas y tildes; se combina con curso, tipo y rango de fechas. Los criterios viven en el `PostViewModel` (`query`, `course`, `vis`, `sort`).
- **Orden:** los anuncios más recientes primero (`common/PostOrdering.sortNewestFirst`, con pruebas `PostOrderingTest`); la fecha del servidor llega como texto y se normaliza para ordenar.
- **Feedback:** *snackbars* «Anuncio en cola: se publicará cuando haya conexión» y «Anuncio publicado» (este último al confirmar el servidor).
- **Actualización automática del muro:** mientras el muro está visible, `PostViewModel.startRealtimeUpdates()` recolecta `PostRepository.observeNewAnnouncements()`. En el backend real es una suscripción **Supabase Realtime** a las inserciones de la tabla `post` (`PostDataSource.observeNewPostsRealtime`, un `callbackFlow` que desuscribe el canal al cerrarse); cada anuncio nuevo se fusiona (`PostOrdering.mergeAnnouncement`) sin volver a descargar la lista. Se detiene con `stopRealtimeUpdates()` y en `onCleared()`. Además se refresca cuando el buzón de salida confirma un envío propio. La variante demo emite los anuncios desde `FakePostRepository`. *No se ejecutó contra Realtime real.*
- **Archivados:** el docente puede archivar/desarchivar un anuncio desde su detalle («Archivar anuncio»). Los archivados salen del muro normal (Todos/Públicos/Privados) y se consultan en el filtro **Archivados** (también para el estudiante, solo lectura); llevan la etiqueta ARCHIVADO. El estado vive en el servidor (`post.archived`, función `service-post-update`); la lógica del filtro está probada en `ArchivedFilterTest`.
- **Comentarios activados/desactivados:** el docente decide al **crear** el anuncio (interruptor «Permitir comentarios» del formulario, que también se guarda en el borrador y en el buzón de salida) y puede cambiarlo después desde el detalle. El estudiante ve «Los comentarios de este anuncio están desactivados» (el servidor además rechaza comentar con 403 `COMMENTS_DISABLED`).
- **Autorización de privados:** la regla de visibilidad está cubierta por `PostAuthorizationTest`.
- **Pendiente:** no se verificó si un estudiante sigue viendo el botón «+» de crear anuncio.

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
- **Descarga bajo demanda:** al abrir un anuncio se descargan **solo sus comentarios** (`service-comments`, parámetro `post_id`) en `Dispatchers.IO`. Se muestran en orden cronológico, con los nuevos al final (estilo mensajería), los propios a la derecha.
- **Actualización automática:** `PostCommentScreen` registra un `DisposableEffect` que llama a `startObservingComments()` al entrar y `stopObservingComments()` al salir. El ViewModel ejecuta un **sondeo cada 4 s** (`delay(4000)` dentro de `viewModelScope`) que incorpora los comentarios nuevos; el `Job` se cancela al abandonar la pantalla y en `onCleared()`. **Es sondeo, no Supabase Realtime.**
- **Comentarios desactivados:** `PostCommentViewModel` consulta `PostRepository.getPost` al abrir y en cada sondeo; si el docente desactiva los comentarios, el campo de texto se reemplaza por un aviso (y vuelve solo si los reactiva), conservando el historial.
- **Botón de retroceso:** la cabecera de comentarios tiene una flecha que vuelve al muro.
- **Mejoras del chat (tomadas del análisis de layouts del Examen 2):** chat centrado con ancho máximo de 720 dp, márgenes por *notch* y barra de navegación, la lista baja sola al llegar un mensaje, el texto escrito sobrevive a la rotación (`rememberSaveable`), Enter envía (`ImeAction.Send`), botón de enviar deshabilitado sin texto, en horizontal se oculta la barra inferior y la cabecera se compacta, `windowSoftInputMode=adjustResize`.
- **Enviar:** `service-comment-add`; si el servidor confirma, el comentario se añade a la lista.
- **Nota:** `CommentRepository` está enlazado a la implementación real; en modo demo sin backend los comentarios no cargan.

### 7.7 Cursos
- **Archivos:** `screen/course/StudentCourseScreen.kt`, `AddCourseDialog.kt`, `QrScannerDialog.kt`, `CourseViewModel.kt`; `StudentRepository(Impl)`, `StudentDataSource`.
- **Lista:** cursos matriculados (código, nombre, tipo, grupo, docente) vía `service-student-enrollment`, con estados de carga, éxito y error (botón «Reintentar»), búsqueda de texto y filtro por tipo de curso con `FilterChip` (`filterEnrollments`, probado en `CourseFilterTest`), «Limpiar filtros» y acción «Ver anuncios» que abre el muro filtrado por ese curso.
- **Agregar curso:** escribir o escanear (CameraX + ZXing; permiso `CAMERA`, opcional) un **código de clase** → `findCourse` (`service-find-course-catalog`) muestra el curso → «Registrarme» llama `courseEnroll` y recarga la lista. Si el código no existe se emite `CourseNotFound` y el diálogo muestra el error. `findCourse` corre en `Dispatchers.IO` y **cancela la búsqueda anterior** si llega otro código.
- **Modo demo:** el código `ABC123` encuentra un curso.
- **Nota:** el QR es el del **código de clase** (texto). El QR dinámico TOTP pertenece al prototipo independiente `project/` (UniPass), no a esta app.

### 7.8 Contactos
- **Archivos:** `screen/contact/TeacherContactScreen.kt`, `ContactViewModel.kt`, `AddCommentPrivateDialog.kt`; `ContactRepository(Impl)`, `AnnounceRepository(Impl)`.
- **Docente:** selecciona un curso (chips) y ve sus estudiantes (`service-course-student`); desde cada estudiante envía un **anuncio privado**, y desde el mismo formulario puede publicar «Todo el curso». Ambos usan el buzón de salida.
- **Estudiante:** `StudentContactScreen` lista los **docentes de sus cursos** (tarjetas con datos y botón «Correo» que abre el cliente de correo; estado vacío si no hay cursos).

### 7.9 Notificaciones y servicios en segundo plano
- **Archivos:** `screen/notifications/NotificationCenterScreen.kt`, `NotificationCenterViewModel.kt`; `NotificationRepository(Impl)`, `NotificationDataSource`; `services/MiFirebaseService.kt`; `work/SyncNotificationsWorker.kt`, `work/RegisterFcmTokenWorker.kt`; `data/local/NotificacionDao.kt`, `NotificacionEntity.kt`.
- **Centro de alertas:** lista local (Room) con filtros Todas / No leídas / Leídas, búsqueda, marcar leída/no leída, marcar todas, eliminar y vaciar; los cambios se reflejan en el servidor (`service-notification-read/delete`) cuando hay red.
- **Recepción FCM:** `MiFirebaseService.onMessageReceived` interpreta el payload (`NotificationSummaryFormatter.parsePayload`), arma un **título** (con el código del curso) y un **resumen breve de máx. 110 caracteres** (sin el contenido completo ni adjuntos; `NotificationSummaryFormatterTest`), lo muestra con `AnnouncementNotificationHelper` y lo guarda en Room junto con el `postId`. `POST_NOTIFICATIONS` se solicita al abrir en Android 13+.
- **Sincronización:** `SyncNotificationsWorker` (periódico cada 15 min con red + una al iniciar) refresca el centro desde `service-notifications`; reintenta con backoff y se rinde tras 3 intentos.
- **Registro del token:** `RegisterFcmTokenWorker` envía el token a `service-update-fcm-token` con reintento hasta lograrlo (`onNewToken` y tras el login).
- **Navegación al anuncio:** la notificación lleva un `PendingIntent` a `MainActivity` con `extra_post_id`; `MainActivity` lo captura (app cerrada o abierta), `MainMenuScreen` navega al muro y abre ese anuncio. Lo mismo ocurre al tocar una alerta del centro de notificaciones (`onOpenPost`). *No se ejecutó en el emulador.*
- **Push de demostración:** `DemoPushNotificationWorker` simula, con WorkManager y aunque la app esté cerrada, la llegada de la notificación de un anuncio de `DemoStore`. **No es un push real de FCM** (el real lo envía `service-push-send`, §4).

### 7.10 Código sin uso
`navigation/AppNavigation.kt` y `screen/home/*` (flujo alterno, sin uso en el flujo principal), `data/model/ChatMessage*.kt` + `ChatApiService`, `data/remote/AuthInterceptor`/`FirebaseTokenProvider`, `security/*`, y los paquetes generados de Firebase Data Connect en `src/main/kotlin`. Se conservan del proyecto base; ninguno interviene en el flujo actual.

## 8. Base de datos

**Local (Room, `notificaciones-db`, versión 7)** — `AppDatabase`:

| Tabla | Entidad | Contenido |
|---|---|---|
| `notificaciones` | `NotificacionEntity` | Alertas (id, título, cursoId, mensaje, fecha, leída, `remoteId` único, `postId` para navegar al anuncio) |
| `drafts` | `DraftEntity` | Borradores por cuenta (`ownerKey`, curso, audiencia, estudiante, prioridad, título, contenido) |
| `pending_posts` | `PendingPostEntity` | Buzón de salida (`clientId` PK, estado, intentos, `serverPostId`, `lastError`, fechas) |

`MIGRATION_5_6` crea `pending_posts` y `MIGRATION_6_7` (del equipo, añade `postId`) conservan los datos; si falta otra migración se usa `fallbackToDestructiveMigration()` (borra los datos locales). Preferencias de sesión en DataStore (`auth_prefs`).

**Remota (Supabase):** esquema del docente en [`Docs/Modelo base datos.png`](Docs/Modelo%20base%20datos.png). Diagramas generados para la Parte 3 (entregable 3):

| Remota | Local (Room; diagrama de la v6, la v7 solo añade `notificaciones.postId`) |
|---|---|
| ![](Parte3-Anuncios-Borradores-Offline/diagramas/bd_remota.png) | ![](Parte3-Anuncios-Borradores-Offline/diagramas/bd_local.png) |

Fuentes Mermaid: `Parte3-Anuncios-Borradores-Offline/diagramas/*.mmd`.

### Diagrama entidad-relación integrado

Para consultar el esquema completo de la base de datos desde este README, se incluye una versión integrada con las tablas principales de Supabase (`user_profile`, `course_catalog`, `student_enrollment`, `post`, `comment` y `notification`):

![Diagrama entidad-relación de AlertaUNI](BD_Diagram_IDNP.png)

También está disponible en otros formatos para ampliar la imagen o descargarla:

- [Abrir como SVG](BD_Diagram_IDNP.svg) — recomendado para hacer zoom sin perder calidad.
- [Ver como PNG](BD_Diagram_IDNP.png) — vista previa compatible con GitHub y otros visores.
- [Descargar como PDF](BD_Diagram_IDNP.pdf) — versión lista para imprimir o adjuntar al informe.

## 9. Cuentas de prueba, modo demo y pruebas

- **Cuentas del enunciado:** docente `esuarezlo@unsa.edu.pe` y estudiante `esuarezlo@gmail.com`. Existen como **perfiles precargados** en la base real (`user_profile`) y se enlazan solos a su usuario de Auth por correo en el primer inicio de sesión con Google. **Esas dos cuentas de Google no pudieron probarse** (son del docente); el inicio de sesión con Google se probó con otra cuenta real del equipo. En modo demo estas cuentas se eligen desde la tarjeta «CUENTAS DE PRUEBA» (`TestAccountsCatalogTest`).
- **Datos sembrados** (`AlertaUNI/supabase/seed/`, scripts idempotentes): `seed_demo_cuentas_obligatorias.sql` deja para el **docente** `esuarezlo@unsa.edu.pe` dos cursos (IDNP-2026B, código `6A7351`, y un laboratorio, `IDNPLB`) con 9 anuncios (públicos, uno privado para él, uno para Ana, uno con comentarios desactivados, uno archivado) y comentarios, y para el **estudiante** `esuarezlo@gmail.com` sus matrículas y alertas; `seed_demo_fabian_sergio.sql` hace lo mismo para el docente `ryanfabianv@gmail.com` y el estudiante `shanccom@unsa.edu.pe`.
- **Para que las cuentas del enunciado puedan entrar con Google** (lo hace el dueño del proyecto de Google Cloud `566618973467`): agregarlas como *usuarios de prueba* en la pantalla de consentimiento de OAuth (o publicar la app) y registrar el SHA-1 de la firma del APK que se entregue como cliente Android. El perfil, el rol y los datos ya existen; se enlazan solos por correo en el primer inicio de sesión.
- **Cuenta nueva:** si el correo no tiene perfil, la app muestra «Información obtenida de Google» para elegir Docente/Estudiante y crea el perfil (`service-update-profile`). Un docente nuevo no ve cursos hasta que se le asigne uno en `course_catalog`; un estudiante se matricula con el **código de clase** (columna `course_catalog.class_code`).
- **Modo demo** (`data/demo/`): datos en memoria (43 anuncios de ejemplo, cursos, estudiantes) cuando no hay credenciales; se reinician al cerrar la app, mientras que lo guardado en Room (borradores, buzón) persiste.
- **Pruebas automatizadas:** **49 pruebas unitarias** en verde (`:app:testDebugUnitTest`): orden y autorización de anuncios, cuentas de prueba, filtro de cursos, filtro de archivados, resumen de notificaciones, fusión de comentarios y **contrato con respuestas reales del servidor** (`BackendContractTest`, fixtures en `app/src/test/resources/backend/`). Más las del backend (§4).
- **Pruebas en el emulador contra el backend real** (`Pixel_36`), con capturas en `AlertaUNI/supabase/tests/evidencias-android/`: login (correo en debug y Google), publicar público y privado, envío en modo avión con cierre de la app y reintento automático (llegó una sola vez), privacidad entre estudiantes, alertas que abren el anuncio, comentarios en vivo sin duplicado, muro en vivo, matrícula por código, archivar y desarchivar, activar/desactivar comentarios (también en vivo) y modo horizontal. Los datos de prueba se eliminaron de la base al terminar.
- **Pruebas anteriores en modo demo:** borradores (guardar, reabrir, persistir, aislamiento por cuenta), buzón de salida con `drop_response`, migración Room (evidencias en `Parte3-Anuncios-Borradores-Offline/evidencias/` y `Actividad-Ejecucion-Segundo-Plano/evidencias/`).
- **No probado:** estado `FAILED` y botón Reintentar, reinicio del dispositivo, pruebas de interfaz automatizadas, push FCM real.

## 10. Estado de cumplimiento del enunciado (Parte 3)

Lista de verificación del enunciado (`CONT3 2026B IDNP_PROY03_ENUNCIADO.pdf`). «Demo» = verificado en el emulador con datos simulados.

| N | Criterio | Estado | Detalle |
|---|---|---|---|
| 1 | Crear anuncios públicos y privados | ✅ Implementado y probado con el backend real | §7.3 |
| 2 | Muro de anuncios del docente | ✅ Implementado y probado con el backend real | §7.2 (incluye Archivados) |
| 3 | Comentarios del docente | ✅ Implementado y probado con el backend real | Consulta, publicación y activar/desactivar (§7.6) |
| 4 | Muro de anuncios del estudiante | ✅ Implementado y probado con el backend real | Mismo muro; privados filtrados por destinatario |
| 5 | Comentarios del estudiante | ✅ Implementado y probado con el backend real | Igual que el 3 |
| 6 | Visualización de cursos registrados | ✅ Implementado y probado con el backend real | §7.7 (matrícula por código verificada) |
| 7 | Actualización automática del muro | ✅ Implementado y probado con el backend real | Supabase Realtime + fusión incremental: el anuncio nuevo aparece sin recargar |
| 8 | Guardado automático de borradores | ✅ Implementado | §7.4 |
| 9 | Envío de anuncios sin conexión | ✅ Implementado y probado con el backend real | §7.5 |
| 10 | Reintento automático de pendientes | ✅ Implementado y probado con el backend real | WorkManager + backoff; con la app cerrada |
| 11 | Prevención de publicaciones duplicadas | ✅ Implementado y probado con el backend real | `client_id` único en el servidor (+ 2 capas locales) |
| 12 | Actualización automática de comentarios | ✅ Implementado y probado con el backend real | Sondeo cada 4 s (§7.6), no Realtime |
| 13 | Liberación de recursos al salir de comentarios | ✅ Implementado | `DisposableEffect` + cancelación del `Job` y `onCleared()` |
| 14 | Descarga de anuncios tras iniciar sesión | ✅ Implementado | `prefetchPosts()` en el login (§7.1) |
| 15 | Descarga de comentarios al ingresar a su interfaz | ✅ Implementado | `PostCommentViewModel.init` |
| 16 | Notificaciones de nuevos anuncios | ✅ Implementado | El *trigger* crea la notificación, el centro de alertas la muestra y `service-push-send` envía el push FCM; Firebase aceptó los envíos de prueba (HTTP 200). La recepción en pantalla con la app cerrada debe confirmarse en un teléfono con el APK |
| 17 | Notificaciones con título y resumen | ✅ Implementado | `NotificationSummaryFormatter` (título + resumen ≤110 caracteres), con pruebas unitarias |
| 18 | Navegación al anuncio desde la notificación | ✅ Implementado | Probado desde el centro de alertas; el `PendingIntent` de la notificación del sistema no se probó con un push real |
| 19 | Buenas prácticas y mecanismos técnicos | ✅ Mayormente | ViewModel, `LaunchedEffect`/`DisposableEffect`, corrutinas con *dispatchers*, WorkManager y Room |

Funciones adicionales pedidas por el equipo: **Archivados** y **activar/desactivar comentarios** (§7.2), probadas con el backend real.

Parte 3, §3.2 y §3.3 y entregable de diagrama de BD: ver [`Parte3-Anuncios-Borradores-Offline/README.md`](Parte3-Anuncios-Borradores-Offline/README.md).

## 11. Limitaciones conocidas
- **El push depende de un token FCM válido:** solo recibe push quien tenga el APK compilado con el `google-services.json` real y haya concedido el permiso de notificaciones. Si la clave de servicio se revoca, deja de enviarse (las alertas siguen en la app).
- Los comentarios se actualizan por sondeo (4 s), no por Realtime; archivar o cambiar los comentarios de un anuncio no se propaga en vivo al muro de otros usuarios hasta que se refresca.
- La sesión **no se recuerda** al cerrar la app («Recordar cuenta» no restaura la sesión).
- Un estudiante ve el botón «+» de crear anuncio, pero el servidor lo rechaza (403); la interfaz no lo oculta.
- La prioridad se guarda como ALTA/MEDIA/BAJA en la base y se traduce a high/medium/low.
- Las cuentas obligatorias del enunciado (`esuarezlo@…`) no se probaron con Google real.
- El esquema base de la base de datos no está versionado como SQL en el repositorio (solo las migraciones aditivas `0005` y `0006`).
- `.env` está versionado en la raíz con la URL y las claves de Supabase y un **token de administración que debe revocarse**.
- `gradle.properties` y `gradle-daemon-jvm.properties` exigen JDK 22 en una ruta concreta de Windows (§1).
- `usesCleartextTraffic="true"` y `network_security_config` con IP locales de desarrollo; APK de release sin firmar; no hay pruebas de interfaz automatizadas.

## 12. Evidencias (capturas)

**Ejecución en el emulador contra el Supabase real** (Pixel 36; usuarios de prueba temporales ya eliminados). Todas las capturas están en [`AlertaUNI/supabase/tests/evidencias-android/`](AlertaUNI/supabase/tests/evidencias-android).

*Publicar y enviar sin conexión*

| Formulario del docente | Anuncio publicado | Sin internet: pendiente de envío | Formulario privado |
|---|---|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_02_formulario_docente.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_03_docente_anuncio_publicado.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_04_sin_internet_pendiente.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_05_formulario_privado.png" width="190"> |

El anuncio de la tercera captura se publicó solo al volver la red, con la app cerrada (WorkManager).

*Estudiante: muro, alertas y privacidad*

| Muro del estudiante | Alertas del servidor | La alerta abre el anuncio | Sin matrícula: 0 anuncios |
|---|---|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_07_estudiante_muro.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_08_estudiante_alertas.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_09_alerta_abre_anuncio.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_13_estudiante_sin_matricula.png" width="190"> |

| Agregar curso por código | Tras matricularse: sin el privado ajeno |
|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_14_agregar_curso_por_codigo.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_15_estudiante2_tras_matricularse_sin_privado.png" width="190"> |

*Tiempo real y comentarios*

![Muro en vivo: antes (4 anuncios) y después (5) sin recargar](AlertaUNI/supabase/tests/evidencias-android/ev_11_muro_en_vivo_antes_despues.png)

| Comentario en vivo del docente | Comentario propio sin duplicado |
|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_10_comentario_en_vivo.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_12_comentario_sin_duplicado.png" width="190"> |

*Archivados y comentarios activados/desactivados*

| Filtro «Archivados» | Controles del docente | Anuncio archivado | Comentarios desactivados (estudiante) |
|---|---|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_16_chip_archivados.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_17_detalle_controles_docente.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_20_anuncio_archivado.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_22_estudiante_comentarios_desactivados.png" width="190"> |

![Muro «Todos» (vacío) frente a «Archivados»](AlertaUNI/supabase/tests/evidencias-android/ev_21_muro_todos_vs_archivados.png)

*Permitir comentarios al crear y botón de retroceso*

| Formulario con «Permitir comentarios» | Comentarios con flecha de retroceso |
|---|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_25_formulario_permitir_comentarios.png" width="190"> | <img src="AlertaUNI/supabase/tests/evidencias-android/ev_26_comentarios_con_boton_atras.png" width="190"> |

*Chat: reactivación en vivo y modo horizontal*

| Comentarios reactivados sin recargar |
|---|
| <img src="AlertaUNI/supabase/tests/evidencias-android/ev_23_comentarios_reactivados_en_vivo.png" width="220"> |

![Chat en horizontal: cabecera compacta, sin barra inferior, texto conservado](AlertaUNI/supabase/tests/evidencias-android/ev_24_comentarios_horizontal.png)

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
