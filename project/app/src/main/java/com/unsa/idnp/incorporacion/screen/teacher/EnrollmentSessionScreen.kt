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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.ui.components.Pill
import com.unsa.idnp.incorporacion.ui.components.StatusScreen
import com.unsa.idnp.incorporacion.ui.components.TextLink
import com.unsa.idnp.incorporacion.ui.components.UniPassScreen
import com.unsa.idnp.incorporacion.ui.theme.UniPass
import com.unsa.idnp.incorporacion.ui.theme.UniPassTheme

/**
 * Pantalla completa del docente (pantalla 11 del diseño): QR + código manual que rotan juntos.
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
        EnrollmentSessionContent(state, onClose, onDismiss)
    }
}

@Composable
fun EnrollmentSessionContent(
    state: EnrollmentSessionUiState,
    onClose: () -> Unit,
    onDismiss: () -> Unit
) {
    UniPassScreen {
        when (state) {
            is EnrollmentSessionUiState.Active -> ActiveSession(state, onClose, onDismiss)
            is EnrollmentSessionUiState.Opening -> StatusScreen(
                icon = null, iconTint = UniPass.Primary, circleColor = UniPass.Chip,
                title = "Abriendo inscripción…", subtitle = "Un momento.",
                indicator = { CircularProgressIndicator(color = UniPass.Primary, strokeWidth = 4.dp, modifier = Modifier.size(44.dp)) }
            )

            is EnrollmentSessionUiState.Ended -> StatusScreen(
                icon = if (state.expired) Icons.Default.TimerOff else Icons.Default.Groups,
                iconTint = UniPass.Primary, circleColor = UniPass.Chip,
                title = if (state.expired) "La inscripción expiró" else "Inscripción cerrada",
                subtitle = "${state.course.name}\nSe incorporaron ${state.enrolledCount} estudiante(s) en esta ventana.",
                primaryText = "Entendido", onPrimary = onDismiss
            )

            is EnrollmentSessionUiState.Error -> StatusScreen(
                icon = Icons.Default.ErrorOutline, iconTint = UniPass.Red, circleColor = UniPass.RedSoft,
                title = "No se pudo abrir", subtitle = state.message,
                primaryText = "Entendido", onPrimary = onDismiss
            )

            EnrollmentSessionUiState.Hidden -> Unit
        }
    }
}

@Composable
private fun ActiveSession(state: EnrollmentSessionUiState.Active, onClose: () -> Unit, onDismiss: () -> Unit) {
    val almostExpired = state.secondsToNextCode <= 5
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Pill("Sesión activa · ${state.course.room}", UniPass.Chip, UniPass.Navy, dot = true)
        Text("Código de acceso", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
        Text(state.course.name, fontSize = 16.sp, color = UniPass.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(UniPass.Surface)
        ) {
            // Barra superior: tiempo que le queda al código vigente.
            Box(Modifier.fillMaxWidth().height(5.dp).background(UniPass.Chip)) {
                Box(
                    Modifier
                        .fillMaxWidth(state.stepFractionLeft.coerceIn(0f, 1f))
                        .height(5.dp)
                        .background(if (almostExpired) UniPass.Red else UniPass.Primary)
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(UniPass.Soft)
                        .padding(16.dp)
                ) {
                    QrCode(state.qrPayload, Modifier.size(210.dp))
                }
                Text("CÓDIGO MANUAL", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = UniPass.Muted, letterSpacing = 1.sp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(UniPass.Soft)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        state.code.toList().joinToString(" "),
                        fontSize = 34.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy, letterSpacing = 3.sp,
                        modifier = Modifier.semantics { contentDescription = "Código ${state.code.toList().joinToString(" ")}" }
                    )
                }
                Pill(
                    "Cambia en ${state.secondsToNextCode} s",
                    if (almostExpired) UniPass.RedSoft else UniPass.Chip,
                    if (almostExpired) UniPass.Red else UniPass.Primary,
                    dot = true
                )
            }
        }

        Text("El código se actualiza automáticamente.", color = UniPass.Muted, fontSize = 14.sp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(UniPass.Surface)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Groups, null, tint = UniPass.Primary)
                Text("  ${state.enrolledCount} incorporados", fontWeight = FontWeight.SemiBold, color = UniPass.Navy)
            }
            Text("Cierra en ${formatMinSec(state.sessionSecondsLeft)}", fontSize = 13.sp, color = UniPass.Muted)
        }
        com.unsa.idnp.incorporacion.ui.components.PrimaryButton("Cerrar inscripción", onClose, color = UniPass.PrimaryDark)
        TextLink("Salir", onDismiss, color = UniPass.Muted)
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
                    drawRoundRect(
                        color = UniPass.Navy,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell + 0.5f, cell + 0.5f),
                        cornerRadius = CornerRadius(cell * 0.12f)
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
    id = "c-idnp", code = "1703133", name = "Introducción al desarrollo de nuevas plataformas",
    type = "Teoría", group = "E", teacher = "Mg. Ernesto Suárez", semester = "2026-B",
    room = "Pabellón B • Laboratorio 302"
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActivePreview() = UniPassTheme {
    EnrollmentSessionContent(
        EnrollmentSessionUiState.Active(
            previewCourse, "K7M4QX", "unsa-curso://enroll?s=ab12cd34&c=K7M4QX",
            secondsToNextCode = 18, stepFractionLeft = 0.6f, sessionSecondsLeft = 612, enrolledCount = 7
        ), {}, {}
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ActiveAlmostExpiredPreview() = UniPassTheme {
    EnrollmentSessionContent(
        EnrollmentSessionUiState.Active(
            previewCourse, "R3T9WZ", "unsa-curso://enroll?s=ab12cd34&c=R3T9WZ",
            secondsToNextCode = 3, stepFractionLeft = 0.1f, sessionSecondsLeft = 45, enrolledCount = 21
        ), {}, {}
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun EndedPreview() = UniPassTheme {
    EnrollmentSessionContent(EnrollmentSessionUiState.Ended(previewCourse, 24, expired = false), {}, {})
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ErrorPreview() = UniPassTheme {
    EnrollmentSessionContent(
        EnrollmentSessionUiState.Error("No se pudo abrir la inscripción. Verifica tu conexión e intenta de nuevo."), {}, {}
    )
}
