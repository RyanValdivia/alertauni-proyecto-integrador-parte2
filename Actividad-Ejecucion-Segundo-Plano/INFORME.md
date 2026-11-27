# Actividad: Ejecución en segundo plano — AlertaUNI (Grupo A7)

Proyecto: AlertaUNI · Kotlin, Jetpack Compose, Hilt, Room, Supabase y Firebase Cloud Messaging (FCM).

**Objetivo:** analizar las funcionalidades del aplicativo, identificar qué operaciones deben ejecutarse en segundo plano y elegir el mecanismo de Android más apropiado para cada una.

Las imágenes están en la carpeta `evidencias/` y se enlazan con rutas relativas.

---

## 1. Integración de los repositorios

Se unió el trabajo del Examen 1 (funcionalidades extra) con el del Examen 2 (mejoras de UI) en `alertauni-proyecto-integrador-parte2`.

| Origen | Aportó |
|---|---|
| `Project-Group-A7`, rama `project` (Examen 1) | Autenticación y sesión segura, notificaciones push con FCM, centro de notificaciones (Room + Supabase), escáner QR con CameraX/ZXing, posts y comentarios con backend real. |
| `alertauni-proyecto-integrador-parte2` (Examen 2) | Muro con búsqueda y filtros, formulario único, borradores con Room, 43 anuncios de ejemplo, informe y capturas de UI. |

### Conflictos resueltos
- `AppDatabase.kt`: Room con `NotificacionEntity` y `DraftEntity`, versión 5.
- `MiFirebaseService.kt`: se conservó la versión del Examen 1 (guarda título y `remoteId`, usa `AppDatabase.getInstance()`).
- `PostScreen.kt` / `PostViewModel.kt`: se conservó el mensaje de "Anuncio publicado" y el refresco de la lista (Examen 1) junto con la prioridad del formulario nuevo (Examen 2).
- `.gitignore`: se combinaron las entradas.

### Correcciones detectadas al ejecutar la app
1. `AppDatabase.kt` tenía una línea duplicada que impedía compilar.
2. La fusión había cambiado los repositorios del modo demo al backend real de Supabase, sin credenciales en el repo. Los 43 anuncios de ejemplo no se habrían visto. Se restauró el modo demo. Para usar el backend real hay que volver a enlazar las clases `*RepositoryImpl` en `RepositoryModule.kt`.

Resultado: la app fusionada compila y corre (UI del Examen 2 con la barra de **Alertas** del Examen 1).

![Pantalla principal de la app fusionada](evidencias/02_home.png)

---

## 2. Parte 1. Identificación de operaciones

Se identificaron cinco operaciones. Todas se apoyan en código existente.

### Op. 1. Recepción de notificaciones push y almacenamiento local
- **Tarea:** recibir el mensaje FCM, mostrar la notificación del sistema y guardarla en Room (`MiFirebaseService.onMessageReceived`).
- **Cuándo:** cuando el servidor (Edge Function de Supabase) envía un anuncio, comentario o aviso de curso, sin importar el estado de la app.
- **Por qué en segundo plano:** el usuario debe enterarse aunque no use la app, y parsear JSON y escribir en Room no puede bloquear el hilo principal.

### Op. 2. Sincronización del centro de notificaciones
- **Tarea:** descargar la lista remota (`NotificationRepositoryImpl.refresh`), hacer upsert en Room y propagar los cambios de leída o borrada al backend.
- **Cuándo:** al abrir el centro de notificaciones, al volver a primer plano y de forma periódica.
- **Por qué:** es una llamada de red. En segundo plano la UI se mantiene fluida y Room sirve de caché.

### Op. 3. Publicación de anuncios y comentarios con reintento
- **Tarea:** enviar el anuncio, comentario o borrador al backend. Hoy `PostViewModel.sendPost` lo hace con `viewModelScope` y, si falla, queda como "No se pudo publicar".
- **Cuándo:** al pulsar Publicar.
- **Por qué:** si el usuario sale o pierde conexión, el contenido no debe perderse. Los borradores en Room pueden servir de cola de salida.

### Op. 4. Registro y renovación del token FCM
- **Tarea:** obtener el token (`onNewToken`), guardarlo en DataStore y registrarlo en el backend (`AuthRepository.updateFcmToken`).
- **Cuándo:** al iniciar sesión y cada vez que Firebase renueva el token, lo que puede ocurrir con la app cerrada.
- **Por qué:** sin token registrado no llegan notificaciones. Es una tarea corta y diferible, pero no puede perderse.

