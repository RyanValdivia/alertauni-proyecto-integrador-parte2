package com.erns.alertauni.screen.contact

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.screen.common.UserInitialCircle
import com.erns.alertauni.ui.theme.MyBackgroundColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

// Modelo agrupado para mostrar cada docente una sola vez con todos sus cursos asignados
private data class TeacherContactItem(
    val fullName: String,
    val email: String,
    val courses: List<StudentEnrollment>
)

@Composable
fun StudentContactScreen(
    viewModel: ContactViewModel = hiltViewModel(),
    accountMenu: @Composable () -> Unit = {}
) {
    val enrollments by viewModel.studentEnrollmentList.collectAsState()
    val username by viewModel.username.collectAsState()
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Agrupa las matrículas del estudiante por correo de docente y filtra según la búsqueda
    val teachers = remember(enrollments, searchQuery) {
        val grouped = enrollments
            .groupBy { it.email.trim().lowercase() }
            .values
            .map { list ->
                val first = list.first()
                TeacherContactItem(
                    fullName = "${first.firstname} ${first.surname}".trim().ifBlank { "Docente" },
                    email = first.email,
                    courses = list
                )
            }
            .sortedBy { it.fullName.lowercase() }

        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) grouped
        else grouped.filter { item ->
            item.fullName.lowercase().contains(q) ||
                item.email.lowercase().contains(q) ||
                item.courses.any {
                    it.courseName.lowercase().contains(q) ||
                        it.courseCode.lowercase().contains(q)
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MyBackgroundColor)
    ) {
        StudentContactsHeader(
            username = username.ifBlank { "Estudiante" },
            searchQuery = searchQuery,
            searchOpen = searchOpen,
            onOpenSearch = { searchOpen = true },
            onCloseSearch = {
                searchOpen = false
                searchQuery = ""
            },
            onSearchQueryChange = { searchQuery = it },
            onRefresh = viewModel::getCourses,
            accountMenu = accountMenu
        )

        when {
            enrollments.isEmpty() -> {
                EmptyStudentContactsState(
                    title = "Sin contactos docentes",
                    message = "Cuando te registres en un curso desde la pestaña Cursos, verás aquí los datos de contacto de tus docentes."
                )
            }
            teachers.isEmpty() -> {
                EmptyStudentContactsState(
                    title = "Sin coincidencias",
                    message = "No se encontraron docentes para \"$searchQuery\".",
                    actionLabel = "Limpiar búsqueda",
                    onAction = { searchQuery = "" }
                )
            }
            else -> {
                Text(
                    text = "${teachers.size} ${if (teachers.size == 1) "docente" else "docentes"} de tus cursos",
                    color = MyMutedForegroundColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(teachers, key = { it.email }) { teacher ->
                        TeacherContactCard(teacher = teacher)
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun StudentContactsHeader(
    username: String,
    searchQuery: String,
    searchOpen: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    accountMenu: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(MyPrimaryColor)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
    ) {
        if (searchOpen) {
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Buscar docente o curso...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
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
                    text = "Contactos",
                    color = MyPrimaryForegroundColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            }
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualizar contactos",
                        tint = MyPrimaryForegroundColor
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar docente",
                        tint = MyPrimaryForegroundColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                accountMenu()
            }
        }
    }
}

@Composable
private fun TeacherContactCard(teacher: TeacherContactItem) {
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserInitialCircle(teacher.fullName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = teacher.fullName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MyForegroundColor
                    )
                    Text(
                        text = teacher.email,
                        fontSize = 13.sp,
                        color = MyMutedForegroundColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Abre el cliente de correo con la dirección del docente precargada
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:${teacher.email}")
                        putExtra(Intent.EXTRA_SUBJECT, "Consulta sobre el curso")
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        Toast.makeText(context, "No se encontró aplicación de correo", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = "Enviar correo",
                        tint = MyPrimaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Correo", color = MyPrimaryColor, fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalDivider(color = MyMutedColor)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                teacher.courses.forEach { course ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MyPrimaryColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = course.courseCode,
                                color = MyPrimaryColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${course.courseName} (Grupo ${course.groupType})",
                            fontSize = 13.sp,
                            color = MyForegroundColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStudentContactsState(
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
                imageVector = Icons.Default.Person,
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
