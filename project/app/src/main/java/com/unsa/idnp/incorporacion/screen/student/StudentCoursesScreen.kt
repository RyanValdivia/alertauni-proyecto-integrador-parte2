package com.unsa.idnp.incorporacion.screen.student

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unsa.idnp.incorporacion.AppViewModelProvider
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.screen.CoursesStatus
import com.unsa.idnp.incorporacion.screen.CoursesUiState
import com.unsa.idnp.incorporacion.screen.SERVER_ERROR_MESSAGE
import com.unsa.idnp.incorporacion.ui.components.LogoMark
import com.unsa.idnp.incorporacion.ui.components.TextLink
import com.unsa.idnp.incorporacion.ui.components.UniPassScreen
import com.unsa.idnp.incorporacion.ui.theme.UniPass
import com.unsa.idnp.incorporacion.ui.theme.UniPassTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StudentCoursesViewModel(private val repository: EnrollmentRepository) : ViewModel() {
    private val _state = MutableStateFlow(CoursesUiState())
    val state: StateFlow<CoursesUiState> = _state.asStateFlow()

    fun refresh() {
        _state.value = _state.value.copy(loading = _state.value.courses.isEmpty(), error = null)
        viewModelScope.launch {
            repository.getStudentCourses()
                .onSuccess { _state.value = CoursesUiState(courses = it, loading = false) }
                .onFailure { _state.value = CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE) }
        }
    }
}

/** Dashboard del estudiante (pantalla 12 del diseño): sus cursos y «Unirse con código». */
@Composable
fun StudentCoursesScreen(
    onBack: () -> Unit,
    onJoin: () -> Unit,
    viewModel: StudentCoursesViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsState()
    // Recarga al entrar: así aparece el curso recién inscrito al volver del flujo.
    LaunchedEffect(Unit) { viewModel.refresh() }
    StudentCoursesContent(state, onBack, onRetry = viewModel::refresh, onJoin = onJoin)
}

@Composable
private fun StudentCoursesContent(state: CoursesUiState, onBack: () -> Unit, onRetry: () -> Unit, onJoin: () -> Unit) {
    UniPassScreen {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoMark(36.dp)
                Text("  UniPass", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy, modifier = Modifier.weight(1f))
                TextLink("Inicio", onBack, color = UniPass.Muted)
            }
            if (CoursesStatus(state, onRetry, Modifier.weight(1f))) return@Column
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text("Tus cursos", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
                Text(
                    "Semestre 2026-B • ${state.courses.size} ${if (state.courses.size == 1) "curso inscrito" else "cursos inscritos"}",
                    color = UniPass.Muted, fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            if (state.courses.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Aún no estás en ningún curso.", color = UniPass.Muted)
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.courses) { CourseCard(it) }
                }
            }
            Box(
                Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(UniPass.Soft)
                    .clickable(onClick = onJoin)
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AddCircleOutline, null, tint = UniPass.Primary)
                    Text("  Unirse con código", color = UniPass.Primary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: Course) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(UniPass.Surface)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(UniPass.Chip),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.School, null, tint = UniPass.Primary) }
        Column(Modifier.padding(start = 14.dp)) {
            Text(course.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
            Text("${course.teacher} • Sec. ${course.group}", fontSize = 14.sp, color = UniPass.Muted)
            Text(course.room, fontSize = 13.sp, color = UniPass.Muted)
        }
    }
}

private val previewCourses = listOf(
    Course("c-idnp", "1703133", "Introducción al desarrollo de nuevas plataformas", "Teoría", "E", "Mg. Ernesto Suárez", "2026-B", "Pabellón B • Laboratorio 302"),
    Course("c-bd", "1702121", "Base de datos", "Teoría", "A", "Ing. Roberto Ortiz", "2026-B", "Pabellón A • Aula 204")
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun StudentCoursesPreview() = UniPassTheme {
    StudentCoursesContent(CoursesUiState(loading = false, courses = previewCourses), {}, {}, {})
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun StudentCoursesEmptyPreview() = UniPassTheme {
    StudentCoursesContent(CoursesUiState(loading = false), {}, {}, {})
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun StudentCoursesErrorPreview() = UniPassTheme {
    StudentCoursesContent(CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE), {}, {}, {})
}
