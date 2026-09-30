# AlertaUNI — Ejecución del proyecto y funcionalidades actuales

Documento de apoyo para el Examen 1 – 2026B (IDNP). Recoge **cómo se hizo funcionar la app**, **qué hace hoy** (con capturas del emulador) y **qué problemas se observaron** al usarla. Cada afirmación sobre el comportamiento fue comprobada ejecutando la app; los hallazgos de código citan archivo y línea.

- Rama de trabajo: `demo/local-run` (los cambios de demostración **no** están en `main`).
- Dispositivo: emulador `Pixel_36` (Android 36, x86_64, Google APIs), 1080×2400.
- Capturas: carpeta [`docs/capturas/`](capturas/).

---

## 1. Cómo se hizo funcionar

### 1.1 Qué impedía ejecutarla tal cual

El repositorio compila, pero **no puede correr contra un backend real** porque no incluye credenciales:

| Bloqueo | Evidencia | Consecuencia |
|---|---|---|
| Falta `app/google-services.json` | El plugin `com.google.gms.google-services` está aplicado en `app/build.gradle.kts` | El build falla sin ese archivo |
| URL y clave de Supabase son *placeholders* | `SupabaseModule.kt`: `"https://myurl.supabase.co"` / `"supabase_key"` | Ninguna llamada a las Edge Functions (`service-posts`, `service-post-add`, …) puede responder |
| Login solo por Google | `LoginViewModel.startSessionWithGoogle` usa `CredentialManager` con un `serverClientId` de ejemplo (`12345678-abc.apps.googleusercontent.com`) | No es posible autenticarse en el emulador |

Por lo tanto la app **no se puede ejecutar de forma funcional sin las credenciales del equipo original**. Se optó por un *modo demo* con datos en memoria (ver 1.3).

### 1.2 Requisitos del entorno usado

- JDK 17 (`JAVA_HOME=C:\Program Files\Java\jdk-17`). El `java` del `PATH` era JDK 25; Gradle usa `JAVA_HOME`.
- Android SDK en `C:\Android` (`ANDROID_HOME`), con plataforma 36 y una imagen de sistema x86_64.
- Gradle 9.5.0 (lo descarga el wrapper), AGP 8.12.0, Kotlin 2.0.21.
- Primer build: ~7 min (descarga de dependencias). Builds siguientes: ~25 s.

### 1.3 Cambios aplicados para poder ejecutarla (rama `demo/local-run`)

1. **`AlertaUNI/local.properties`** con `sdk.dir=C\:\\Android` (ya está en `.gitignore`).
2. **`AlertaUNI/app/google-services.json` falso**, solo para que el plugin de Firebase permita compilar (`project_id: demo-alertauni`, claves ficticias). No sirve para conectarse a Firebase real (las notificaciones FCM no se probaron).
3. **`data/demo/DemoRepositories.kt`** (nuevo): implementaciones falsas y en memoria de los 8 repositorios (`Post`, `Comment`, `Auth`, `Account`, `Course`, `Student`, `Contact`, `Announce`) y un `DemoStore` compartido con datos de ejemplo. Replican las reglas de los repositorios reales (p. ej. lista vacía => `Result.failure`).
4. **`data/di/RepositoryModule.kt`**: cada `@Binds` apunta al `Fake…` en vez del `…Impl`. Es el único cambio de inyección; volver al backend real es revertir esas 8 líneas.
5. **`LoginScreen.kt` / `LoginViewModel.kt`**: dos botones «Entrar como Docente / Estudiante» y `startDemoSession(userType)`, que guarda nombre, correo y rol en `DataStore` y marca `AuthState.Authenticated`. El flujo posterior (`MainAppNavigation`) es el original.

> El resto de la app (pantallas, ViewModels, navegación, `DataStoreHelper`) **no se modificó**. Los datos son ficticios (docentes y estudiantes inventados); se pierden al cerrar la app porque viven en memoria.

### 1.4 Pasos para reproducir

```powershell
# 1. Rama de demostración
git checkout demo/local-run

# 2. Compilar
cd AlertaUNI
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:ANDROID_HOME = "C:\Android"
.\gradlew.bat assembleDebug

# 3. Emulador
C:\Android\emulator\emulator.exe -avd Pixel_36

# 4. Instalar y abrir
C:\Android\platform-tools\adb.exe install -r app\build\outputs\apk\debug\app-debug.apk
C:\Android\platform-tools\adb.exe shell am start -n com.erns.alertauni/.MainActivity
```

En la pantalla de login pulsar **Entrar como Docente** o **Entrar como Estudiante**. Para probar la búsqueda de curso por código usar `ABC123`.

### 1.5 Problemas encontrados al ejecutar (y solución)

