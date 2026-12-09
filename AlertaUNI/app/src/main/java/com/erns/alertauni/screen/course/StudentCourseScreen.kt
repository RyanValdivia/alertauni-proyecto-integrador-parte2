package com.erns.alertauni.screen.course

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.ui.theme.MyBackgroundColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor


@Composable
fun StudentCourseScreen(
    viewModel: CourseViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState,
    onFabActionReady: (() -> Unit) -> Unit,
    onViewCourseAnnouncements: (String) -> Unit = {},
    accountMenu: @Composable () -> Unit = {}
) {
    // Observa estados reactivos del ViewModel en lugar de duplicarlos en estados locales
    val coursesUiState by viewModel.coursesUiState.collectAsState()
    val allCourses by viewModel.studentEnrollmentList.collectAsState()
    val filteredCourses by viewModel.filteredCourses.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCourseType by viewModel.selectedCourseType.collectAsState()
    val availableCourseTypes by viewModel.availableCourseTypes.collectAsState()
    val courseStateValue by viewModel.courseState.collectAsState()
    val studentEnrollment by viewModel.studentEnrollment.collectAsState()
    val username by viewModel.username.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    // Almacena el curso seleccionado para mostrar su ficha detallada
    var selectedCourse by remember { mutableStateOf<StudentEnrollment?>(null) }

    // Avisa al usuario por Snackbar si falla la actualización cuando ya hay cursos en pantalla
    LaunchedEffect(coursesUiState) {
        if (coursesUiState is CourseViewModel.CoursesUiState.Error && allCourses.isNotEmpty()) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("No se pudo actualizar la lista de cursos")
        }
    }

    // Reacciona a eventos puntuales del diálogo de matrícula sin bloquear la composición
    LaunchedEffect(courseStateValue) {
        when (courseStateValue) {
            is CourseViewModel.CourseState.Saved -> {
                showAddDialog = false
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Curso registrado correctamente")
                viewModel.resetCourseState()
            }
            is CourseViewModel.CourseState.UnSaved -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("No se pudo registrar el curso")
            }
            else -> Unit
        }
    }

    val onClickFloatingActionButton: () -> Unit = {
        viewModel.clearEnrollment()
        showAddDialog = true
    }

    // SideEffect sincroniza el callback del FAB del Scaffold padre tras cada composición exitosa
    SideEffect {
        onFabActionReady(onClickFloatingActionButton)
    }

    // DisposableEffect limpia la referencia del FAB al salir de la pantalla de cursos
    DisposableEffect(Unit) {
        onDispose { onFabActionReady({}) }
    }

    if (showAddDialog) {
        AddCourseDialog(
            studentEnrollment = studentEnrollment,
            courseState = courseStateValue,
            onDismiss = {
                showAddDialog = false
                viewModel.clearEnrollment()
            },
            onClickFindCourse = { searchCode -> viewModel.findCourse(searchCode) },
            onClickCourseEnroll = { catalogId -> viewModel.courseEnroll(catalogId) }
        )
    }

    // Muestra diálogo con el detalle completo del curso seleccionado
    selectedCourse?.let { course ->
        CourseDetailDialog(
            enrollment = course,
            onDismiss = { selectedCourse = null },
            onViewAnnouncements = {
                selectedCourse = null
                onViewCourseAnnouncements(course.courseCode)
            }
        )
    }

    StudentCourseScreenLayout(
        username = username.ifBlank { "Estudiante" },
        title = "Mis Cursos",
        uiState = coursesUiState,
        totalCount = allCourses.size,
        filteredCourses = filteredCourses,
        searchQuery = searchQuery,
        selectedCourseType = selectedCourseType,
        availableCourseTypes = availableCourseTypes,
        onSearchQueryChange = viewModel::setSearchQuery,
        onToggleCourseType = viewModel::setCourseTypeFilter,
        onClearFilters = viewModel::clearFilters,
        onRefresh = viewModel::refreshCourses,
        onCourseClick = { selectedCourse = it },
        accountMenu = accountMenu
    )
}

