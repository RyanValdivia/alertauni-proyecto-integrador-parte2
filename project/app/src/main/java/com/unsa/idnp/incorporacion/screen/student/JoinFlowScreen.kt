package com.unsa.idnp.incorporacion.screen.student

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.unsa.idnp.incorporacion.AppViewModelProvider
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.model.EnrollmentFailure
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.ui.components.Pill
import com.unsa.idnp.incorporacion.ui.components.PrimaryButton
import com.unsa.idnp.incorporacion.ui.components.StatusScreen
import com.unsa.idnp.incorporacion.ui.components.TextLink
import com.unsa.idnp.incorporacion.ui.components.UniPassCard
import com.unsa.idnp.incorporacion.ui.components.UniPassScreen
import com.unsa.idnp.incorporacion.ui.components.UniPassTopBar
import com.unsa.idnp.incorporacion.ui.theme.UniPass
import com.unsa.idnp.incorporacion.ui.theme.UniPassTheme
import java.util.concurrent.Executors

private const val TITLE = "Unirme a un curso"

/** Flujo completo del estudiante: método → escanear / código → validando → confirmar → resultado. */
@Composable
fun JoinFlowScreen(
    onExit: () -> Unit,
    onGoToCourses: () -> Unit,
    viewModel: JoinCourseViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val step by viewModel.step.collectAsState()
    BackHandler { if (!viewModel.back()) onExit() }
    JoinFlowContent(
        step = step,
        onBack = { if (!viewModel.back()) onExit() },
        onScan = viewModel::chooseScan,
        onManual = viewModel::chooseCode,
        onQr = viewModel::onQrScanned,
        onCode = viewModel::submitCode,
        onConfirm = viewModel::confirm,
        onCancel = viewModel::cancel,
        onRetry = viewModel::retry,
        onGoToCourses = onGoToCourses
    )
}

@Composable
fun JoinFlowContent(
    step: JoinStep,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onManual: () -> Unit,
    onQr: (String) -> Unit,
    onCode: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onGoToCourses: () -> Unit
) {
    UniPassScreen {
        when (step) {
            JoinStep.Method -> MethodScreen(onBack, onScan, onManual)
            JoinStep.Scan -> ScanScreen(onBack, onQr, onManual)
            JoinStep.EnterCode -> CodeEntryScreen(onBack, onCode)
            is JoinStep.Validating -> StatusScreen(
                icon = null, iconTint = UniPass.Primary, circleColor = UniPass.Chip,
                title = if (step.enrolling) "Uniéndote al curso…" else "Validando…",
                subtitle = if (step.enrolling) "Estamos registrando tu inscripción." else "Estamos verificando tu acceso.",
                indicator = { CircularProgressIndicator(color = UniPass.Primary, strokeWidth = 4.dp, modifier = Modifier.size(44.dp)) }
            )

            is JoinStep.Confirm -> ConfirmScreen(step.course, onBack, onConfirm, onCancel)
            is JoinStep.Success -> SuccessScreen(step.course, onGoToCourses)
            is JoinStep.Failed -> FailureScreen(step.failure, step.from, onRetry, onManual, onScan, onGoToCourses)
            is JoinStep.LockedOut -> StatusScreen(
                icon = Icons.Default.LockClock, iconTint = UniPass.Red, circleColor = UniPass.RedSoft,
                title = "Demasiados intentos",
                subtitle = "Espera ${step.secondsLeft} s antes de volver a intentar.",
                topPill = null
            )
        }
    }
}

// ── 02 · Método de acceso ───────────────────────────────────────────────────