| Problema | Causa | Solución |
|---|---|---|
| Build no arrancaba | Sin `google-services.json` | Archivo falso local (1.3-2) |
| Aviso `NDK ... did not have a source.properties` | NDK incompleto en `C:\Android\ndk` | Ignorado; la app no usa código nativo propio |
| Aviso `Kapt currently doesn't support language version 2.0+. Falling back to 1.9` | Hilt/Room usan `kapt` con Kotlin 2.0 | Solo aviso; el build termina bien |
| Login imposible | Google Sign-In sin credenciales | Botones de demo (1.3-5) |
| `adb shell input text` falló con «ñ» | `input text` solo admite ASCII | Se escribieron textos sin tildes al llenar formularios |

---

## 2. Funcionalidades actuales (verificadas en ejecución)

### 2.1 Inicio de sesión

![Login](capturas/01_login.png){width=6cm}

- Botón **Autenticación con Google** (el flujo original) y casilla **Recordar cuenta**.
- Los dos botones inferiores («MODO DEMO») solo existen en la rama `demo/local-run`.
- El rol (`PROFESSOR` / `STUDENT`) determina las pestañas del menú inferior (`MainAppNavigation.kt`).

### 2.2 Anuncios (Posts)

![Lista de anuncios – docente](capturas/02_docente_posts.png){width=6cm}

- Lista de tarjetas: código del curso, marca **Público/Privado**, fecha, título, contenido, autor con inicial en círculo y contador de comentarios.
- Tocar una tarjeta abre sus comentarios.
- La cabecera muestra el nombre del usuario logueado.
- El botón **+** abre el diálogo de nuevo anuncio.

### 2.3 Nuevo anuncio

| Diálogo vacío | Selector de curso | Formulario lleno |
|---|---|---|
| ![](capturas/03_docente_nuevo_anuncio.png){width=4cm} | ![](capturas/04_docente_selector_curso.png){width=4cm} | ![](capturas/05_docente_anuncio_lleno.png){width=4cm} |

- Campos: curso (desplegable), título (una línea), contenido (5 líneas, máx. 280 caracteres con contador).
- «Publicar» solo actúa si hay curso, título y contenido no vacíos (`AddPostDialog.kt`).
- El anuncio siempre se envía con `is_private = false` y `allow_comments = true` (`PostViewModel.kt:83`).

### 2.4 Comentarios (conversación grupal)

| Conversación | Comentario enviado |
|---|---|
| ![](capturas/12_comentarios.png){width=6.5cm} | ![](capturas/13_comentario_enviado.png){width=6.5cm} |

- Burbujas tipo chat: propios a la derecha (verde), ajenos a la izquierda con nombre en rojo.
- Campo «Mensaje» con botón de enviar. Al enviar, el comentario se añade a la lista **localmente** con autor «Tú» y fecha «Ahora» (`PostCommentViewModel.kt:84-88`) tras confirmar el backend.

### 2.4.1 Diagramas del módulo (P2 — Posts/Comentarios)

**Componentes** — capas UI → ViewModel → Repository → DataSource → Edge Functions, con el punto exacto donde falla el refresh tras publicar:

![Diagrama de componentes de Posts/Comentarios](diagramas/p2-componentes.png){width=15cm}

**Secuencia** — flujo real de «Publicar anuncio» (arriba, con el bug) y el flujo corregido que ya está implementado en esta rama (abajo, en verde):

![Diagrama de secuencia: publicar anuncio](diagramas/p2-secuencia.png){width=15cm}

### 2.5 Contactos y mensaje privado (docente)

| Contactos | Estudiantes del curso | Mensaje privado |
|---|---|---|
| ![](capturas/07_docente_contactos.png){width=4cm} | ![](capturas/09_docente_contactos_estudiantes.png){width=4cm} | ![](capturas/11_docente_mensaje_privado_lleno.png){width=4cm} |

- Chips con los cursos del docente; al elegir uno se listan sus estudiantes (código, apellidos y nombres, correo).
- El ícono de enviar abre «Anuncio privado» dirigido a ese estudiante; se envía con `PostPrivateRequest` (`receiver_private` = estudiante).

### 2.6 Cursos

| Mis cursos | Agregar curso | Búsqueda por código | Inscrito |
|---|---|---|---|
| ![](capturas/14_cursos.png){width=3.1cm} | ![](capturas/15_cursos_agregar.png){width=3.1cm} | ![](capturas/16_cursos_busqueda.png){width=3.1cm} | ![](capturas/17_cursos_registrado.png){width=3.1cm} |

- Lista de cursos matriculados (código, nombre, tipo, grupo, docente).
- «Agregar curso»: se escribe un código de clase, se busca (`findCourse`), se muestran los datos y «Registrarme» inscribe (`courseEnroll`) y recarga la lista.

### 2.7 Vista del estudiante

