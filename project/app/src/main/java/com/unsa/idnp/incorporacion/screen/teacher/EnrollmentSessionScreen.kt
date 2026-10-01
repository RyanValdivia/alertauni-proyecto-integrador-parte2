package com.unsa.idnp.incorporacion.screen.teacher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.ui.theme.MyBackgroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyMutedForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MySecondaryColor
import com.unsa.idnp.incorporacion.ui.theme.MySurfaceColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Pantalla completa del docente: QR + código alfanumérico que rotan juntos.
 * Solo muestra estado y emite eventos; la rotación vive en [EnrollmentSessionViewModel].
 */
@Composable
fun EnrollmentSessionDialog(
    state: EnrollmentSessionUiState,
    onClose: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is EnrollmentSessionUiState.Hidden) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MyBackgroundColor) {
            EnrollmentSessionContent(state, onClose, onDismiss)
        }
    }
}

@Composable
fun EnrollmentSessionContent(
    state: EnrollmentSessionUiState,
    onClose: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (state) {
            is EnrollmentSessionUiState.Active -> ActiveSession(state, onClose)
            is EnrollmentSessionUiState.Opening -> Box(
                Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MyPrimaryColor)
                    Spacer(Modifier.height(12.dp))
                    Text("Abriendo inscripción…", color = MyMutedForegroundColor)
                }
            }

            is EnrollmentSessionUiState.Ended -> StatusMessage(
                icon = if (state.expired) Icons.Default.TimerOff else Icons.Default.Groups,
                title = if (state.expired) "La inscripción expiró" else "Inscripción cerrada",
                body = "${state.course.code} · ${state.course.name}\n" +
                    "Se incorporaron ${state.enrolledCount} estudiante(s) en esta ventana.",
                onAction = onDismiss
            )

            is EnrollmentSessionUiState.Error -> StatusMessage(
                icon = Icons.Default.ErrorOutline,
                title = "No se pudo abrir",
                body = state.message,
                onAction = onDismiss
            )

            EnrollmentSessionUiState.Hidden -> Unit
        }
        if (state !is EnrollmentSessionUiState.Ended && state !is EnrollmentSessionUiState.Error) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Salir", tint = MyMutedForegroundColor)
            }
        }
    }
}

@Composable
private fun ActiveSession(state: EnrollmentSessionUiState.Active, onClose: () -> Unit) {
    val almostExpired = state.secondsToNextCode <= 5
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Inscripción abierta",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MyPrimaryColor
        )
        Text(
            "${state.course.code} · ${state.course.name.uppercase()}",
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            color = MyMutedForegroundColor
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 4.dp
        ) {
            QrCode(
                content = state.qrPayload,
                modifier = Modifier
                    .padding(16.dp)
                    .size(240.dp)
            )
        }

        Text(
            "o ingresa este código",
            fontSize = 14.sp,
            color = MyMutedForegroundColor
        )
        Text(
            text = EnrollmentCodeGenerator.format(state.code),
            fontSize = 40.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            color = MyPrimaryColor,
            modifier = Modifier.semantics {
                contentDescription = "Código ${state.code.toList().joinToString(" ")}"
            }
        )

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinearProgressIndicator(
                progress = { state.stepFractionLeft },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (almostExpired) MaterialTheme.colorScheme.error else MyPrimaryColor,
                trackColor = MySecondaryColor
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "El código cambia en ${state.secondsToNextCode} s",
                fontSize = 13.sp,
                color = MyMutedForegroundColor
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(MySurfaceColor, RoundedCornerShape(12.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = MyPrimaryColor)
                Spacer(Modifier.size(8.dp))
                Text("${state.enrolledCount} incorporados", fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Cierra en ${formatMinSec(state.sessionSecondsLeft)}",
                fontSize = 13.sp,
                color = MyMutedForegroundColor
            )
        }

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MyPrimaryColor)
        ) {
            Text("Cerrar inscripción", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatusMessage(icon: ImageVector, title: String, body: String, onAction: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = MyPrimaryColor, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MyPrimaryColor)
        Spacer(Modifier.height(8.dp))
        Text(body, textAlign = TextAlign.Center, color = MyMutedForegroundColor)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = MyPrimaryColor,
                contentColor = MyPrimaryForegroundColor
            ),
            shape = RoundedCornerShape(6.dp)
        ) { Text("Entendido", fontWeight = FontWeight.SemiBold) }
    }
}

/** Dibuja el QR directamente en un Canvas a partir de la BitMatrix de ZXing (sin Bitmap intermedio). */
@Composable
private fun QrCode(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) { encodeQr(content) }
    Canvas(modifier = modifier.semantics { contentDescription = "Código QR de inscripción" }) {
        val cell = size.minDimension / matrix.width
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell + 0.5f, cell + 0.5f)
                    )
                }
            }
        }
    }
}

private fun encodeQr(content: String): BitMatrix =
    QRCodeWriter().encode(
        content, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
    )

private fun formatMinSec(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ───────────────────────────── Previews ─────────────────────────────

private val previewCourse = Course(
    id = "c-idnp", code = "1703133",
    name = "Introducción al desarrollo de nuevas plataformas",
    type = "Teoría", group = "E", teacher = "Ernesto Suárez"
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivePreview() = EnrollmentSessionContent(
    EnrollmentSessionUiState.Active(
        previewCourse, "K7M4QX", "unsa-curso://enroll?s=ab12cd34&c=K7M4QX",
        secondsToNextCode = 18, stepFractionLeft = 0.6f, sessionSecondsLeft = 612, enrolledCount = 7
    ), {}, {}
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActiveAlmostExpiredPreview() = EnrollmentSessionContent(
    EnrollmentSessionUiState.Active(
        previewCourse, "R3T9WZ", "unsa-curso://enroll?s=ab12cd34&c=R3T9WZ",
        secondsToNextCode = 3, stepFractionLeft = 0.1f, sessionSecondsLeft = 45, enrolledCount = 21
    ), {}, {}
)

@Preview(showBackground = true)
@Composable
private fun EndedPreview() =
    EnrollmentSessionContent(EnrollmentSessionUiState.Ended(previewCourse, 24, expired = false), {}, {})

@Preview(showBackground = true)
@Composable
private fun ExpiredPreview() =
    EnrollmentSessionContent(EnrollmentSessionUiState.Ended(previewCourse, 24, expired = true), {}, {})

@Preview(showBackground = true)
@Composable
private fun ErrorPreview() = EnrollmentSessionContent(
    EnrollmentSessionUiState.Error("No se pudo abrir la inscripción. Verifica tu conexión e intenta de nuevo."),
    {}, {}
)
