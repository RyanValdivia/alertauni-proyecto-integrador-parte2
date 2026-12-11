package com.erns.alertauni.screen.course

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

// ─────────────────────────────────────────────────────────────────────────────
//  QrScannerDialog
//  Responsabilidad (View): solicitar permiso de cámara, mostrar el preview
//  CameraX mediante AndroidView y entregar el código decodificado por ZXing
//  al callback onQrCodeScanned. No contiene lógica de negocio.
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Diálogo fullscreen que activa la cámara trasera, analiza cada frame con
 * ZXing y llama a [onQrCodeScanned] con la primera cadena QR detectada.
 *
 * @param onDismiss         Callback al cerrar sin escanear.
 * @param onQrCodeScanned   Callback con el texto decodificado del QR.
 */
@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onQrCodeScanned: (String) -> Unit
) {
    // ── Estados locales ──────────────────────────────────────────────────────
    var permissionGranted by remember { mutableStateOf(false) }
    var permissionDenied  by remember { mutableStateOf(false) }
    // Evita disparar onQrCodeScanned varias veces con el mismo frame
    var scanned           by remember { mutableStateOf(false) }

    val context       = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // ── Launcher de permiso de cámara ────────────────────────────────────────
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        permissionDenied  = !granted
    }

    // LaunchedEffect dispara la solicitud de permiso CAMERA una sola vez al abrir el diálogo
    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {

                when {
                    // ── Permiso concedido: mostrar preview de cámara ─────────
                    permissionGranted -> {
                        CameraPreviewWithZxing(
                            onQrDecoded = { code ->
                                if (!scanned) {
                                    scanned = true
                                    onQrCodeScanned(code)
                                }
                            }
                        )

                        // Instrucción superpuesta
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Apunta la cámara al código QR del curso",
                                color = Color.White,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // ── Permiso denegado: mostrar mensaje y opción de retry ──
                    permissionDenied -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Permiso de cámara denegado",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Para escanear el código QR necesitas\notorgar permiso de cámara.",
                                color = Color.LightGray,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "Solicitar permiso de nuevo",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // ── Esperando respuesta del launcher ─────────────────────
                    else -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Solicitando permiso de cámara...",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // ── Botón de cierre (siempre visible) ────────────────────────
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar escáner",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  CameraPreviewWithZxing
//  Composable interno que monta un PreviewView de CameraX y adjunta un
//  ImageAnalysis que decodifica QR con ZXing en un hilo dedicado.
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun CameraPreviewWithZxing(
    onQrDecoded: (String) -> Unit
) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Executor dedicado para analizar frames fuera del hilo principal
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val cameraProviderRef = remember { AtomicReference<ProcessCameraProvider?>(null) }

    // DisposableEffect desvincula CameraX y apaga el executor al cerrar el escáner
    DisposableEffect(lifecycleOwner) {
        onDispose {
            cameraProviderRef.getAndSet(null)?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)

            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                cameraProviderRef.set(cameraProvider)

                // Caso de uso: preview en pantalla
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                // Caso de uso: análisis frame a frame
                val imageAnalyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor, ZxingQrAnalyzer(onQrDecoded))
                    }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalyzer
                    )
                } catch (exc: Exception) {
                    exc.printStackTrace()
                }

            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}

// ─────────────────────────────────────────────────────────────────────────────
//  ZxingQrAnalyzer
//  ImageAnalysis.Analyzer que convierte cada ImageProxy en un
//  PlanarYUVLuminanceSource y lo decodifica con MultiFormatReader de ZXing.
//  Solo llama a onQrDecoded cuando obtiene un resultado válido.
// ─────────────────────────────────────────────────────────────────────────────
private class ZxingQrAnalyzer(
    private val onQrDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader()

    override fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes[0]
            val bytes = ByteArray(plane.buffer.remaining())
            plane.buffer.get(bytes)

            val source = PlanarYUVLuminanceSource(
                bytes,
                image.width,
                image.height,
                0, 0,
                image.width,
                image.height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decode(binaryBitmap)
            onQrDecoded(result.text)
        } catch (_: NotFoundException) {
            // Sin código QR en este frame — continúa normalmente
        } catch (_: Exception) {
            // Otros errores de procesamiento — ignorar silenciosamente
        } finally {
            image.close()
        }
    }
}