| Anuncios | Puede abrir «Nuevo anuncio» | Contactos |
|---|---|---|
| ![](capturas/18_estudiante_posts.png){width=4cm} | ![](capturas/19_estudiante_puede_crear_anuncio.png){width=4cm} | ![](capturas/20_estudiante_contactos.png){width=4cm} |

- Mismas pestañas *Posts* y *Cursos*; la pestaña *Contactos* del estudiante (`StudentContactScreen`) es una **pantalla vacía**.

---

## 3. Arquitectura observada

```
UI (Compose)            screen/post/PostScreen -> AddPostDialog -> PostCommentScreen
   |  collectAsState()
ViewModel (Hilt)        PostViewModel, PostCommentViewModel   (MutableStateFlow)
   |  Result<T>
Repository (interfaz)   PostRepository, CommentRepository, AnnounceRepository, ...
   |
DataSource (Supabase)   PostDataSource, CommentDataSource, AnnounceDataSource
   |  supabaseClient.functions.invoke("service-...")   -> Edge Functions
Backend Supabase        (no incluido en el repo)
```

- **Inyección**: Hilt. `RepositoryModule` enlaza interfaz → implementación; `SupabaseModule` crea el `SupabaseClient`; `AppModule` provee `DataStoreHelper`.
- **Estado**: cada ViewModel expone `StateFlow`; la UI usa `collectAsState()` y `remember { mutableStateOf }` para estados locales (diálogos, texto).
- **Errores**: los repositorios devuelven `Result<T>`; los ViewModel solo hacen `Log.d` en fallo (la UI no muestra errores).
- **Sesión/perfil**: `DataStoreHelper` guarda correo, nombre, apellido y rol. La comparación `response.email == dataStoreHelper.getEmail()` decide qué comentarios son «míos» (`CommentRepositoryImpl.kt`).
- **Navegación**: `MainAppNavigation` (login/perfil) y, tras autenticarse, `MainMenuScreen` con `NavigationBar` según rol.

### Código que existe pero no interviene en el flujo real

| Elemento | Evidencia |
|---|---|
| `AppNavigation` + `HomeScreen` | Nadie llama a `AppNavigation`; `MainActivity` usa `MainAppNavigation` |
| `ChatApiService`, `ChatMessage`, `ChatMessageFS` | Sin referencias fuera de su propio archivo. La «conversación grupal» real son los **comentarios** de un anuncio |
| `MiFirebaseService` + Room (`AppDatabase`, `NotificacionDao`) | Registrado en el manifiesto y guarda notificaciones, pero `NotificacionesViewModel` no se usa en ninguna pantalla |
| `AppEvent.NavigateToCompleteProfile` | Emitido por `PostRepositoryImpl`, `CourseRepositoryImpl`, `AuthRepositoryImpl`, pero solo lo escucha `AppNavigation` (código no usado) |

---

## 4. Hallazgos al usar la app (insumo para la Actividad 2)

Ordenados por impacto. «Verificado» = observado en el emulador; «Código» = solo leído en el código.

| # | Hallazgo | Evidencia | Estado |
|---|---|---|---|
| 1 | **Tras publicar un anuncio, este no aparece** en la lista (ni al cambiar de pestaña y volver). `sendPost` solo cambia `_postState`, y `PostScreen` nunca observa `postState` ni vuelve a llamar `getPost()` | `PostViewModel.kt:73-94`; capturas 05→06→08 | Verificado |
| 2 | **Un estudiante puede crear anuncios**: el botón «+» se muestra a cualquier rol y `PostScreen` no comprueba el rol | `MainAppNavigation.kt:103-106`; captura 19 | Verificado |
| 3 | **Nombre fijo «Ernesto Suarez»** en Contactos del docente, en vez del usuario logueado | `TeacherContactScreen.kt:102`; capturas 07, 09, 10 | Verificado |
| 4 | **Colores de los avatares cambian en cada recomposición** (`Random.nextFloat()`), incluso para el mismo autor | `UserInitialCircle.kt:23-27`; comparar capturas 02, 06, 08 | Verificado |
| 5 | **Textos cortados por alto fijo**: la tarjeta de curso oculta el docente y el correo; la de anuncio tiene `height(220.dp)` fijo | capturas 14 y 17; `PostScreen.kt:165` | Verificado (cursos) / Código (anuncios) |
| 6 | **Sin errores visibles**: fallos de red, lista vacía («No posts found», «No comments found») solo van a `Log`; la UI queda vacía o sin cambios | `PostViewModel.kt:54-70`, `PostCommentViewModel.kt`, `PostRepositoryImpl.kt:38`, `CommentRepositoryImpl.kt:48` | Código |
| 7 | **Pestaña Contactos del estudiante vacía** | `StudentContactScreen.kt`; captura 20 | Verificado |
| 8 | **Ortografía/UX**: «1 Comentarios» (sin singular); contador dice «Caracteres» pero la constante se llama `maxWords`; fecha de comentarios nuevos = «Ahora» fija | capturas 02, 03, 13; `AddPostDialog.kt:66`, `PostCommentViewModel.kt:88` | Verificado |
| 9 | **Comentario propio solo local**: se agrega a la lista con id 0 y autor «Tú», sin recargar desde el servidor, así que puede diferir de lo que verán los demás | `PostCommentViewModel.kt:80-93` | Código |
| 10 | **Todos los autores en rojo**, sin distinguir al docente de un estudiante en los comentarios | `PostCommentScreen.kt:167`; captura 12 | Verificado |
| 11 | **`MainAppNavigation()` se invoca dos veces** en `MainActivity` (una fuera y otra dentro del `Scaffold`) | `MainActivity.kt:44` y `:51` | Código |
| 12 | **Credenciales y `serverClientId` incrustados en el código** (placeholders, pero el patrón es inseguro) | `SupabaseModule.kt`, `LoginViewModel.kt`, `MainActivity.kt` | Código |