@Composable
private fun MethodScreen(onBack: () -> Unit, onScan: () -> Unit, onManual: () -> Unit) {
    val hasCamera = LocalContext.current.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    Column(Modifier.fillMaxSize()) {
        UniPassTopBar(TITLE, onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("VERIFICACIÓN", UniPass.Chip, UniPass.Primary, dot = true)
                Text("¿Cómo quieres entrar?", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
                Text("Elige la forma más cómoda para incorporarte a la clase.", color = UniPass.Muted, fontSize = 16.sp)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(UniPass.Surface)
                    .clickable(enabled = hasCamera, onClick = onScan)
                    .padding(24.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        IconBox(Icons.Default.QrCodeScanner, 64)
                        if (hasCamera) Pill("Recomendado", UniPass.Chip, UniPass.Navy)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Escanear QR", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy, modifier = Modifier.weight(1f))
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(UniPass.Soft),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = UniPass.Primary, modifier = Modifier.size(20.dp)) }
                    }
                    Text(
                        if (hasCamera) "Usa tu cámara para escanear el código dinámico que muestra tu docente."
                        else "Este dispositivo no tiene cámara. Usa el código manual.",
                        color = UniPass.Muted, fontSize = 15.sp
                    )
                    if (hasCamera) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, null, tint = UniPass.Green, modifier = Modifier.size(18.dp))
                            Text(" Instantáneo · Sin contacto", color = UniPass.Navy, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(UniPass.Chip))
                Text("  O TAMBIÉN  ", color = UniPass.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.weight(1f).height(1.dp).background(UniPass.Chip))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(UniPass.Soft)
                    .clickable(onClick = onManual)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBox(Icons.Default.Keyboard, 48)
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Text("Ingresar código manualmente", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = UniPass.Navy)
                    Text("Usa el código de 6 caracteres de tu docente", fontSize = 14.sp, color = UniPass.Muted)
                }
            }
        }
    }
}

@Composable
private fun IconBox(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(UniPass.Chip),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = UniPass.Primary, modifier = Modifier.size((size * 0.5f).dp)) }
}

// ── 03 · Escanear QR ────────────────────────────────────────────────────────

@Composable
private fun ScanScreen(onBack: () -> Unit, onQr: (String) -> Unit, onManual: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        UniPassTopBar(TITLE, onBack)
        Spacer(Modifier.height(8.dp))
        Text("Escanea el código", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
        Text(
            "Apunta la cámara al código mostrado por tu docente.",
            color = UniPass.Muted, fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp, vertical = 8.dp)
        )
        Box(
            Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth()
                .weight(1f, fill = false)
                .height(440.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF1B2638))
        ) {
            if (granted) {
                CameraView(onQr)
                ScanFrame()
                Pill(
                    "Buscando código", UniPass.Surface, UniPass.Navy,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                    dot = true
                )
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (asked) "Permiso de cámara denegado" else "Solicitando permiso de cámara…",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center
                    )
                    if (asked) {
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton("Permitir cámara", { launcher.launch(Manifest.permission.CAMERA) })
                    }
                }
            }
        }
        TextLink("También puedes ingresar el código →", onManual)
    }
}

@Composable
private fun ScanFrame() {
    Canvas(Modifier.fillMaxSize().padding(60.dp)) {
        val len = 56.dp.toPx()
        val w = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        val (l, t, r, b) = listOf(0f, 0f, size.width, size.height)
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(Color.White, Offset(x, y), Offset(x + dx * len, y), w.width, StrokeCap.Round)
            drawLine(Color.White, Offset(x, y), Offset(x, y + dy * len), w.width, StrokeCap.Round)
        }
        corner(l, t, 1f, 1f); corner(r, t, -1f, 1f); corner(l, b, 1f, -1f); corner(r, b, -1f, -1f)
    }
}

@Composable
private fun CameraView(onQr: (String) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                val provider = future.get()
                val preview = CameraPreview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor, QrAnalyzer(onQr)) }
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                    // Sin cámara utilizable: el usuario puede ingresar el código a mano.
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}

