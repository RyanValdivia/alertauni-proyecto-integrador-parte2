# 1.1 · P1Auth — Autenticación, Sesión y Seguridad

> Análisis del bloque de autenticación de **AlertaUNI** (`com.erns.alertauni`):
> inicio de sesión con Google, verificación de perfil, selección de rol, persistencia
> local y cifrado. Se documenta el comportamiento **realmente implementado**.

---

## 1.1.1 · Qué permite hacer al usuario

La app **no tiene registro propio**: el alta ocurre en tres pasos manuales.

| Paso | Acción | Resultado |
|---|---|---|
| 1 | Pulsar **"Autenticación con Google"** | `CredentialManager` obtiene un `idToken`, que se canjea por sesión en **Supabase (GoTrue)**. Esto crea la cuenta en el proveedor, **no** en la base de datos de la app. |
| 2 | *(solo la 1ª vez)* Elegir **Docente** o **Estudiante** en `ProfileScreen` | Se envía el perfil a una **Edge Function** (`UPDATE_PROFILE`). Esto sí crea el registro del usuario. |
| 3 | — | Si el backend ya lo reconoce, se salta el paso 2. |

**El rol define la barra inferior** (`MainAppNavigation.kt:82-98`):

- **Docente** → Publicaciones · Contactos · Cursos. En Contactos lista alumnos por curso, envía **anuncio privado** e incluso abre el cliente de correo.
- **Estudiante** → Publicaciones · Contactos · Cursos, pero su pantalla de Contactos **está vacía** (`StudentContactScreen.kt`, 10 líneas sin UI).

**Lo que hoy no puede hacer:** la sesión **no se persiste**. Al reabrir la app debe autenticarse de nuevo, porque el checkbox *"Recordar cuenta"* no restaura nada (hallazgo **H-1**).

---

## 1.1.2 · Componentes involucrados

| Componente | Archivo | Función |
|---|---|---|
| Actividad | `MainActivity.kt` | Aplica el tema y monta `MainAppNavigation()`. `@AndroidEntryPoint`. |
| Navegación | `MainAppNavigation.kt` | `NavHost` con rutas `Login` y `Profile`; monta un **segundo** `NavHost` anidado si hay rol asignado. |
| UI | `LoginScreen.kt` · `ProfileScreen.kt` | `@Composable` sin lógica de negocio. |
| ViewModel | `LoginViewModel.kt` | `@HiltViewModel`. Dueño del estado y de la corrutina de login. |
| Identidad | `CredentialManager` + `GetGoogleIdOption` | API moderna de Google, sin el SDK heredado. |
| Inyección | `RepositoryModule.kt` | `@Binds @Singleton`: `AuthRepository` → `AuthRepositoryImpl`. |
| Persistencia | `DataStoreHelper.kt` | `@Singleton`, `Preferences DataStore` (`auth_prefs`). |
| Cifrado | `CryptoManager.kt` | AES-GCM con clave no exportable del AndroidKeyStore. |
| Backend | `AuthDataSource.kt` | Invoca Edge Functions (`CHECK_PROFILE`, `UPDATE_PROFILE`). |
| Eventos | `AppEventManager.kt` | `object` global con `MutableSharedFlow` para navegación desde la capa de datos. |

**Dato clave sobre la capa de red:** las peticiones **no pasan por Retrofit** pese a estar
declarado en `build.gradle.kts`. `NetworkModule.kt` está **completamente comentado** y
`AuthInterceptor.kt` no tiene ninguna referencia en el proyecto. El único transporte
real son las **Supabase Edge Functions**, que ya adjuntan el `Authorization: Bearer`
automáticamente. `AuthInterceptor` es código muerto (y usa `runBlocking` dentro de
`intercept()`, patrón que bloquearía el hilo de OkHttp).

---

## 1.1.3 · Estado y eventos

`LoginViewModel` modela el login como una **máquina de estados** (`sealed class
AuthState`) expuesta como `StateFlow<AuthState>`:

| Desde | Disparador | Hacia |
|---|---|---|
| `Loading` *(inicial)* | login OK + `checkProfile` OK | `Authenticated` |
| `Loading` | login OK + `checkProfile` **falla** | `IncompleteProfile` |
| `Loading` | login falla / `NoCredentialException` | `Unauthenticated` |
| — | `updateUserProfile` OK / falla | `CompleteProfile` / `IncompleteProfile` |

> ⚠️ El `catch (GetCredentialException)` (`LoginViewModel.kt:122`) solo hace
> `printStackTrace()` **sin reasignar el estado**: cualquier otro error de credenciales
> deja al usuario **atrapado en `Loading` para siempre** (hallazgo **H-4**).