### Candidatos más sólidos para «funcionalidades a mejorar» (Actividad 2)

- **#1 Recarga tras publicar / estado de envío** — problema claro, visible y demostrable; recursos: `StateFlow` + `SharedFlow` de eventos, `LaunchedEffect`, `Snackbar`, indicador de progreso.
- **#2 Permisos por rol** — la UI debe ocultar/bloquear crear anuncios al estudiante (la regla real debería reforzarse también en el backend).
- **#6 Estados de carga/vacío/error** — `ResourceState` ya existe en `common/ResourceState.kt` pero los ViewModels de este módulo no lo usan.

---

## 5. Mejora propuesta — P2 (Actividad 2, formato de entrega)

**Módulo**: Posts/Comentarios. **Funcionalidad**: publicar un anuncio (`AddPostDialog` → `PostViewModel.sendPost`).

**Problema o limitación identificada**
Tras publicar un anuncio, `sendPost()` guarda el `PostState` pero nunca vuelve a pedir la lista de posts (`PostViewModel.kt:73-94`, ver diagramas §2.4.1). El docente no ve su propio anuncio hasta salir de la pestaña y volver a entrar (o reabrir la app), y no recibe ningún aviso de éxito o error — el diálogo simplemente se cierra.

**Comportamiento que debería modificarse**
Al confirmar la publicación: (1) refrescar la lista de anuncios automáticamente, sin acción del usuario; (2) mostrar una confirmación visible («Anuncio publicado») o un error claro si falla.

**Recursos de Android/Jetpack Compose necesarios**
- `StateFlow` (`postState`) ya existente, ahora sí observado desde la UI.
- `LaunchedEffect` + `collect` en `PostScreen` para reaccionar a cambios de estado sin bloquear la composición.
- `SnackbarHostState.showSnackbar()` (Material 3), que la pantalla ya recibe como parámetro pero no usaba para este caso.

**Justificación**
Son componentes que el proyecto ya usa en otras pantallas (mismo patrón `StateFlow`+`collectAsState`), así que no se introduce una dependencia nueva ni se cambia la arquitectura: solo se cierra un flujo que quedó a medias.

**Integración con la arquitectura existente**
No se toca la capa de datos (`Repository`/`DataSource`) ni el contrato de red. El cambio vive entero en `ViewModel` (llamar `getPost()` tras un envío exitoso) y en `UI` (observar `postState` y limpiarlo con `resetPostState()` tras mostrarlo), respetando la separación de responsabilidades ya usada en el resto del módulo.

**Estado**: implementado en el código de esta rama (`demo/local-run`) y verificado en el emulador — `PostViewModel.kt` (líneas 87-99) y `PostScreen.kt` (bloque `LaunchedEffect` tras el de `username`). No se subió a `main`.

![Tras el fix: el anuncio nuevo aparece primero en la lista, con Snackbar de confirmación](capturas/22_fix_lista_actualizada.png){width=6cm}

---

## 6. Alcance y limitaciones de esta verificación

- Se ejecutó **solo con datos falsos en memoria**. No se probó el backend real ni las reglas del servidor (p. ej. que un anuncio privado solo lo vea su destinatario: en la demo el estudiante ve todos los anuncios).
- **No se verificaron**: Google Sign-In real, notificaciones push (FCM), persistencia con Room, ni la pantalla `ProfileScreen` (no se alcanza desde el modo demo).
- La hallazgo #1 se comprobó también contra el fake, que sí guarda el anuncio; por tanto el fallo está en el ViewModel/UI y no en el dato. Con el backend real la causa es la misma (no se recarga), aunque conviene confirmarlo si el equipo consigue las credenciales.
- Las capturas 02–20 provienen del modo demo; el texto de anuncios, nombres y correos son inventados.
