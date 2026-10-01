package com.unsa.idnp.incorporacion.screen.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.unsa.idnp.incorporacion.ui.components.LogoMark
import com.unsa.idnp.incorporacion.ui.components.PrimaryButton
import com.unsa.idnp.incorporacion.ui.components.TextLink
import com.unsa.idnp.incorporacion.ui.components.UniPassScreen
import com.unsa.idnp.incorporacion.ui.theme.UniPass
import com.unsa.idnp.incorporacion.ui.theme.UniPassTheme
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

/** Pantalla 01 del diseño («Únete a tu curso») con accesos para docente, cursos y servidor. */
@Composable
fun WelcomeScreen(
    onContinue: () -> Unit,
    onMyCourses: () -> Unit,
    onTeacher: () -> Unit,
    viewModel: ConnectionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val url by viewModel.url.collectAsState()
    val status by viewModel.status.collectAsState()
    var showServer by remember { mutableStateOf(false) }

    if (showServer) {
        ServerDialog(url, status, viewModel::onUrlChange, viewModel::test) { showServer = false }
    }
    WelcomeContent(status, onContinue, onMyCourses, onTeacher, onServer = { showServer = true })
}

@Composable
private fun WelcomeContent(
    status: ConnectionStatus,
    onContinue: () -> Unit,
    onMyCourses: () -> Unit,
    onTeacher: () -> Unit,
    onServer: () -> Unit
) {
    UniPassScreen {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            LogoMark(96.dp)
            Spacer(Modifier.height(8.dp))
            Text("UniPass", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = UniPass.Primary)
            Spacer(Modifier.height(32.dp))
            Text("Únete a tu curso", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
            Spacer(Modifier.height(10.dp))
            Text(
                "Accede rápidamente con el código de tu docente.",
                fontSize = 17.sp, color = UniPass.Muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(32.dp))
            PrimaryButton("Continuar", onContinue)
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextLink("Mis cursos", onMyCourses)
                TextLink("Soy docente", onTeacher)
            }
            val (label, color) = when (status) {
                ConnectionStatus.Ok -> "● Servidor conectado" to UniPass.Green
                ConnectionStatus.Failed -> "● Sin conexión al servidor" to UniPass.Red
                ConnectionStatus.Checking -> "Comprobando servidor…" to UniPass.Muted
                ConnectionStatus.Unknown -> "Servidor" to UniPass.Muted
            }
            TextLink(label, onServer, color = color)
        }
    }
}

@Composable
private fun ServerDialog(
    url: String,
    status: ConnectionStatus,
    onUrlChange: (String) -> Unit,
    onTest: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Servidor", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Emulador: http://10.0.2.2:8080. Celular: http://IP-del-PC:8080 (misma red).",
                    fontSize = 13.sp, color = UniPass.Muted
                )
                OutlinedTextField(
                    value = url, onValueChange = onUrlChange, label = { Text("Dirección del servidor") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    when (status) {
                        ConnectionStatus.Ok -> "● Conectado"
                        ConnectionStatus.Failed -> "● Sin conexión"
                        ConnectionStatus.Checking -> "Comprobando…"
                        ConnectionStatus.Unknown -> ""
                    },
                    color = if (status == ConnectionStatus.Ok) UniPass.Green else UniPass.Red, fontSize = 13.sp
                )
            }
        },
        confirmButton = { TextButton(onClick = onTest) { Text("Probar conexión") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun WelcomePreview() = UniPassTheme { WelcomeContent(ConnectionStatus.Ok, {}, {}, {}, {}) }

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun WelcomeOfflinePreview() = UniPassTheme { WelcomeContent(ConnectionStatus.Failed, {}, {}, {}, {}) }