### Op. 5. Búsqueda de curso por código o QR e inscripción
- **Tarea:** buscar un curso por su código, escrito a mano o leído con el escáner QR (la cámara solo entrega ese código; no hay TOTP en AlertaUNI), y luego inscribirse (`CourseViewModel.findCourse` y `courseEnroll`).
- **Cuándo:** cuando el estudiante pulsa buscar en "Agregar curso" o escanea un QR, y luego al pulsar Registrarme.
- **Por qué:** son llamadas de red que no deben congelar la cámara ni la pantalla. Hay una persona esperando el resultado en pantalla, así que la respuesta debe ser inmediata.

---

## 3. Parte 2. Análisis del comportamiento

| Operación | ¿Mientras se usa la app? | ¿Si cambia de pantalla o sale? | ¿Si cierra la app? | ¿Garantizar sin Internet? | ¿Inmediata o puede esperar? |
|---|---|---|---|---|---|
| 1. Push FCM | Sí | Sí | Sí | Sí: FCM la entrega al reconectar | Inmediata |
| 2. Sync notificaciones | Sí, al estar en la pantalla | Debe terminar la sincronización en curso | No es obligatorio, pero conviene periódicamente | Sí, reintentar al volver la red | Puede esperar unos minutos |
| 3. Publicar con reintento | Sí | Sí, no se cancela al navegar | Sí, un envío ya confirmado debe completarse | Sí, para no perder contenido | Inmediata con red; si no, diferida |
| 4. Token FCM | Sí, tras el login | Sí | Sí (lo dispara el sistema) | Sí | Puede esperar hasta tener red |
| 5. Catálogo / QR | Sí, solo con la pantalla visible | No: se cancela con la pantalla | No | No: sin red se muestra error y el usuario reintenta | Inmediata (hay un usuario esperando) |

### Justificación
- **Op. 1:** la entrega la hace Google Play Services y despierta `MiFirebaseService` con la app cerrada. El valor de la notificación está en su inmediatez.
- **Op. 2:** es un espejo del servidor, así que perder una ejecución no es grave; la siguiente la corrige.
- **Op. 3:** es la única operación que crea datos del usuario; perderla es inaceptable, por eso necesita garantía de ejecución con reintento.
- **Op. 4:** si falla el registro, el usuario deja de recibir avisos sin darse cuenta; debe reintentarse hasta lograrse.
- **Op. 5:** está ligada a la interacción en curso: hay un usuario esperando en pantalla, y si falla puede reintentar él mismo. Inscribirlo horas después, cuando ya no mira la app, no tendría sentido. (El TOTP con caducidad existe solo en el prototipo `project/`, no en AlertaUNI.)

---

## 4. Parte 3. Selección del mecanismo tecnológico

| Operación | Mecanismo | Estado |
|---|---|---|
| 1. Push FCM | `FirebaseMessagingService` + Coroutines (`Dispatchers.IO`) | Ya existía |
| 2. Sync notificaciones | WorkManager periódico (con red) + Coroutines al abrir la pantalla | **Implementado** |
| 3. Publicar con reintento | WorkManager (`OneTimeWorkRequest`, red, backoff) | **Implementado** |
| 4. Token FCM | WorkManager (`OneTimeWork`, con red, reintento) | **Implementado** |
| 5. Catálogo / QR | Kotlin Coroutines con `viewModelScope` | **Reforzado** |

### Kotlin Coroutines
- **Por qué:** trabajo corto, ligado a la pantalla, con cancelación automática al destruirse el ViewModel.
- **Comportamiento:** concurrencia ligera sin bloquear la UI, integrada con StateFlow y Room.
- **Limitaciones:** no sobrevive al cierre del proceso y no reintenta por sí sola. El `CoroutineScope(Dispatchers.IO)` suelto de `MiFirebaseService` no está ligado a ningún ciclo de vida: sirve porque el servicio vive pocos segundos, pero no es adecuado para tareas largas.

### WorkManager
- **Por qué:** es el mecanismo recomendado para trabajo diferible que debe garantizarse (Ops. 2, 3 y 4).
- **Comportamiento:** persiste las tareas, respeta restricciones (red, batería), reintenta con backoff exponencial y funciona aunque se cierre la app o se reinicie el dispositivo. Se integra con Hilt (`@HiltWorker`).
- **Limitaciones:** no es inmediato (el sistema decide cuándo corre, sobre todo con Doze); el mínimo periódico es de 15 minutos; las tareas deben ser idempotentes; un *force-stop* cancela las tareas hasta que se vuelva a abrir la app.

### Foreground Service (descartado)
- **Por qué se descartó:** sus usos son tareas largas y visibles (subidas grandes, audio, ubicación). Ninguna operación actual lo necesita.
- **Consideraciones:** exige notificación persistente y un tipo declarado en el manifiesto desde Android 14. Sería adecuado si en el futuro se suben imágenes o archivos grandes.