/** Decodifica cada frame con ZXing (plano de luminancia) y entrega el primer QR válido. */
private class QrAnalyzer(private val onQr: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader()

    override fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes[0]
            val bytes = ByteArray(plane.buffer.remaining()).also { plane.buffer.get(it) }
            val source = PlanarYUVLuminanceSource(bytes, image.width, image.height, 0, 0, image.width, image.height, false)
            onQr(reader.decode(BinaryBitmap(HybridBinarizer(source))).text)
        } catch (_: Exception) {
            // Sin QR en este frame: se sigue buscando.
        } finally {
            image.close()
        }
    }
}

// ── 04 · Ingresar código ────────────────────────────────────────────────────

@Composable
private fun CodeEntryScreen(onBack: () -> Unit, onSubmit: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val full = code.length == EnrollmentCodeGenerator.CODE_LENGTH

    Column(Modifier.fillMaxSize()) {
        UniPassTopBar(TITLE, onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Pill("VALIDACIÓN MANUAL", UniPass.Chip, UniPass.Navy)
            Text("Ingresa el código", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
            Text("Escribe el código mostrado por tu docente en pantalla o pizarra.", color = UniPass.Muted, fontSize = 16.sp)
            UniPassCard {
                Text("CÓDIGO DE LA CLASE", color = UniPass.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                BasicTextField(
                    value = code,
                    onValueChange = { v ->
                        code = v.uppercase().filter { it.isLetterOrDigit() }.take(EnrollmentCodeGenerator.CODE_LENGTH)
                    },
                    modifier = Modifier.focusRequester(focus),
                    singleLine = true,
                    textStyle = TextStyle(color = Color.Transparent),
                    cursorBrush = SolidColor(Color.Transparent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    decorationBox = { inner ->
                        Box {
                            Box(Modifier.size(1.dp).alpha(0f)) { inner() }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { focus.requestFocus() },
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                repeat(EnrollmentCodeGenerator.CODE_LENGTH) { i ->
                                    CodeBox(code.getOrNull(i)?.toString().orEmpty(), active = i == code.length, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${code.length} de ${EnrollmentCodeGenerator.CODE_LENGTH} caracteres", color = UniPass.Muted, fontSize = 13.sp)
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { code = code.dropLast(1) }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Backspace, null, tint = UniPass.Primary, modifier = Modifier.size(18.dp))
                        Text(" Borrar", color = UniPass.Primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(UniPass.Soft)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Shield, null, tint = UniPass.Primary)
                Text(
                    "  Los códigos cambian cada ${EnrollmentCodeGenerator.STEP_SECONDS} segundos. Usa el que tu docente muestra ahora.",
                    color = UniPass.Muted, fontSize = 14.sp
                )
            }
        }
        Column(Modifier.padding(24.dp)) {
            PrimaryButton("Continuar", { onSubmit(code) }, enabled = full, color = UniPass.PrimaryDark)
        }
    }
}

@Composable
private fun CodeBox(char: String, active: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) UniPass.Chip else UniPass.Soft),
        contentAlignment = Alignment.Center
    ) {
        Text(char, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy, fontFamily = FontFamily.Default)
    }
}

// ── 06 · Confirmar curso ────────────────────────────────────────────────────

@Composable
private fun ConfirmScreen(course: Course, onBack: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        UniPassTopBar(TITLE, onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconBox(Icons.Default.School, 52)
                Pill("Código verificado", UniPass.Chip, UniPass.Green, dot = true)
            }
            Text("¿Te unes a este curso?", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
            Text("Revisa los detalles antes de registrar tu inscripción.", color = UniPass.Muted, fontSize = 16.sp)
            UniPassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Pill("Sección ${course.group}", UniPass.Chip, UniPass.Muted)
                    Text("Ciclo ${course.semester}", color = UniPass.Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(course.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Initials(course.teacher)
                    Text("  ${course.teacher}", fontSize = 16.sp, color = UniPass.Navy)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(UniPass.Soft)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.MeetingRoom, null, tint = UniPass.Primary) }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("UBICACIÓN ASIGNADA", fontSize = 11.sp, color = UniPass.Muted, fontWeight = FontWeight.SemiBold)
                        Text(course.room, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = UniPass.Navy)
                    }
                }
            }
        }
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryButton("Unirme al curso", onConfirm, icon = Icons.Default.PersonAddAlt1)
            TextLink("Cancelar", onCancel, color = UniPass.Muted)
        }
    }
}

