package com.unsa.idnp.incorporacion.screen.role

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unsa.idnp.incorporacion.AppViewModelProvider
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.data.ServerSettings
import com.unsa.idnp.incorporacion.ui.theme.IncorporacionTheme
import com.unsa.idnp.incorporacion.ui.theme.MyMutedForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ConnectionStatus { Unknown, Checking, Ok, Failed }

/** Dirección del servidor y comprobación de conexión (cada dispositivo guarda la suya). */
class ConnectionViewModel(
    private val settings: ServerSettings,
    private val repository: EnrollmentRepository
) : ViewModel() {
    private val _url = MutableStateFlow(settings.baseUrl)
    val url: StateFlow<String> = _url.asStateFlow()
    private val _status = MutableStateFlow(ConnectionStatus.Unknown)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    init {
        test()
    }

    fun onUrlChange(value: String) {
        _url.value = value
        _status.value = ConnectionStatus.Unknown
    }

    fun test() {
        settings.baseUrl = _url.value
        _url.value = settings.baseUrl
        _status.value = ConnectionStatus.Checking
        viewModelScope.launch {
            _status.value = if (repository.ping()) ConnectionStatus.Ok else ConnectionStatus.Failed
        }
    }
}

/** Entrada del prototipo: sin login, se elige el rol y se apunta al servidor compartido. */
@Composable
fun RoleSelectionScreen(
    onTeacher: () -> Unit,
    onStudent: () -> Unit,
    viewModel: ConnectionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val url by viewModel.url.collectAsState()
    val status by viewModel.status.collectAsState()
    RoleSelectionContent(url, status, viewModel::onUrlChange, viewModel::test, onTeacher, onStudent)
}

@Composable
private fun RoleSelectionContent(
    url: String,
    status: ConnectionStatus,
    onUrlChange: (String) -> Unit,
    onTest: () -> Unit,
    onTeacher: () -> Unit,
    onStudent: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Incorporación a un curso", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MyPrimaryColor)
        Spacer(Modifier.height(8.dp))
        Text("Elige tu rol en este dispositivo.", textAlign = TextAlign.Center, color = MyMutedForegroundColor)
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onTeacher,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
            shape = RoundedCornerShape(6.dp)
        ) { Text("Soy docente", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onStudent,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MyPrimaryColor),
            shape = RoundedCornerShape(6.dp)
        ) { Text("Soy estudiante", fontWeight = FontWeight.SemiBold) }

        Spacer(Modifier.height(40.dp))
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            label = { Text("Dirección del servidor") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val (label, color) = when (status) {
                ConnectionStatus.Ok -> "● Conectado" to Color(0xFF15803D)
                ConnectionStatus.Failed -> "● Sin conexión" to MaterialTheme.colorScheme.error
                ConnectionStatus.Checking -> "Comprobando…" to MyMutedForegroundColor
                ConnectionStatus.Unknown -> "" to MyMutedForegroundColor
            }
            Text(label, color = color, fontSize = 13.sp)
            TextButton(onClick = onTest) { Text("Probar conexión") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RolePreview() = IncorporacionTheme {
    RoleSelectionContent("http://10.0.2.2:8080", ConnectionStatus.Ok, {}, {}, {}, {})
}

@Preview(showBackground = true)
@Composable
private fun RoleOfflinePreview() = IncorporacionTheme {
    RoleSelectionContent("http://192.168.1.50:8080", ConnectionStatus.Failed, {}, {}, {}, {})
}
