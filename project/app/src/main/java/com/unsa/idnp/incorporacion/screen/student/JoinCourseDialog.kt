package com.unsa.idnp.incorporacion.screen.student

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unsa.idnp.incorporacion.data.model.EnrollmentFailure
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.ui.theme.MyMutedForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MySurfaceColor

/**
 * Diálogo del estudiante para unirse a un curso: escanear el QR del docente o,
 * si no hay cámara / permiso, teclear el código alfanumérico. Es una vista sin
 * lógica: recibe [state] de [JoinCourseViewModel] y emite eventos.
 */
@Composable
fun JoinCourseDialog(
    state: JoinUiState,
    onSubmitCode: (String) -> Unit,
    onQrScanned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    val hasCamera = LocalContext.current.packageManager
        .hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    if (showScanner) {
        QrScannerDialog(
            onDismiss = { showScanner = false },
            onQrCodeScanned = {
                showScanner = false
                onQrScanned(it)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MySurfaceColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state is JoinUiState.Success) "¡Listo!" else "Unirme a un curso",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MyPrimaryColor
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = MyMutedForegroundColor)
                }
            }
        },
        text = {
            if (state is JoinUiState.Success) {
                SuccessContent(state.course)
            } else {
                FormContent(
                    state = state,
                    code = code,
                    hasCamera = hasCamera,
                    onCodeChange = { code = it.filter(Char::isLetterOrDigit).uppercase().take(EnrollmentCodeGenerator.CODE_LENGTH) },
                    onScan = { showScanner = true },
                    onSubmit = { onSubmitCode(code) }
                )
            }
        },
        confirmButton = {
            if (state is JoinUiState.Success) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                    shape = RoundedCornerShape(6.dp)
                ) { Text("Ver mis cursos", fontWeight = FontWeight.SemiBold, color = MyPrimaryForegroundColor) }
            } else {
                val busy = state is JoinUiState.Verifying || state is JoinUiState.LockedOut
                Button(
                    onClick = { onSubmitCode(code) },
                    enabled = !busy && code.length == EnrollmentCodeGenerator.CODE_LENGTH,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                    shape = RoundedCornerShape(6.dp)
                ) { Text("Unirme", fontWeight = FontWeight.SemiBold, color = MyPrimaryForegroundColor) }
            }
        }
    )
}

@Composable
private fun FormContent(
    state: JoinUiState,
    code: String,
    hasCamera: Boolean,
    onCodeChange: (String) -> Unit,
    onScan: () -> Unit,
    onSubmit: () -> Unit
) {
    val busy = state is JoinUiState.Verifying || state is JoinUiState.LockedOut
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hasCamera) {
            OutlinedButton(
                onClick = onScan,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MyPrimaryColor)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Escanear QR del docente", fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f))
                Text("  o ingresa el código  ", fontSize = 12.sp, color = MyMutedForegroundColor)
                HorizontalDivider(Modifier.weight(1f))
            }
        } else {
            Text(
                "Tu dispositivo no tiene cámara. Ingresa el código que muestra tu docente.",
                fontSize = 13.sp,
                color = MyMutedForegroundColor
            )
        }

        val failure = (state as? JoinUiState.Failed)?.failure
        OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            singleLine = true,
            isError = failure is EnrollmentFailure.InvalidCode || failure is EnrollmentFailure.CodeExpired,
            placeholder = { Text("Código de 6 caracteres") },
            textStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { if (!busy) onSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MyPrimaryColor,
                unfocusedBorderColor = MyMutedForegroundColor,
                errorBorderColor = MaterialTheme.colorScheme.error
            )
        )

        when (state) {
            JoinUiState.Verifying -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MyPrimaryColor)
                Text("Verificando código…", fontSize = 13.sp, color = MyMutedForegroundColor)
            }

            is JoinUiState.LockedOut -> MessageBlock(
                "Demasiados intentos",
                "Espera ${state.secondsLeft} s antes de volver a intentar."
            )

            is JoinUiState.Failed -> failureMessage(state.failure).let { (t, b) -> MessageBlock(t, b) }
            else -> Unit
        }
    }
}

@Composable
private fun MessageBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
        Text(body, fontSize = 13.sp, color = MyMutedForegroundColor)
    }
}

internal fun failureMessage(failure: EnrollmentFailure): Pair<String, String> = when (failure) {
    EnrollmentFailure.InvalidCode ->
        "Código inválido" to "Revisa que esté bien escrito e inténtalo de nuevo."
    EnrollmentFailure.InvalidQr ->
        "Este QR no es de inscripción" to "Escanea el QR que muestra tu docente."
    EnrollmentFailure.CodeExpired ->
        "El código expiró" to "Los códigos cambian cada ${EnrollmentCodeGenerator.STEP_SECONDS} s. Usa el que se muestra ahora."
    EnrollmentFailure.SessionClosed ->
        "Inscripción cerrada" to "Tu docente cerró la inscripción. Pídele que la abra de nuevo."
    EnrollmentFailure.SessionExpired ->
        "Inscripción expirada" to "La ventana de inscripción terminó. Pídele a tu docente que la abra de nuevo."
    EnrollmentFailure.AlreadyEnrolled ->
        "Ya estás inscrito" to "Este curso ya aparece en tu lista."
    is EnrollmentFailure.TooManyAttempts ->
        "Demasiados intentos" to "Espera ${failure.retryAfterSeconds} s antes de volver a intentar."
    is EnrollmentFailure.Unexpected ->
        "No se pudo completar" to "Ocurrió un error. Verifica tu conexión e intenta de nuevo."
}

@Composable
private fun SuccessContent(course: Course) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            Icons.Default.CheckCircle, contentDescription = null,
            tint = MyPrimaryColor, modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text("Te uniste al curso", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(course.code, color = MyMutedForegroundColor, fontWeight = FontWeight.SemiBold)
        Text(
            course.name.uppercase(), color = MyMutedForegroundColor,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
        )
        Text("Tipo ${course.type} · Grupo ${course.group}", color = MyMutedForegroundColor)
        Text("${course.teacher}", color = MyMutedForegroundColor)
    }
}

// ───────────────────────────── Previews ─────────────────────────────

private val previewCourse = Course(
    id = "c-idnp", code = "1703133",
    name = "Introducción al desarrollo de nuevas plataformas",
    type = "Teoría", group = "E", teacher = "Ernesto Suárez"
)

@Preview(showBackground = true) @Composable
private fun IdlePreview() = JoinCourseDialog(JoinUiState.Idle, {}, {}, {})

@Preview(showBackground = true) @Composable
private fun VerifyingPreview() = JoinCourseDialog(JoinUiState.Verifying, {}, {}, {})

@Preview(showBackground = true) @Composable
private fun SuccessPreview() = JoinCourseDialog(JoinUiState.Success(previewCourse), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun InvalidPreview() =
    JoinCourseDialog(JoinUiState.Failed(EnrollmentFailure.InvalidCode), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun ExpiredCodePreview() =
    JoinCourseDialog(JoinUiState.Failed(EnrollmentFailure.CodeExpired), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun AlreadyEnrolledPreview() =
    JoinCourseDialog(JoinUiState.Failed(EnrollmentFailure.AlreadyEnrolled), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun ClosedPreview() =
    JoinCourseDialog(JoinUiState.Failed(EnrollmentFailure.SessionClosed), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun ErrorPreview() =
    JoinCourseDialog(JoinUiState.Failed(EnrollmentFailure.Unexpected("timeout")), {}, {}, {})

@Preview(showBackground = true) @Composable
private fun LockedPreview() = JoinCourseDialog(JoinUiState.LockedOut(22), {}, {}, {})
