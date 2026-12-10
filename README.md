# AlertaUNI — Proyecto Integrador (Parte 3)

Aplicación móvil Android desarrollada en **Kotlin** y **Jetpack Compose** bajo la arquitectura **MVVM** con inyección de dependencias mediante **Hilt**, orientada a la gestión y comunicación académica entre docentes y estudiantes mediante anuncios, comentarios en tiempo real, almacenamiento local y notificaciones push.

---

## 1. Requisitos e Instalación

### Requisitos previos
- **Android Studio** (Ladybug o superior recomendado).
- **JDK 17** configurado en el entorno de compilación.
- **Android SDK** con `local.properties` apuntando a la ruta local del SDK (`sdk.dir=...`).
- Archivo de configuración de Firebase (`google-services.json`) en `AlertaUNI/app/` para el funcionamiento de Firebase Cloud Messaging (FCM).

### Pasos de instalación y ejecución
1. Clonar el repositorio y abrir la carpeta `AlertaUNI` en Android Studio (o ejecutar desde la terminal).
2. Verificar que exista el archivo `AlertaUNI/local.properties` con la ruta del SDK de Android.
3. Compilar el APK de depuración desde la raíz del módulo Android:
   ```bash
   cd AlertaUNI
   gradlew.bat :app:assembleDebug
   ```
4. Instalar en un emulador o dispositivo físico con Android:
   ```bash
   gradlew.bat :app:installDebug
   ```

---

## 2. Cuentas de Prueba

Para validar las funcionalidades de ambos roles, la aplicación contempla las siguientes cuentas de prueba:

| Rol | Correo electrónico |
|---|---|
| **Docente** | `esuarezlo@unsa.edu.pe` |
| **Estudiante** | `esuarezlo@gmail.com` |

---

## 3. Funcionalidades Implementadas

### 3.1. Interfaz del Docente
- **Creación de anuncios públicos y privados:** Formulario unificado con selección de audiencia (curso completo o estudiante específico), título, contenido y prioridad.
- **Muro de anuncios:** Visualización ordenada cronológicamente (los más recientes primero), búsqueda por texto y filtros por curso y visibilidad.
- **Borradores locales:** Guardado automático en base de datos local (Room) de anuncios no enviados, permitiendo recuperarlos al reabrir la aplicación sin publicarlos automáticamente.
- **Envío sin conexión (Offline):** Al presionar Enviar sin conexión a Internet, el anuncio se almacena como pendiente de envío y se reintenta automáticamente mediante `WorkManager` al restablecerse la conectividad, evitando duplicados.
- **Consulta y publicación de comentarios:** Acceso a los comentarios de cada anuncio, con validación de contenido y visualización de estado de carga.

### 3.2. Interfaz del Estudiante
- **Muro de anuncios:** Visualización de anuncios públicos y privados autorizados para el estudiante, con actualización automática al recibir nuevos anuncios.
- **Consulta y publicación de comentarios:** Visualización y envío de comentarios en los anuncios a los que tiene acceso.
- **Cursos registrados:** Visualización de la lista de cursos en los que el estudiante se encuentra matriculado.

### 3.3. Actualización en Tiempo Real y Descarga bajo Demanda
- **Comentarios en tiempo real:** Los comentarios se muestran en orden cronológico (los nuevos en la parte inferior, siguiendo el patrón de mensajería). Cuando llegan nuevos comentarios mientras la pantalla está abierta, se incorporan incrementalmente sin recargar toda la lista.
- **Liberación de recursos:** Al abandonar la interfaz de comentarios (`PostCommentScreen`), se cancelan las suscripciones y corrutinas activas mediante `DisposableEffect` y `onCleared()` en `PostCommentViewModel`.
- **Descarga bajo demanda:** Los anuncios del usuario se descargan tras iniciar sesión, y los comentarios de un anuncio se descargan únicamente al ingresar a su pantalla correspondiente.

### 3.4. Notificaciones Push (FCM)
- Recepción de notificaciones mediante **Firebase Cloud Messaging (FCM)** cuando se publica un nuevo anuncio correspondiente al usuario, incluso con la aplicación cerrada.
- La notificación incluye título y un resumen breve del contenido (sin adjuntos ni cuerpo completo) y permite navegar directamente al anuncio al seleccionarla.

---

## 4. Arquitectura y Buenas Prácticas

La aplicación sigue una arquitectura limpia basada en **MVVM**:

- **Capa de UI (Jetpack Compose + Material 3):** Separación entre pantallas con estado conectadas al `ViewModel` y composables *stateless* para el renderizado.
- **ViewModel y Gestión de Estado:** Uso de `StateFlow` y `MutableStateFlow` para exponer estados observables de forma segura a la interfaz.
- **Side Effects:** Uso justificado de `LaunchedEffect` (recolección de eventos y sincronización inicial) y `DisposableEffect` (registro y liberación de recursos al entrar y salir de la pantalla de comentarios).
- **Coroutines y Dispatchers:** Ejecución de operaciones de red y base de datos fuera del hilo principal utilizando `viewModelScope` y `Dispatchers.IO`.
- **Tareas en Segundo Plano:** Uso de `WorkManager` (`SendPendingPostWorker`) para garantizar el envío persistente de anuncios pendientes cuando se recupera la conexión a Internet.
- **Almacenamiento Local:** Persistencia con **Room** para borradores y anuncios pendientes de envío, diferenciando explícitamente ambos estados.

---

## 5. Estructura Principal del Proyecto

```text
AlertaUNI/
└── app/src/main/java/com/erns/alertauni/
    ├── data/
    │   ├── local/         # Entidades y DAOs de Room (borradores, pendientes)
    │   ├── model/         # Modelos de dominio, DTOs y peticiones/respuestas
    │   ├── remote/        # Fuentes de datos remotas
    │   └── repository/    # Repositorios (anuncios, comentarios, cursos, etc.)
    ├── navigation/        # Grafo de navegación (AppNavigation, MainAppNavigation)
    ├── screen/            # Pantallas Compose y ViewModels (post, contact, etc.)
    ├── services/          # Servicios de notificaciones (FCM)
    └── work/              # Workers de WorkManager para envío offline
```