@Composable
private fun Initials(teacher: String) {
    val initials = teacher.split(' ').filter { it.isNotEmpty() && !it.endsWith('.') }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(UniPass.Chip),
        contentAlignment = Alignment.Center
    ) { Text(initials, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UniPass.Navy) }
}

// ── 07 · Éxito ──────────────────────────────────────────────────────────────

@Composable
private fun SuccessScreen(course: Course, onGoToCourses: () -> Unit) {
    StatusScreen(
        icon = Icons.Default.Check, iconTint = UniPass.GreenBright, circleColor = UniPass.GreenSoft,
        title = "Listo.",
        subtitle = "Ya formas parte de ${course.name}.",
        content = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(UniPass.Surface)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBox(Icons.Default.School, 44)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("Semestre ${course.semester}", fontWeight = FontWeight.SemiBold, color = UniPass.Navy)
                    Text(course.room, fontSize = 13.sp, color = UniPass.Muted)
                }
                Pill("ACTIVO", UniPass.GreenSoft, UniPass.GreenBright)
            }
        },
        primaryText = "Ir al curso", onPrimary = onGoToCourses
    )
}

// ── 08 · 09 · 10 · Errores ──────────────────────────────────────────────────

@Composable
private fun FailureScreen(
    failure: EnrollmentFailure,
    from: JoinInput,
    onRetry: () -> Unit,
    onManual: () -> Unit,
    onScan: () -> Unit,
    onGoToCourses: () -> Unit
) {
    val rotationHint: @Composable () -> Unit = {
        Row(
            Modifier
                .clip(CircleShape)
                .background(UniPass.Soft)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Info, null, tint = UniPass.Muted, modifier = Modifier.size(16.dp))
            Text("  Los códigos de clase rotan cada ${EnrollmentCodeGenerator.STEP_SECONDS} segundos", fontSize = 13.sp, color = UniPass.Muted)
        }
    }
    when (failure) {
        EnrollmentFailure.InvalidCode, EnrollmentFailure.InvalidQr -> StatusScreen(
            icon = Icons.Default.Close, iconTint = UniPass.Red, circleColor = UniPass.RedSoft,
            title = if (failure == EnrollmentFailure.InvalidQr) "QR no válido" else "Código no válido",
            subtitle = if (failure == EnrollmentFailure.InvalidQr) "Este QR no es de inscripción a un curso." else "Revisa el código e inténtalo nuevamente.",
            content = rotationHint,
            primaryText = "Intentar nuevamente", onPrimary = onRetry,
            secondaryText = if (from == JoinInput.Code) "Escanear QR" else "Ingresar código",
            onSecondary = if (from == JoinInput.Code) onScan else onManual
        )

        EnrollmentFailure.CodeExpired -> StatusScreen(
            icon = Icons.Default.HourglassEmpty, iconTint = UniPass.Muted, circleColor = UniPass.Chip,
            title = "El código expiró",
            subtitle = "Solicita un nuevo código a tu docente.",
            content = rotationHint,
            primaryText = "Intentar nuevamente", onPrimary = onRetry, primaryIcon = Icons.Default.Refresh
        )

        EnrollmentFailure.SessionClosed, EnrollmentFailure.SessionExpired -> StatusScreen(
            icon = Icons.Default.LockClock, iconTint = UniPass.Muted, circleColor = UniPass.Chip,
            title = "Inscripción cerrada",
            subtitle = "Tu docente cerró la inscripción. Pídele que la abra de nuevo.",
            primaryText = "Intentar nuevamente", onPrimary = onRetry, primaryIcon = Icons.Default.Refresh
        )

        is EnrollmentFailure.AlreadyEnrolled -> StatusScreen(
            icon = Icons.Default.Shield, iconTint = UniPass.Primary, circleColor = UniPass.Chip,
            title = "Ya estás dentro",
            subtitle = "Ya formas parte de este curso.",
            topPill = { Pill("MATRÍCULA ACTIVA", UniPass.Chip, UniPass.Green, dot = true) },
            content = failure.course?.let { c ->
                {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(UniPass.Surface)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBox(Icons.Default.School, 44)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text("${c.code}: ${c.name}", fontWeight = FontWeight.SemiBold, color = UniPass.Navy)
                            Text(c.room, fontSize = 13.sp, color = UniPass.Muted)
                        }
                    }
                }
            },
            primaryText = "Ir al curso", onPrimary = onGoToCourses, primaryIcon = Icons.AutoMirrored.Filled.ArrowForward
        )

        is EnrollmentFailure.TooManyAttempts -> StatusScreen(
            icon = Icons.Default.LockClock, iconTint = UniPass.Red, circleColor = UniPass.RedSoft,
            title = "Demasiados intentos",
            subtitle = "Espera ${failure.retryAfterSeconds} s antes de volver a intentar.",
            primaryText = "Intentar nuevamente", onPrimary = onRetry
        )

        is EnrollmentFailure.Unexpected -> StatusScreen(
            icon = Icons.Default.WifiOff, iconTint = UniPass.Red, circleColor = UniPass.RedSoft,
            title = "No se pudo completar",
            subtitle = "Verifica tu conexión con el servidor e inténtalo de nuevo.",
            primaryText = "Reintentar", onPrimary = onRetry, primaryIcon = Icons.Default.Refresh
        )
    }
}