**Patrón de comunicación:** la UI solo emite *callbacks* hacia el ViewModel; el estado
baja como `StateFlow` y se traduce en navegación dentro de un `LaunchedEffect`
(`LoginScreen.kt:51-62`, `ProfileScreen.kt:62-66`). Es un flujo **unidireccional** y en
general está bien aplicado.

**Detalle arquitectónico relevante:** `LoginScreen` y `ProfileScreen` usan **la misma
clase** `LoginViewModel` pero son **instancias distintas**, porque `hiltViewModel()`
resuelve contra el `NavBackStackEntry` actual. El estado **no se comparte entre
pantallas**: el paso de datos de `Login` a `Profile` ocurre *solo* por DataStore
(`getUserInfo()`) y por el callback de navegación.

---

## 1.1.4 · Distribución de responsabilidades

```mermaid
flowchart TB
    subgraph UI["Interfaz · Jetpack Compose"]
        U1["LoginScreen / ProfileScreen<br/>@Composable · sin lógica"]:::ui
    end
    subgraph VM["Presentación"]
        V1["LoginViewModel<br/>@HiltViewModel · dueño del StateFlow"]:::logic
    end
    subgraph D["Dominio / Datos"]
        D1["AuthRepository<br/>interfaz"]:::data
        D2["AuthRepositoryImpl<br/>Result&lt;T&gt; · errores sellados"]:::data
        D3["DataStoreHelper<br/>auth_prefs"]:::data
        D4["SessionRepository<br/>session_prefs · token cifrado"]:::data
        D5["CryptoManager<br/>AES-GCM + AndroidKeyStore"]:::data
    end
    subgraph E["Servicios externos"]
        X1["Supabase Auth<br/>(GoTrue)"]:::ext
        X2["Edge Functions"]:::ext
        X3["Google Identity"]:::ext
    end

    U1 -->|"callbacks"| V1
    V1 -->|"StateFlow"| U1
    V1 --> D1
    V1 --> D3
    D1 -.->|implementa| D2
    D2 --> X1
    D2 --> X2
    V1 -.->|crea en runtime| X3
    D3 -.->|"|capa muerta"| D4
    D4 --> D5

    classDef ui fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A
    classDef logic fill:#EDE9FE,stroke:#7C3AED,color:#4C1D95
    classDef data fill:#CFFAFE,stroke:#0891B2,color:#164E63
    classDef ext fill:#E2E8F0,stroke:#64748B,color:#1E293B
```

**Lo que está bien resuelto:** la UI no decide nada · el ViewModel no conoce la red
habla con una interfaz, lo que permite mockearla · los repositorios devuelven
`Result<T>` y nunca importan Compose · toda la persistencia va en `viewModelScope`.

**Dos desviaciones respecto a ese patrón:**

1. `LoginScreen.kt:53-57` **se salta la capa de presentación**: instancia
   `DataStoreHelper(context)` a mano dentro del `@Composable` y lee el rol del disco, en
   vez de pedirlo al ViewModel. Duplica el singleton de Hilt y rompe la
   unidireccionalidad.
2. Existen **dos DataStore paralelos** para el mismo usuario: `DataStoreHelper`
   (`auth_prefs`, en uso) y `SessionRepository` (`session_prefs`, **muerto**) — con
   conflicto de tipos, pues `USER_TYPE` es `string` en uno e `int` en el otro.

---

## 1.1.5 · Flujo del login

```mermaid
flowchart TD
    A["LoginScreen<br/>botón Google + Recordar cuenta"]:::ui
    B["LoginViewModel<br/>startSessionWithGoogle()"]:::logic
    C["CredentialManager<br/>pide el idToken"]:::ext
    D["signInSupaWithGoogle()"]:::logic
    E{"¿Supabase acepta<br/>el token?"}:::dec
    U["Unauthenticated"]:::err
    F["checkProfile()<br/>guarda email · nombres · tipo"]:::data
    G{"¿Tiene perfil?"}:::dec
    J["onLoginSuccess(userType)"]:::ok
    K["onIncompleteProfile()"]:::warn
    H["ProfileScreen<br/>elige rol"]:::ui
    I["MainMenuScreen<br/>menú según el rol"]:::ui

    A --> B --> C --> D --> E
    E -->|"no"| U
    E -->|"sí"| F --> G
    G -->|"sí"| J --> I
    G -->|"no"| K --> H -->|"perfil creado"| I

    classDef ui fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A
    classDef logic fill:#EDE9FE,stroke:#7C3AED,color:#4C1D95
    classDef data fill:#CFFAFE,stroke:#0891B2,color:#164E63
    classDef ext fill:#E2E8F0,stroke:#64748B,color:#1E293B
    classDef dec fill:#FEF3C7,stroke:#D97706,color:#78350F
    classDef ok fill:#DCFCE7,stroke:#16A34A,color:#14532D
    classDef warn fill:#FFEDD5,stroke:#EA580C,color:#7C2D12
    classDef err fill:#FEE2E2,stroke:#DC2626,color:#7F1D1D
```

