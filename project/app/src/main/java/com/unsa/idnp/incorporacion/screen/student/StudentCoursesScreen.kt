package com.unsa.idnp.incorporacion.screen.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

class StudentCoursesViewModel(private val repository: EnrollmentRepository) : ViewModel() {
    private val _state = MutableStateFlow(CoursesUiState())
    val state: StateFlow<CoursesUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = _state.value.copy(loading = _state.value.courses.isEmpty(), error = null)
        viewModelScope.launch {
            repository.getStudentCourses()
                .onSuccess { _state.value = CoursesUiState(courses = it, loading = false) }
                .onFailure { _state.value = CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE) }
        }
    }
}

/** Cursos del estudiante; el «+» abre el diálogo para unirse con QR o código. */
@Composable
fun StudentCoursesScreen(
    onBack: () -> Unit,
    viewModel: StudentCoursesViewModel = viewModel(factory = AppViewModelProvider.Factory),
    joinViewModel: JoinCourseViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsState()
    val joinState by joinViewModel.uiState.collectAsState()
    var showJoin by rememberSaveable { mutableStateOf(false) }

    if (showJoin) {
        JoinCourseDialog(
            state = joinState,
            onSubmitCode = joinViewModel::submitCode,
            onQrScanned = joinViewModel::submitQr,
            onDismiss = {
                showJoin = false
                joinViewModel.reset()
            }
        )
    }
    // Tras unirse con éxito se recarga la lista desde el servidor.
    LaunchedEffect(joinState) {
        if (joinState is JoinUiState.Success) viewModel.refresh()
    }

    StudentCoursesContent(state, onBack, onRetry = viewModel::refresh, onJoin = { showJoin = true })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentCoursesContent(
    state: CoursesUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onJoin: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis cursos (estudiante)", fontWeight = FontWeight.Bold) },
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
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onJoin, containerColor = MyPrimaryColor) {
                Icon(Icons.Default.Add, contentDescription = "Unirme a un curso", tint = MyPrimaryForegroundColor)
            }
        }
    ) { padding ->
        if (CoursesStatus(state, onRetry, Modifier.padding(padding))) return@Scaffold
        if (state.courses.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Aún no estás en ningún curso. Pulsa «+» para unirte.", color = MyMutedForegroundColor)
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(state.courses) { StudentCourseCard(it) }
            }
        }
    }
}

@Composable
private fun StudentCourseCard(course: Course) {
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
            Text(course.code, fontSize = 18.sp)
            Text(course.name.uppercase(), fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Tipo ${course.type} · Grupo ${course.group}", color = MyMutedForegroundColor, fontSize = 16.sp)
            Text(course.teacher, color = MyMutedForegroundColor, fontSize = 16.sp)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StudentCoursesPreview() = StudentCoursesContent(
    CoursesUiState(loading = false, courses = listOf(Course("c-bd", "1702121", "Base de datos", "Teoría", "A", "Ernesto Suárez"))),
    {}, {}, {}
)

@Preview(showBackground = true)
@Composable
private fun StudentCoursesEmptyPreview() = StudentCoursesContent(CoursesUiState(loading = false), {}, {}, {})

@Preview(showBackground = true)
@Composable
private fun StudentCoursesErrorPreview() =
    StudentCoursesContent(CoursesUiState(loading = false, error = SERVER_ERROR_MESSAGE), {}, {}, {})
