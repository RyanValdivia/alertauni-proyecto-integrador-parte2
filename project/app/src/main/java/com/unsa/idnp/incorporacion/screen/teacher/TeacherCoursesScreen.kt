package com.unsa.idnp.incorporacion.screen.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.unsa.idnp.incorporacion.ui.components.PrimaryButton
import com.unsa.idnp.incorporacion.ui.components.TextLink
import com.unsa.idnp.incorporacion.ui.components.UniPassScreen
import com.unsa.idnp.incorporacion.ui.theme.UniPass
import com.unsa.idnp.incorporacion.ui.theme.UniPassTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TeacherCoursesViewModel(private val repository: EnrollmentRepository) : ViewModel() {
    private val _state = MutableStateFlow(CoursesUiState())
    val state: StateFlow<CoursesUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = CoursesUiState(loading = true)
        viewModelScope.launch {
            repository.getTeacherCourses()
                .onSuccess { _state.value = CoursesUiState(courses = it, loading = false) }
                .onFailure { _state.value = CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE) }
        }
    }
}

/** Cursos del docente; desde cada tarjeta abre la ventana de inscripción (QR + código). */
@Composable
fun TeacherCoursesScreen(
    onBack: () -> Unit,
    viewModel: TeacherCoursesViewModel = viewModel(factory = AppViewModelProvider.Factory),
    sessionViewModel: EnrollmentSessionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsState()
    val sessionState by sessionViewModel.uiState.collectAsState()

    EnrollmentSessionDialog(
        state = sessionState,
        onClose = sessionViewModel::close,
        onDismiss = sessionViewModel::dismiss
    )
    TeacherCoursesContent(state, onBack, onRetry = viewModel::refresh, onOpenEnrollment = sessionViewModel::open)
}

@Composable
private fun TeacherCoursesContent(
    state: CoursesUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenEnrollment: (Course) -> Unit
) {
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
                Text("Mis cursos (docente)", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
                Text("Abre la inscripción para que tus estudiantes se unan.", color = UniPass.Muted, fontSize = 15.sp)
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.courses) { course -> TeacherCourseCard(course) { onOpenEnrollment(course) } }
            }
        }
    }
}

@Composable
private fun TeacherCourseCard(course: Course, onOpenEnrollment: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(UniPass.Surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(course.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy)
        Text("${course.code} • ${course.type} • Sec. ${course.group}", fontSize = 14.sp, color = UniPass.Muted)
        Text(course.room, fontSize = 13.sp, color = UniPass.Muted)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Abrir inscripción", onOpenEnrollment, icon = Icons.Default.QrCode2)
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun TeacherCoursesPreview() = UniPassTheme {
    TeacherCoursesContent(
        CoursesUiState(
            loading = false, courses = listOf(
                Course("c-idnp", "1703133", "Introducción al desarrollo de nuevas plataformas", "Teoría", "E", "Mg. Ernesto Suárez", "2026-B", "Pabellón B • Laboratorio 302"),
                Course("c-bd", "1702121", "Base de datos", "Teoría", "A", "Ing. Roberto Ortiz", "2026-B", "Pabellón A • Aula 204")
            )
        ), {}, {}, {}
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun TeacherCoursesErrorPreview() = UniPassTheme {
    TeacherCoursesContent(CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE), {}, {}, {})
}