**Dos salidas válidas:** si el backend ya conoce al usuario va directo al menú; si no,
pasa por `ProfileScreen` para elegir rol y **también** termina en el menú.

> Nótese que `AuthRepositoryImpl.checkProfile()` **también** emite el evento global
> `NavigateToCompleteProfile` (línea 46), *incluido durante el login*. Ese evento se
> pierde igual (ver 1.1.7), pero el usuario **no lo percibe** porque `LoginScreen` cubre
> el mismo caso con el callback `onIncompleteProfile`. Existen dos mecanismos
> redundantes y solo uno funciona: el fallo solo aflora desde cursos y publicaciones.

---

## 1.1.6 · Seguridad

**La sesión cifrada existe pero está desconectada.** `CryptoManager` cifra con
**AES-256-GCM** usando clave no exportable del AndroidKeyStore, y `SessionRepository`
expone `saveSession()` (cifra antes de escribir) y `tokenFlow` (descifra al vuelo). Pero
`saveSession()`, `tokenFlow`, `closeSession()` y `DataStoreHelper.saveSessionToken()`
**no los invoca nadie**; `SessionRepository` solo aparece **comentado** en
`PostCommentViewModel.kt:22`.

> **Conclusión:** el token **no se persiste de ninguna forma** — ni cifrado ni en
> claro. Solo sobrevive la sesión en memoria del SDK de Supabase.

| ID | Sev. | Hallazgo | Ubicación |
|---|---|---|---|
| **H-1** | 🔴 | **"Recordar cuenta" es decorativo:** `checkSession2()` que lee `REMEMBER_ME` es `private` y **nunca se invoca** | `LoginViewModel.kt:153` |
| **H-2** | 🔴 | **Fuga de credencial:** el `idToken` se escribe en logcat **en claro** con `Log.d` | `LoginViewModel.kt:92-95` |
| **H-3** | 🔴 | **`serverClientId` de OAuth es un placeholder** (`12345678-abc...`): la verificación del token contra Google **falla siempre** | `LoginViewModel.kt:68` |
| **H-4** | 🔴 | **Estado bloqueado:** `catch (GetCredentialException)` no reasigna `_authState` → el usuario queda en `Loading` para siempre | `LoginViewModel.kt:122-124` |
| **H-5** | 🟠 | La clave AES usa `setUserAuthenticationRequired(false)`: el token puede descifrarse **con el dispositivo bloqueado**, sin PIN ni biometría | `CryptoManager.kt:32` |
| **H-6** | 🟠 | `init { clearUserType() }` **borra el rol en cada arranque** del ViewModel (rotación o recreación del back stack) | `LoginViewModel.kt:55-59` |
| **H-7** | 🟠 | URL y `anon key` de Supabase hardcodeadas en claro y sin externalizar a `local.properties` | `SupabaseModule.kt:22-23` |
| **H-8** | 🟡 | `updateFCMToken()` construye el payload y **lo descarta**: nunca se envía al backend, por lo que las push no pueden dirigirse a un usuario | `LoginViewModel.kt:168-177` |

---

## 1.1.7 · Problema conocido: el evento de navegación se pierde

`AppEvent.NavigateToCompleteProfile` lo emiten `AuthRepositoryImpl`, `CourseRepositoryImpl`
y `PostRepositoryImpl`, pero **nunca llega a nadie**.

```mermaid
flowchart TD
    A["Cursos · Publicaciones · Perfil"]:::ui
    C{"Respuesta del backend"}:::dec
    D["Los datos cargan bien"]:::ok
    E["PROFILE_NOT_FOUND"]:::err
    F["AppEventManager.emit()"]:::logic
    G["MutableSharedFlow<br/>sin replay"]:::data
    H["✗ Evento descartado<br/>nadie lo recibe"]:::err
    I["AppNavigation<br/>único collect"]:::logic
    J["✗ Nunca se compone<br/>MainActivity usa MainAppNavigation"]:::err
    K["El usuario NO completa<br/>su perfil"]:::err

    A --> C
    C -->|"200 OK"| D
    C -->|"PROFILE_NOT_FOUND"| E --> F --> G
    G -->|"sin colector"| H --> K
    G -.->|"único colector"| I --> J --> K

    classDef ui fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A
    classDef dec fill:#FEF3C7,stroke:#D97706,color:#78350F
    classDef ok fill:#DCFCE7,stroke:#16A34A,color:#14532D
    classDef logic fill:#EDE9FE,stroke:#7C3AED,color:#4C1D95
    classDef data fill:#CFFAFE,stroke:#0891B2,color:#164E63
    classDef err fill:#FEE2E2,stroke:#DC2626,color:#7F1D1D
```