### Otros: Firebase Cloud Messaging
- **Por qué:** es la forma eficiente de recibir mensajes con la app cerrada, sin mantener un servicio propio ni sondear.
- **Limitaciones:** la entrega no está garantizada al 100 %; `onMessageReceived` dispone de pocos segundos; si el mensaje es solo de tipo `notification` y la app está en segundo plano, Android lo muestra sin ejecutar nuestro código. En Android 13 o superior requiere el permiso `POST_NOTIFICATIONS` (ya solicitado).

### ¿Por qué WorkManager y no las otras opciones?
| Mecanismo | Sobrevive al cierre | Reintenta solo | Espera la red | Costo para el usuario |
|---|---|---|---|---|
| Corrutinas | No | No | No | Ninguno |
| Foreground Service | Mientras muestre la notificación | No | No | Notificación fija y más batería |
| WorkManager | Sí | Sí | Sí | Ninguno |

`AlarmManager` sirve para horas exactas y no ofrece reintentos ni restricción de red. `JobScheduler` es lo que WorkManager usa por debajo, con una API más pobre.

---

## 5. Implementación (Op. 2, 3, 4 y 5)

### Qué se agregó
- **Dependencias:** `androidx.work:work-runtime-ktx:2.9.1`, `androidx.hilt:hilt-work:1.2.0` y su compilador `kapt`.
- **`work/SyncNotificationsWorker.kt` (Op. 2):** llama a `NotificationRepository.refresh()`. Si falla, reintenta con backoff y se rinde tras 3 intentos.
- **`work/RegisterFcmTokenWorker.kt` (Op. 4):** registra el token en el backend y reintenta hasta lograrlo. Antes lo hacía `LoginViewModel` en una corrutina que se perdía si fallaba la red.
- **`work/BackgroundWork.kt`:** programa el trabajo periódico (15 min, solo con red), una sincronización inmediata al iniciar y el registro único del token.
- **`AlertUniApp.kt` y `AndroidManifest.xml`:** WorkManager se inicializa con `HiltWorkerFactory` (`Configuration.Provider`) y se desactiva el inicializador por defecto.
- **`LoginViewModel.kt` y `MiFirebaseService.onNewToken`:** ahora delegan el registro del token en el Worker.
- **`work/PublishPostWorker.kt` (Op. 3):** publica un anuncio con `PostRepository.sendPost`. El anuncio viaja en el `inputData`, que WorkManager guarda en disco. Si falla, reintenta con backoff hasta 5 veces. `PostViewModel.sendPost` ahora encola el trabajo, pone el estado `Queued` ("Anuncio en cola: se publicará cuando haya conexión"), observa el resultado con `getWorkInfoByIdFlow` y refresca el muro al terminar.
- **`CourseViewModel.findCourse` (Op. 5):** sigue con corrutinas (`viewModelScope`), ahora con la consulta explícita en `Dispatchers.IO`, cancelación de la búsqueda anterior (`findJob?.cancel()`) y trazas con el tag `BG-Coroutines`. En el demo, `FakeStudentRepository.findCourse` simula 800 ms de latencia de red.
- **`data/demo/DemoNotificationRepository.kt`:** en modo demo, `refresh()` inserta en Room un aviso "Sincronización en segundo plano" para que el trabajo del Worker sea visible. No simula una respuesta real del servidor.

### Fragmentos de código

**Worker de sincronización**

![SyncNotificationsWorker](evidencias/code_1_SyncNotificationsWorker.png)

**Worker de publicación (Op. 3)**

![PublishPostWorker](evidencias/code_5_PublishPostWorker.png)

**Encolado desde el ViewModel (Op. 3)**

![PostViewModel.sendPost](evidencias/code_6_PostViewModel_sendPost.png)

**Corrutinas en la búsqueda de cursos (Op. 5)**

![CourseViewModel.findCourse](evidencias/code_7_CourseViewModel_findCourse.png)

**Worker de registro del token FCM**

![RegisterFcmTokenWorker](evidencias/code_2_RegisterFcmTokenWorker.png)

**Programación: restricciones, periodicidad y backoff**

![BackgroundWork](evidencias/code_3_BackgroundWork.png)

**Inicialización con Hilt**

![AlertUniApp](evidencias/code_4_AlertUniApp.png)

---

## 6. Ejecución y evidencias

Pruebas en el emulador Pixel_36, modo demo (sin backend).

### 6.1 Al abrir la app
`SyncNotificationsWorker` se ejecutó solo (log `Sync OK`) y aparecieron avisos en Alertas.

![Alertas con avisos creados por el Worker](evidencias/03_alertas_antes.png)

El aviso aparece duplicado a las 13:36:33 porque al arrancar se encolan a la vez el trabajo periódico y la sincronización inmediata.

### 6.2 Con la app cerrada
Se terminó el proceso con `adb shell am kill` (`pidof` no devolvía nada) y se forzó el job con `cmd jobscheduler run`. WorkManager reinició el proceso y ejecutó el Worker.

