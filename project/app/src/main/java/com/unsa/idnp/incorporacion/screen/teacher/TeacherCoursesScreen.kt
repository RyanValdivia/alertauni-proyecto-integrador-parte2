package com.unsa.idnp.incorporacion.screen.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.unsa.idnp.incorporacion.ui.theme.MyMutedForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryColor
import com.unsa.idnp.incorporacion.ui.theme.MyPrimaryForegroundColor
import com.unsa.idnp.incorporacion.ui.theme.MySurfaceColor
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeacherCoursesContent(
    state: CoursesUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenEnrollment: (Course) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis cursos (docente)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cambiar rol")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MyPrimaryColor,
                    titleContentColor = MyPrimaryForegroundColor,
                    navigationIconContentColor = MyPrimaryForegroundColor
                )
            )
        }
    ) { padding ->
        if (CoursesStatus(state, onRetry, Modifier.padding(padding))) return@Scaffold
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            items(state.courses) { course ->
                TeacherCourseCard(course, onOpenEnrollment = { onOpenEnrollment(course) })
            }
        }
    }
}

@Composable
private fun TeacherCourseCard(course: Course, onOpenEnrollment: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(course.code, fontSize = 18.sp, maxLines = 1, modifier = Modifier.weight(0.35f))
                Text(
                    course.name.uppercase(), fontSize = 18.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.65f)
                )
            }
            Text(
                "Tipo ${course.type} · Grupo ${course.group}",
                color = MyMutedForegroundColor, fontSize = 16.sp
            )
            Button(
                onClick = onOpenEnrollment,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                shape = RoundedCornerShape(6.dp)
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("  Abrir inscripción", fontWeight = FontWeight.SemiBold, color = MyPrimaryForegroundColor)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TeacherCoursesPreview() = TeacherCoursesContent(
    CoursesUiState(loading = false, courses = listOf(
        Course("c-idnp", "1703133", "Introducción al desarrollo de nuevas plataformas", "Teoría", "E", "Ernesto Suárez"),
        Course("c-bd", "1702121", "Base de datos", "Teoría", "A", "Ernesto Suárez")
    )), {}, {}, {}
)

@Preview(showBackground = true)
@Composable
private fun TeacherCoursesErrorPreview() = TeacherCoursesContent(
    CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE), {}, {}, {}
)