**Los tres puntos que rompen el flujo:**

1. **`AppNavigation.kt` nunca se ejecuta.** `MainActivity.kt:44` y `:51` llaman solo a
   `MainAppNavigation()`, así que el `collect` de `AppNavigation` nunca se registra:
   **no hay ningún colector** en la app.
2. **El `SharedFlow` no tiene `replay`** (`AppEventManager.kt:7`). Sin `replay` no
   almacena nada: si no hay colector activo, `emit()` **descarta** el evento en silencio.
3. **El login enmascara el fallo** con su callback alternativo (ver 1.1.5).

**Efecto para el usuario:** con un perfil incompleto, la lista de cursos o de
publicaciones **aparece vacía**, sin error visible ni redirección.

⚠️ **Requisito previo:** `MainActivity` llama a `MainAppNavigation()` **dos veces**
(líneas 44 y 51), lo que ya genera dos NavHosts superpuestos. Debe corregirse *antes* de
añadir el `collect` o el evento se manejará dos veces.

### Solución

```mermaid
flowchart TD
    C{"Respuesta del backend"}:::dec
    E["PROFILE_NOT_FOUND"]:::err
    F["AppEventManager.emit()"]:::logic
    G["MutableSharedFlow<br/>replay = 1"]:::data
    H["El evento queda guardado<br/>sin colector"]:::ok
    I["MainAppNavigation<br/>LaunchedEffect + collect"]:::logic
    J["userTypeSelected = ''<br/>oculta el menú"]:::ui
    K["navigate(Profile)<br/>popUpTo(Login) inclusive"]:::ui
    L["✓ ProfileScreen"]:::ok

    C -->|"PROFILE_NOT_FOUND"| E --> F --> G --> H --> I
    I --> J --> K --> L

    classDef dec fill:#FEF3C7,stroke:#D97706,color:#78350F
    classDef logic fill:#EDE9FE,stroke:#7C3AED,color:#4C1D95
    classDef data fill:#CFFAFE,stroke:#0891B2,color:#164E63
    classDef ui fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A
    classDef ok fill:#DCFCE7,stroke:#16A34A,color:#14532D
    classDef err fill:#FEE2E2,stroke:#DC2626,color:#7F1D1D
```

Solo cambian **tres cajas** respecto al diagrama anterior:

| Caja | Antes | Ahora |
|---|---|---|
| `SharedFlow` | sin `replay` → el evento se pierde | `replay = 1` → espera al colector |
| `AppNavigation` | nunca se compone | `MainAppNavigation` sí |
| *(consecuencia)* | evento descartado | evento conservado |

**Cambios por archivo:**

| Archivo | Cambio |
|---|---|
| `MainActivity.kt` | Dejar **una sola** llamada a `MainAppNavigation()`; quitar el `import` de `AppNavigation` |
| `AppEventManager.kt` | `MutableSharedFlow<AppEvent>(replay = 1, extraBufferCapacity = 1)` |
| `MainAppNavigation.kt` | Añadir el `collect` dentro de un `LaunchedEffect` |
| `AppNavigation.kt` | Eliminar: es código muerto |

Dos detalles que el diagrama no muestra: hay que navegar a `RouteScreen.Profile` (**no** a
`Home`, que no está registrada en este grafo y lanzaría `IllegalArgumentException`), y hay
que **resetear `userTypeSelected` a `""`**, porque el menú principal no es una ruta sino
un `if` que monta su **propio** `NavController` (`MainAppNavigation.kt:68-77`) y taparía
`ProfileScreen`.

> **Alternativa:** que cada repositorio solo devuelva `Result.failure` y sea la pantalla
> que recibió el error la que navegue. Es más simple y elimina el estado global, pero
> hay que repetirlo en cada pantalla.

---

## 1.1.8 · Conclusión

La lógica de autenticación está **bien planteada**: separación de responsabilidades
correcta (la UI no decide, el ViewModel no conoce la red, los repositorios no importan
Compose) y una máquina de estados que cubre los casos previstos.

El problema real es de **integración, no de diseño**: la sesión cifrada, el checkbox
*"Recordar cuenta"*, el envío del token FCM y la navegación por eventos globales están
**escritos y son correctos, pero nadie los conecta** — la app funciona con la mitad del
código desactivado. A eso se suman defectos de seguridad concretos (**H-2** y **H-3** son
los más graves) y acoplamiento frágil: un bus de eventos global no testeable, dos capas
de persistencia redundantes con tipos en conflicto, y un `NavHost` duplicado.
