package com.unsa.idnp.incorporacion.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.ui.theme.MyMutedForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryColor

/** Estado de una lista de cursos cargada desde el servidor. */
data class CoursesUiState(
    val courses: List<Course> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null
)

const val SERVER_ERROR_MESSAGE =
    "No se pudo conectar con el servidor. Revisa que esté encendido y que la dirección sea correcta."

/** Muestra carga o error con reintento. Devuelve true si ocupó la pantalla (no hay lista que mostrar). */
@Composable
fun CoursesStatus(state: CoursesUiState, onRetry: () -> Unit, modifier: Modifier = Modifier): Boolean {
    if (!state.loading && state.error == null) return false
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (state.loading) {
            CircularProgressIndicator(color = MyPrimaryColor)
        } else {
            Text(state.error.orEmpty(), textAlign = TextAlign.Center, color = MyMutedForegroundColor)
            Button(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) { Text("Reintentar") }
        }
    }
    return true
}
