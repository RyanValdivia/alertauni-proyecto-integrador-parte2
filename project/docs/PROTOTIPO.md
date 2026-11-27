# UniPass — incorporación de estudiantes a un curso (prototipo)

Proyecto Integrador Parte 1 (IDNP). Este directorio es una app Android independiente (Kotlin + Jetpack Compose) más un servidor local en Python. No depende de ningún otro proyecto del repositorio. El diseño de pantallas es el del archivo `UniPass.zip` (13 pantallas); aquí se implementa el flujo de incorporación (pantallas 01–11 y la lista de cursos 12).

## 1. Comparación de alternativas

| Criterio | QR estático | Código alfanumérico estático | Invitación directa del docente | **QR dinámico (TOTP) + código de respaldo** |
|---|---|---|---|---|
| Facilidad de uso (estudiante) | Alta | Media: teclear 6–8 símbolos | Alta | Alta con cámara; media sin ella |
| Posibilidad de errores | Baja | Media (O/0, I/1) | Baja | Baja: alfabeto sin símbolos ambiguos |
| Control de acceso | Débil: la foto sirve siempre | Débil: se reenvía por WhatsApp | Fuerte: solo la lista matriculada | Fuerte: solo quien está presente y a tiempo |
| Seguridad | Baja (replay) | Baja (replay, fuerza bruta) | Alta | Alta: el código caduca en segundos; intentos limitados |
| Facilidad para el docente | Alta | Alta | Baja: exige mantener la lista | Alta: un botón abre la inscripción |
| Facilidad para el estudiante | Alta | Media | Alta | Alta |
| Viabilidad en Android | Alta (CameraX + ZXing) | Muy alta | Media (padrón + notificaciones) | Alta: HMAC estándar + ZXing |

## 2. Alternativa seleccionada

**QR dinámico basado en TOTP (RFC 6238) como camino principal, con código alfanumérico de respaldo derivado del mismo TOTP.**

- **Dinámico:** un QR o código fijo se fotografía o se reenvía a quien no está en el curso. Con TOTP el código cambia cada 30 s.
- **Respaldo alfanumérico:** no todos los equipos tienen cámara o permiso.
- **¿El alfanumérico también cambia? Sí, es el mismo valor que lleva el QR.** Si fuera fijo anularía la protección. Como teclear es más lento, el servidor acepta el paso actual ±1 (30–90 s de vida) y un código recién vencido se informa como «expiró», no como «inválido».
- **Ventana de inscripción:** el docente la abre (15 min) y puede cerrarla. Fuera de ella no hay códigos válidos.
- **Invitación directa:** descartada como mecanismo principal (exige mantener el padrón); queda como mejora futura.
- **Defensas:** 32 símbolos sin 0/1/I/O × 6 posiciones (≈10⁹), bloqueo de 30 s tras 5 intentos fallidos (cliente y servidor), una sola ventana abierta por curso.

## 3. Flujo completo

```
DOCENTE                                SERVIDOR                              ESTUDIANTE
Soy docente → «Abrir inscripción» ─▶ crea sesión {id, secreto TOTP, expira}
        ◀── sessionId, secreto, hora del servidor
Calcula cada 250 ms: código = TOTP(secreto, hora corregida)
Muestra QR (unsa-curso://enroll?s=<id>&c=<CODIGO>) + código manual + cuenta regresiva
                                                      Continuar → método → (a) escanear QR  o  (b) código
                                     ◀── /validate {studentId, sessionId?, código}
                                     comprueba sesión abierta, no vencida, código en ventana, no inscrito
                                     ──▶ {curso, ticket de 2 min}        «¿Te unes a este curso?»
                                     ◀── /enroll {studentId, ticket}     «Unirme al curso»
        contador «N incorporados» ◀── inscribe                           «Listo» → «Ir al curso»
«Cerrar inscripción» ──▶ sesión cerrada: los códigos dejan de valer
```

El ticket separa «verificar» de «inscribir»: el estudiante puede revisar el curso aunque el código rote mientras lee.