![Log del Worker con la app cerrada](evidencias/log_1_worker_app_cerrada.png)

El aviso de las 13:38:01 se creó en ese momento.

![Alertas después de ejecutar el Worker con la app cerrada](evidencias/04_alertas_despues_app_cerrada.png)

### 6.3 Registro del token FCM (Op. 4)
`RegisterFcmTokenWorker` se ejecutó al entrar en modo demo.

**Prueba sin Internet.** Se activó el modo avión, se abrió la app y se entró como Estudiante. El Worker quedó encolado y no se ejecutó (el log no mostró nada durante 10 s), porque le falta la restricción de red. Al desactivar el modo avión, WorkManager lo ejecutó de inmediato. Esto es lo que antes no pasaba: la corrutina original no esperaba la red ni reintentaba.

La captura muestra la app con sesión iniciada y el icono de avión en la barra de estado, sin que el Worker haya corrido todavía.

![App sin red: sesión iniciada y Worker en espera](evidencias/05_token_sin_red.png)

![Log: el Worker espera la red y se ejecuta al volver](evidencias/log_2_token_espera_red.png)

> **Atención:** en el emulador Firebase rechazó obtener un token nuevo (`Please set a valid API key`), porque `google-services.json` es de demostración. El Worker usó el token que ya estaba en DataStore y el registro lo respondió `FakeAuthRepository`. Esto demuestra la programación y ejecución del Worker, no un registro real en Supabase.

### 6.4 Publicación en cola (Op. 3)
1. Con el modo avión activado, el docente publica un anuncio. La app responde de inmediato "Anuncio en cola: se publicará cuando haya conexión". El muro sigue en 43 anuncios y el log no muestra actividad: el Worker espera la red.
2. Se cierra el proceso de la app (`am kill`). Al restaurar la red, WorkManager reinicia el proceso y publica el anuncio (`id=1000`).
3. Al abrir la app, el muro muestra 44 anuncios, con el nuevo arriba.

![Formulario de nuevo anuncio](evidencias/06_op3_formulario.png)

![Sin red: anuncio en cola](evidencias/07_op3_en_cola_sin_red.png)

![Log: el anuncio se publica al volver la red, con la app cerrada](evidencias/log_3_publicacion_en_cola.png)

![Muro con 44 anuncios y el nuevo arriba](evidencias/08_op3_publicado_con_app_cerrada.png)

> **Límites de esta prueba.** En el demo los anuncios viven en memoria del proceso. Funciona porque el Worker reinició el mismo proceso que luego usa la app, pero un reinicio del dispositivo no conservaría los anuncios demo. Con el backend real el anuncio queda guardado en el servidor. Además, si el servidor crea el anuncio pero la respuesta se pierde, el reintento podría duplicarlo; haría falta un identificador de idempotencia en el backend.
>
> **Alcance.** Solo se cambió la publicación de anuncios públicos (`PostViewModel.sendPost`). Los mensajes privados y los comentarios siguen enviándose directamente.

### 6.5 Corrutinas en Cursos y QR (Op. 5)
Como estudiante, en Cursos se pulsa "+", se escribe `ABC123` y se busca. El log muestra que la corrutina nace en el hilo principal, la consulta pasa a un hilo de IO y el resultado vuelve a la UI sin congelarla.

![Pantalla Cursos](evidencias/09_op5_cursos.png)

![Curso encontrado](evidencias/10_op5_curso_encontrado.png)

![Log de corrutinas](evidencias/log_4_corrutinas.png)

> **Lo que no pude demostrar:** la cancelación de la búsqueda anterior. El diálogo vacía el campo tras cada búsqueda, así que no se pueden lanzar dos búsquedas seguidas desde la UI. El código existe (`findJob?.cancel()`), pero no vi el mensaje `CANCELADO` en el log. Sería visible con el escáner QR leyendo códigos en ráfaga, que el emulador no puede hacer. Tampoco se probó la cancelación por destruir el ViewModel.

### 6.6 Pantalla de login (modo demo)

![Login en modo demo](evidencias/01_login.png)

---

## 7. Limitaciones y pendientes
- **Op. 1 no se probó de punta a punta:** el emulador no recibe push reales con la configuración de demostración de Firebase.
- **Op. 1, guardado en Room:** `saveNotificationToDatabase` usa un `CoroutineScope` suelto. Si el sistema mata el servicio justo después de recibir el mensaje, la notificación podría no guardarse. Mejora natural: un Worker de "guardar notificación".
- **Force-stop:** cancela los jobs de WorkManager hasta que el usuario vuelve a abrir la app.
- **Backend real:** para usarlo hay que volver a enlazar los `*RepositoryImpl` en `RepositoryModule.kt` y poner las credenciales en `local.properties`.