// ───────────────────────────── Previews ─────────────────────────────

private val previewCourse = Course(
    id = "c-idnp", code = "1703133", name = "Introducción al desarrollo de nuevas plataformas",
    type = "Teoría", group = "E", teacher = "Mg. Ernesto Suárez", semester = "2026-B",
    room = "Pabellón B • Laboratorio 302"
)

@Composable
private fun PreviewStep(step: JoinStep) = UniPassTheme {
    JoinFlowContent(step, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, heightDp = 800) @Composable private fun MethodPreview() = PreviewStep(JoinStep.Method)
@Preview(showBackground = true, heightDp = 800) @Composable private fun CodePreview() = PreviewStep(JoinStep.EnterCode)
@Preview(showBackground = true, heightDp = 800) @Composable private fun ValidatingPreview() = PreviewStep(JoinStep.Validating())
@Preview(showBackground = true, heightDp = 800) @Composable private fun ConfirmPreview() = PreviewStep(JoinStep.Confirm(previewCourse))
@Preview(showBackground = true, heightDp = 800) @Composable private fun SuccessPreview() = PreviewStep(JoinStep.Success(previewCourse))
@Preview(showBackground = true, heightDp = 800) @Composable private fun InvalidPreview() =
    PreviewStep(JoinStep.Failed(EnrollmentFailure.InvalidCode, JoinInput.Code))
@Preview(showBackground = true, heightDp = 800) @Composable private fun ExpiredPreview() =
    PreviewStep(JoinStep.Failed(EnrollmentFailure.CodeExpired, JoinInput.Code))
@Preview(showBackground = true, heightDp = 800) @Composable private fun AlreadyPreview() =
    PreviewStep(JoinStep.Failed(EnrollmentFailure.AlreadyEnrolled(previewCourse), JoinInput.Code))
@Preview(showBackground = true, heightDp = 800) @Composable private fun ClosedPreview() =
    PreviewStep(JoinStep.Failed(EnrollmentFailure.SessionClosed, JoinInput.Code))
@Preview(showBackground = true, heightDp = 800) @Composable private fun ErrorPreview() =
    PreviewStep(JoinStep.Failed(EnrollmentFailure.Unexpected("timeout"), JoinInput.Code))
@Preview(showBackground = true, heightDp = 800) @Composable private fun LockedPreview() = PreviewStep(JoinStep.LockedOut(22))