| Pregunta del enunciado | Respuesta |
|---|---|
| Cómo inicia | Docente: «Abrir inscripción». Estudiante: «Continuar» → método de acceso |
| Qué recibe el estudiante | Curso (nombre, sección, ciclo, docente, ubicación) antes de confirmar |
| Acciones del docente | Abrir, mostrar QR/código, ver contador, cerrar |
| Cómo se valida | Servidor: sesión abierta + no vencida + código TOTP vigente + no inscrito |
| Registro exitoso | «Listo.» y el curso aparece en «Tus cursos»; el docente ve +1 |
| Error o no completa | Pantalla por causa (tabla de estados) con «Intentar nuevamente» |

## 4. Prototipo de interfaces

Las pantallas siguen el diseño UniPass (colores, jerarquía y textos). Las capturas de la app corriendo están en [`capturas/`](capturas/).

| Estado (enunciado) | Captura |
|---|---|
| Pantalla de inicio | `01-bienvenida.png` |
| Método de acceso | `02-metodo-de-acceso.png` |
| Permiso de cámara / denegado / visor de escaneo | `03a-permiso-camara.png`, `03b-camara-denegada.png`, `03-escanear-qr.png` |
| Ingreso de información | `04-ingresar-codigo-vacio.png`, `04b-ingresar-codigo-lleno.png` |
| Espera o procesamiento | `05-validando.png`, `06b-uniendose.png` |
| Confirmar curso | `06-confirmar-curso.png` |
| Registro exitoso | `07-exito.png`, `12-mis-cursos.png` |
| Código inválido | `08-codigo-invalido.png` |
| Código expirado | `09-codigo-expirado.png` |
| Estudiante ya registrado | `10-ya-registrado.png` |
| Inscripción cerrada | `10b-inscripcion-cerrada.png` |
| Error durante el proceso (sin servidor) | `13-error-servidor.png` |
| Demasiados intentos | `14-demasiados-intentos.png` |
| Lista de cursos vacía | `12a-mis-cursos-vacio.png` |
| Docente: cursos / código de acceso / contador / cerrada | `11a-…`, `11-…`, `11b-…`, `11c-…` |

El prototipo en Figma del equipo es un entregable aparte; este repositorio contiene la implementación del mismo diseño.

## 5. Recursos Android / Jetpack Compose

| Recurso | Función | Dónde se usa | Por qué es apropiado |
|---|---|---|---|
| `@Composable` + Material 3 | UI declarativa | Todas las pantallas (`screen/`) | UI estándar de Android; permite `@Preview` por estado |
| `Canvas` + ZXing `QRCodeWriter` | Dibujar el QR desde la `BitMatrix` | `EnrollmentSessionScreen` | El QR cambia cada 30 s; dibujarlo directo evita un `Bitmap` por cambio |
| `StateFlow` + `collectAsState` | Estado observable | Todas las pantallas | Recompone solo lo que cambia |
| `ViewModel` + `viewModelFactory` | Estado y lógica fuera de la UI | `JoinCourseViewModel`, `EnrollmentSessionViewModel`, … | Sobrevive a rotaciones; sin framework de DI |
| `sealed interface` | Modelar pasos y errores | `JoinStep`, `EnrollmentSessionUiState`, `EnrollmentFailure` | Cada caso se maneja de forma exhaustiva |
| Corrutinas (`viewModelScope`, `delay`) | Ticker de 250 ms, bloqueo de 30 s, tiempo mínimo de «Validando» | ViewModels | Se cancelan al destruir el ViewModel |
| Eventos (`onCode`, `onQr`, `onConfirm`, …) | La UI sube eventos, no decide | `JoinFlowContent` | Flujo de datos unidireccional |
| Navigation Compose | Bienvenida → flujo → cursos | `AppNavigation` | Navegación declarativa |
| `BackHandler` | Retroceder paso a paso en el flujo | `JoinFlowScreen` | El botón atrás del sistema respeta los pasos |
| CameraX `ImageAnalysis` + ZXing | Leer el QR | `JoinFlowScreen` (`CameraView`, `QrAnalyzer`) | Análisis por frame fuera del hilo principal |
| `ActivityResultContracts.RequestPermission` | Permiso de cámara | `ScanScreen` | Con rechazo se ofrece el código manual |
| `PackageManager.FEATURE_CAMERA_ANY` | Detectar cámara | `MethodScreen` | Deshabilita «Escanear» si no hay |
| `javax.crypto.Mac` (HmacSHA1) | TOTP | `EnrollmentCodeGenerator` | Estándar y reproducible en el servidor |
| Validación de datos | Normalizar y rechazar entradas | `EnrollmentCodeGenerator.normalize`, `EnrollmentQrPayload.parse` | Un QR ajeno se rechaza sin llamar al servidor |
| `HttpURLConnection` + `org.json` + `Dispatchers.IO` | HTTP+JSON al servidor | `RemoteEnrollmentRepository` | Sin librerías; la red nunca va en el hilo principal |
| Patrón Repository | Frontera con el backend | `EnrollmentRepository` | La UI no sabe qué servidor hay detrás |

