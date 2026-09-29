# P1Auth · Sesión · Seguridad

## Funcionalidades

### `LoginScreen.kt` — Pantalla de login
- Botón "Autenticación con Google"
- Checkbox *Recordar cuenta*
- Si el login es correcto → `onLoginSuccess(userType)`; si falta el perfil → `onIncompleteProfile()`

### `LoginViewModel.kt` — Lógica de login
- `startSessionWithGoogle()`: pide el token a Google y lo manda a Supabase
- Estados: `Loading` · `Unauthenticated` · `IncompleteProfile` · `CompleteProfile` · `Authenticated`
- Guarda email, nombres y tipo de usuario en el DataStore
- `updateUserProfile()`: manda el perfil (con el rol elegido) al backend

### `AuthRepository.kt` / `AuthRepositoryImpl.kt` — Conexión con Supabase
- `signInSupaWithGoogle()`: inicia sesión en Supabase
- `checkProfile()`: pregunta si el usuario ya tiene perfil registrado
- `updateProfile()`: crea/actualiza el perfil

### `DataStoreHelper.kt` — Guardar datos en el dispositivo
- Guarda: `USER_EMAIL` · `USER_FIRSTNAME` · `USER_SURNAME` · `USER_TYPE` · `REMEMBER_ME` · `USER_UID` · `SESSION_TOKEN` · `FCM_TOKEN`

### `CryptoManager.kt` — Cifrado
- `encrypt()` / `decrypt()`: cifra el token con AES-GCM usando una clave guardada en el AndroidKeyStore

### `SessionRepository.kt` — Sesión cifrada
- `saveSession()`: guarda el token **cifrado** y el nombre del usuario
- `tokenFlow`: devuelve el token ya descifrado en tiempo real
- `closeSession()`: borra la sesión
- `userNameFlow` / `userEmailFlow` / `userCodeFlow` / `userTypeFlow`: datos del usuario

---

## Problema conocido

`AppEvent.NavigateToCompleteProfile` lo emiten `AuthRepositoryImpl`, `CourseRepositoryImpl` y `PostRepositoryImpl`, pero solo lo escucha `AppNavigation`, que no se usa. Resultado: esos eventos se pierden y el usuario no es redirigido a completar su perfil.