@Composable
fun StudentCourseScreenLayout(
    username: String,
    title: String,
    uiState: CourseViewModel.CoursesUiState,
    totalCount: Int,
    filteredCourses: List<StudentEnrollment>,
    searchQuery: String,
    selectedCourseType: String?,
    availableCourseTypes: List<String>,
    onSearchQueryChange: (String) -> Unit,
    onToggleCourseType: (String) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onCourseClick: (StudentEnrollment) -> Unit,
    accountMenu: @Composable () -> Unit = {}
) {
    var searchOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MyBackgroundColor)
    ) {
        CoursesHeader(
            username = username,
            title = title,
            searchQuery = searchQuery,
            searchOpen = searchOpen,
            isLoading = uiState is CourseViewModel.CoursesUiState.Loading,
            onOpenSearch = { searchOpen = true },
            onCloseSearch = {
                searchOpen = false
                onSearchQueryChange("")
            },
            onSearchQueryChange = onSearchQueryChange,
            onRefresh = onRefresh,
            accountMenu = accountMenu
        )

        // Renderiza la pantalla según el estado de carga, error o éxito de los cursos
        when (uiState) {
            is CourseViewModel.CoursesUiState.Loading -> {
                if (totalCount == 0) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MyPrimaryColor)
                            Text(
                                text = "Cargando cursos registrados...",
                                color = MyMutedForegroundColor,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    CoursesContent(
                        totalCount = totalCount,
                        filteredCourses = filteredCourses,
                        searchQuery = searchQuery,
                        selectedCourseType = selectedCourseType,
                        availableCourseTypes = availableCourseTypes,
                        onToggleCourseType = onToggleCourseType,
                        onClearFilters = onClearFilters,
                        onCourseClick = onCourseClick
                    )
                }
            }

            is CourseViewModel.CoursesUiState.Error -> {
                if (totalCount == 0) {
                    CoursesErrorState(
                        message = uiState.message,
                        onRetry = onRefresh
                    )
                } else {
                    CoursesContent(
                        totalCount = totalCount,
                        filteredCourses = filteredCourses,
                        searchQuery = searchQuery,
                        selectedCourseType = selectedCourseType,
                        availableCourseTypes = availableCourseTypes,
                        onToggleCourseType = onToggleCourseType,
                        onClearFilters = onClearFilters,
                        onCourseClick = onCourseClick
                    )
                }
            }

            is CourseViewModel.CoursesUiState.Success -> {
                CoursesContent(
                    totalCount = totalCount,
                    filteredCourses = filteredCourses,
                    searchQuery = searchQuery,
                    selectedCourseType = selectedCourseType,
                    availableCourseTypes = availableCourseTypes,
                    onToggleCourseType = onToggleCourseType,
                    onClearFilters = onClearFilters,
                    onCourseClick = onCourseClick
                )
            }
        }
    }
}

// Cabecera con usuario, título, actualización manual y barra de búsqueda desplegable
@Composable
private fun CoursesHeader(
    username: String,
    title: String,
    searchQuery: String,
    searchOpen: Boolean,
    isLoading: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    accountMenu: @Composable () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(MyPrimaryColor)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (searchOpen) {
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Buscar por código, curso o docente...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterStart),
                shape = RoundedCornerShape(10.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MySurfaceColor,
                    unfocusedContainerColor = MySurfaceColor,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                trailingIcon = {
                    IconButton(onClick = {
                        if (searchQuery.isNotEmpty()) onSearchQueryChange("") else onCloseSearch()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar búsqueda")
                    }
                }
            )
        } else {
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
                Text(
                    text = username,
                    color = MySecondaryColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    color = MyPrimaryForegroundColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            }
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualizar cursos",
                        tint = MyPrimaryForegroundColor
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar cursos",
                        tint = MyPrimaryForegroundColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                // Menú discreto de cuenta/cerrar sesión integrado en la cabecera
                accountMenu()
            }
        }
    }
}