## 6. Cómo ejecutarlo

1. **Servidor** (en el PC): `python server/server.py` (Python 3, sin dependencias). Imprime las direcciones disponibles.
2. **App** (JDK 17): abrir este directorio en Android Studio, o `./gradlew assembleDebug` e instalar el APK en cada dispositivo.
3. **Dirección del servidor:** en la pantalla inicial, botón «Servidor». Emulador: `http://10.0.2.2:8080` (por defecto). Celular real: `http://<IP del PC>:8080`, misma red Wi-Fi y puerto 8080 permitido en el firewall.
4. Dispositivo A: «Soy docente» → «Abrir inscripción». Dispositivo B: «Continuar» → escanear o ingresar el código.

Pruebas: `./gradlew testDebugUnitTest` (app) y `python -m unittest` dentro de `server/` (11 pruebas; incluyen un vector TOTP compartido con la app). `LATENCY_MS=2000 python server/server.py` agrega retardo artificial (se usó para capturar «Validando…»).

## 7. Estado y límites

**Verificado en emulador contra el servidor real:** todo el flujo del estudiante (inválido, expirado, cerrada, ya registrado, éxito, servidor caído, bloqueo por intentos), la pantalla del docente con QR/código rotando y el contador subiendo cuando otro cliente se inscribe.

**No verificado / limitaciones:**
- La lectura de un QR con la cámara no se probó: en el emulador la escena virtual sale negra (la cámara abre y la sesión se configura sin errores). Falta probarlo en un celular.
- Probado solo con un emulador más un cliente HTTP como segundo dispositivo, no con dos celulares.
- En la pantalla del docente el diálogo no es borde a borde: se ven franjas grises arriba y abajo y el botón «Salir» queda parcialmente cortado al final (se llega con scroll).
- El logo es un ícono provisional (el del diseño es una imagen de baja resolución) y la tipografía es la del sistema, no Inter.
- Del diseño no se implementaron las pantallas de asistencia (porcentajes, check-in rápido, detalle del curso, notificaciones): no pertenecen a la incorporación.
- Servidor de prototipo: HTTP sin TLS, sin autenticación (el estudiante es un ID anónimo del dispositivo) y estado en memoria.

## 8. Decisiones técnicas

1. **Servidor propio y mínimo:** la validación debe estar fuera del dispositivo del estudiante; ~250 líneas sin dependencias permiten probar entre dispositivos sin cuentas ni credenciales.
2. **TOTP en vez de código aleatorio por petición:** el docente muestra el código sin conexión continua y el servidor valida sin guardar cada código emitido; el secreto se entrega una sola vez, al abrir la sesión.
3. **Reloj corregido con la hora del servidor:** un teléfono con la hora mal no rompe la rotación.
4. **Un solo valor para QR y teclado:** una sola regla de validación.
5. **Validar y luego inscribir con ticket:** es el paso «¿Te unes a este curso?» del diseño y evita que el código rote mientras se confirma.
6. **Repositorio detrás de una interfaz:** cambiar el servidor Python por uno de producción solo implica otra implementación.
7. **Para producción:** HTTPS, autenticación real (cuenta institucional), persistencia, padrón de matriculados y límite de intentos también por IP.
