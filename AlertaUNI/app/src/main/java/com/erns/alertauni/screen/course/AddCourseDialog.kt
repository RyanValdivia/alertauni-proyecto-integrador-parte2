package com.erns.alertauni.screen.course


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySurfaceColor


@Composable
fun AddCourseDialog(
    studentEnrollment: StudentEnrollment?,
    courseState: CourseViewModel.CourseState,
    onDismiss: () -> Unit,
    onClickFindCourse: (String) -> Unit,
    onClickCourseEnroll: (String) -> Unit
) {
    val professor = remember { mutableStateOf("") }
    professor.value = if (studentEnrollment != null) (studentEnrollment.firstname
            + " " + studentEnrollment.surname) else "Docente"

    val inputText = remember { mutableStateOf("") }
    // Controla la visibilidad del diálogo de escáner QR
    val showQrScanner = remember { mutableStateOf(false) }

    // Flags derivados para distinguir curso no encontrado, error de matrícula y carga
    val isNotFound = courseState is CourseViewModel.CourseState.CourseNotFound
    val isEnrollError = courseState is CourseViewModel.CourseState.UnSaved
    val isLoading = courseState is CourseViewModel.CourseState.Loading
    val isError = isNotFound || isEnrollError

    // Si el usuario abre el escáner QR mostramos QrScannerDialog
    if (showQrScanner.value) {
        QrScannerDialog(
            onDismiss = { showQrScanner.value = false },
            onQrCodeScanned = { scannedCode ->
                showQrScanner.value = false
                onClickFindCourse(scannedCode)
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
                    text = "Agregar Curso",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MyPrimaryColor
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = MyMutedForegroundColor
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // ── Campo de búsqueda manual + botón QR ──────────────────────
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = inputText.value,
                    onValueChange = { inputText.value = it },
                    placeholder = { Text("Código del curso...") },
                    singleLine = true,
                    isError = isError,
                    // Mensaje de error visible bajo el campo cuando el código no existe
                    supportingText = {
                        when {
                            isNotFound -> {
                                Text(
                                    text = "Código no encontrado. Verifica e intenta de nuevo.",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 12.sp
                                )
                            }
                            isEnrollError -> {
                                Text(
                                    text = "No se pudo completar el registro. Intenta de nuevo.",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MyPrimaryColor,
                        unfocusedBorderColor = MyMutedForegroundColor,
                        errorBorderColor = MaterialTheme.colorScheme.error
                    ),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Botón QR — abre el escáner de cámara
                            IconButton(
                                enabled = !isLoading,
                                onClick = { showQrScanner.value = true }
                            ) {
                                Icon(
                                    Icons.Default.QrCodeScanner,
                                    contentDescription = "Escanear QR",
                                    tint = MyPrimaryColor
                                )
                            }
                            // Botón de búsqueda manual
                            IconButton(
                                enabled = !isLoading,
                                onClick = {
                                    if (inputText.value.isNotBlank()) {
                                        onClickFindCourse(inputText.value.trim())
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Buscar curso",
                                    tint = Color.Gray
                                )
                            }
                        }
                    }
                )
                // Muestra indicador lineal mientras se busca o registra el curso
                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MyPrimaryColor
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))

                // ── Datos del curso encontrado ────────────────────────────────
                Text(
                    modifier = Modifier.padding(start = 2.dp),
                    text = studentEnrollment?.courseCode ?: "Código",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )
                Text(
                    modifier = Modifier.padding(start = 2.dp),
                    text = studentEnrollment?.courseName ?: "Curso",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )
                Text(
                    modifier = Modifier.padding(start = 2.dp),
                    text = "Tipo ${studentEnrollment?.courseType ?: ""}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )
                Text(
                    modifier = Modifier.padding(start = 2.dp),
                    text = "Grupo ${studentEnrollment?.groupType ?: ""}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )
                Text(
                    modifier = Modifier.padding(start = 2.dp),
                    text = professor.value,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MyPrimaryColor
                    )
                ) {
                    Text("Cancelar", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    // Evita registrar si no hay curso encontrado o hay una operación en curso
                    enabled = studentEnrollment != null && !isLoading,
                    onClick = {
                        if (studentEnrollment != null) {
                            onClickCourseEnroll(
                                studentEnrollment.course_catalog_id
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        "Registrarme",
                        fontWeight = FontWeight.SemiBold,
                        color = MyPrimaryForegroundColor
                    )
                }
            }
        },
        dismissButton = {}
    )
}