// Cuerpo principal con conteo, chips por tipo, estados vacíos y lista LazyColumn
@Composable
private fun CoursesContent(
    totalCount: Int,
    filteredCourses: List<StudentEnrollment>,
    searchQuery: String,
    selectedCourseType: String?,
    availableCourseTypes: List<String>,
    onToggleCourseType: (String) -> Unit,
    onClearFilters: () -> Unit,
    onCourseClick: (StudentEnrollment) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (totalCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val summary = if (searchQuery.isBlank() && selectedCourseType == null) {
                    "$totalCount ${if (totalCount == 1) "curso registrado" else "cursos registrados"}"
                } else {
                    "${filteredCourses.size} de $totalCount cursos"
                }
                Text(
                    text = summary,
                    color = MyMutedForegroundColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                if (searchQuery.isNotBlank() || selectedCourseType != null) {
                    TextButton(onClick = onClearFilters) {
                        Text("Limpiar filtros", fontSize = 12.sp, color = MyPrimaryColor)
                    }
                }
            }

            if (availableCourseTypes.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCourseTypes.forEach { type ->
                        FilterChip(
                            selected = selectedCourseType == type,
                            onClick = { onToggleCourseType(type) },
                            label = { Text(type) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MyPrimaryColor,
                                selectedLabelColor = MyPrimaryForegroundColor
                            )
                        )
                    }
                }
            }
        }

        if (totalCount == 0) {
            EmptyCoursesState(
                title = "Sin cursos registrados",
                message = "Aún no estás matriculado en ningún curso. Toca el botón + para registrarte con el código o QR de tu docente."
            )
        } else if (filteredCourses.isEmpty()) {
            EmptyCoursesState(
                title = "Sin resultados",
                message = "No se encontraron cursos que coincidan con tu búsqueda.",
                actionLabel = "Limpiar filtros",
                onAction = onClearFilters
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredCourses, key = { it.course_catalog_id }) { studentEnrollment ->
                    StudentEnrollmentCard(
                        studentEnrollment = studentEnrollment,
                        onClick = { onCourseClick(studentEnrollment) }
                    )
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun EmptyCoursesState(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MyMutedForegroundColor.copy(alpha = 0.6f)
            )
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MyForegroundColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                fontSize = 14.sp,
                color = MyMutedForegroundColor,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel, color = MyPrimaryColor)
                }
            }
        }
    }
}

@Composable
private fun CoursesErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = "No se pudieron cargar tus cursos",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MyForegroundColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                fontSize = 13.sp,
                color = MyMutedForegroundColor,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor)
            ) {
                Text("Reintentar", color = MyPrimaryForegroundColor)
            }
        }
    }
}

// Tarjeta de curso matriculado con código, semestre, tipo, grupo y datos del docente
@Composable
fun StudentEnrollmentCard(
    studentEnrollment: StudentEnrollment,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MyPrimaryColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = studentEnrollment.courseCode,
                        color = MyPrimaryColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (studentEnrollment.semester.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MyMutedColor
                    ) {
                        Text(
                            text = "Semestre ${studentEnrollment.semester}",
                            color = MyMutedForegroundColor,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = studentEnrollment.courseName,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MyForegroundColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "Tipo ${studentEnrollment.courseType} · Grupo ${studentEnrollment.groupType}",
                color = MyMutedForegroundColor,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MyMutedColor
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MyMutedForegroundColor
                )
                Text(
                    text = "${studentEnrollment.firstname} ${studentEnrollment.surname}".trim(),
                    color = MyForegroundColor,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MyMutedForegroundColor
                )
                Text(
                    text = studentEnrollment.email,
                    color = MyMutedForegroundColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// Diálogo de detalle del curso con acceso directo a los anuncios de ese curso
@Composable
private fun CourseDetailDialog(
    enrollment: StudentEnrollment,
    onDismiss: () -> Unit,
    onViewAnnouncements: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MySurfaceColor,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = enrollment.courseCode,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MyPrimaryColor
                )
                Text(
                    text = enrollment.courseName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MyForegroundColor
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Semestre", enrollment.semester.ifBlank { "No especificado" })
                DetailRow("Tipo", enrollment.courseType)
                DetailRow("Grupo", enrollment.groupType)
                DetailRow("Docente", "${enrollment.firstname} ${enrollment.surname}".trim())
                DetailRow("Correo", enrollment.email)
            }
        },
        confirmButton = {
            Button(
                onClick = onViewAnnouncements,
                colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor)
            ) {
                Text("Ver anuncios", color = MyPrimaryForegroundColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = MyMutedForegroundColor)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MyMutedForegroundColor,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            color = MyForegroundColor,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End
        )
    }
}
