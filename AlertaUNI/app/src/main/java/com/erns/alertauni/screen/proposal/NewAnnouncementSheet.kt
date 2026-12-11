package com.erns.alertauni.screen.proposal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.TPSerif

enum class Audience { COURSE, STUDENT }

private const val AUTOSAVE_DELAY_MS = 700L

private val SheetTitleColor = Color(0xFF172B5E)
private val SectionLabelColor = Color(0xFF334155)
private val FieldLabelColor = Color(0xFF64748B)
private val FieldBackgroundColor = Color(0xFFF8FAFC)
private val FieldBorderColor = Color(0xFFCBD5E1)
private val InputTextColor = Color(0xFF0F172A)
private val PlaceholderColor = Color(0xFF64748B)
private val AccentBlue = Color(0xFF1D4ED8)
private val SelectedPillBg = Color(0xFFE8EEFF)
private val CloseButtonBg = Color(0xFFF1F5F9)

val PRIORITIES = listOf("high" to "Alta", "medium" to "Media", "low" to "Baja")

fun priorityColor(p: String): Color = when (p) {
    "high" -> Color(0xFFD32F2F)
    "low" -> Color(0xFF2E7D32)
    else -> Color(0xFFF59E0B)
}

fun priorityLabel(p: String): String = PRIORITIES.firstOrNull { it.first == p }?.second ?: "Media"

private data class PriorityChipPalette(
    val container: Color,
    val selectedContainer: Color,
    val border: Color,
    val selectedBorder: Color,
    val content: Color
)

private fun priorityChipPalette(key: String): PriorityChipPalette = when (key) {
    "high" -> PriorityChipPalette(
        container = Color(0xFFFEF2F2),
        selectedContainer = Color(0xFFFEE2E2),
        border = Color(0xFFFECACA),
        selectedBorder = Color(0xFFEF4444),
        content = Color(0xFFB91C1C)
    )
    "low" -> PriorityChipPalette(
        container = Color(0xFFECFDF5),
        selectedContainer = Color(0xFFD1FAE5),
        border = Color(0xFFA7F3D0),
        selectedBorder = Color(0xFF10B981),
        content = Color(0xFF15803D)
    )
    else -> PriorityChipPalette(
        container = Color(0xFFFFFBEB),
        selectedContainer = Color(0xFFFEF3C7),
        border = Color(0xFFFDE68A),
        selectedBorder = Color(0xFFF59E0B),
        content = Color(0xFFB45309)
    )
}

/** Chips de prioridad (seleccion unica, color + texto). Reutilizado por A, B y C. */
@Composable
fun PriorityChips(selected: String, onSelect: (String) -> Unit) {
    Column {
        Text("Prioridad", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = SectionLabelColor)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            PRIORITIES.forEach { (key, label) ->
                val isSelected = selected == key
                val palette = priorityChipPalette(key)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) palette.selectedContainer else palette.container,
                    border = BorderStroke(1.dp, if (isSelected) palette.selectedBorder else palette.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelect(key) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = palette.content,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudiencePillOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) SelectedPillBg else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) AccentBlue else Color(0xFF1E293B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LabeledInputBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FieldBackgroundColor,
        border = BorderStroke(1.dp, FieldBorderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(text = label, fontSize = 12.sp, color = FieldLabelColor)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(8.dp))
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    textStyle = TextStyle(fontSize = 15.sp, color = InputTextColor),
                    cursorBrush = SolidColor(AccentBlue),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (value.isEmpty()) {
                            Text(text = placeholder, fontSize = 15.sp, color = PlaceholderColor)
                        }
                        innerTextField()
                    }
                )
            }
        }
    }
}

/**
 * Alternativa B (elegida): formulario unico con selector de audiencia.
 * La alternativa C reutiliza el mismo formulario con [lockedAudience] fijo (un formulario por accion).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewAnnouncementSheet(
    courses: List<CatalogCourseEntity>,
    loadStudents: (String) -> Unit,
    students: List<StudentEntity>,
    lockedAudience: Audience? = null,
    initialCourseId: String? = null,
    initialStudent: StudentEntity? = null,
    draft: com.erns.alertauni.data.model.DraftEntity? = null,
    /** Autoguardado (suspende hasta guardar y devuelve el id del borrador). */
    onSaveDraft: suspend (com.erns.alertauni.data.model.DraftEntity) -> Long = { 0L },
    /** Guardado al abandonar el formulario (no puede suspender: el formulario ya se esta cerrando). */
    onFlushDraft: (com.erns.alertauni.data.model.DraftEntity) -> Unit = {},
    onDeleteDraft: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    onPublishCourse: (CatalogCourseEntity, String, String, String, Boolean) -> Unit,
    onPublishStudent: (CatalogCourseEntity, StudentEntity, String, String, String, Boolean) -> Unit
) {
    val draftStudent = draft?.takeIf { it.audience == "STUDENT" && it.studentId != null }?.let {
        StudentEntity(it.courseId, it.studentId!!, "", it.studentFirstname.orEmpty(), it.studentSurname.orEmpty(), "")
    }
    val startStudent = draftStudent ?: initialStudent
    var course by remember { mutableStateOf(courses.firstOrNull { it.id == (draft?.courseId ?: initialCourseId) }) }
    var audience by remember {
        mutableStateOf(lockedAudience ?: if (draft?.audience == "STUDENT" || startStudent != null) Audience.STUDENT else Audience.COURSE)
    }
    var student by remember { mutableStateOf(startStudent) }
    var priority by remember { mutableStateOf(draft?.priority ?: "medium") }
    var allowComments by remember { mutableStateOf(draft?.allowComments ?: true) }
    var title by remember { mutableStateOf(draft?.title ?: "") }
    var content by remember { mutableStateOf(draft?.content ?: "") }
    var query by remember { mutableStateOf(startStudent?.let { "${it.firstname} ${it.surname}" } ?: "") }
    var courseMenu by remember { mutableStateOf(false) }

    val valid = course != null && title.isNotBlank() && content.isNotBlank() &&
            (audience == Audience.COURSE || student != null)

    // --- Parte 3, 3.2: borrador automatico. El borrador es el texto que el docente aun NO envio.
    var draftId by remember { mutableStateOf(draft?.id ?: 0L) }
    var published by remember { mutableStateOf(false) }
    var autosaveLabel by remember { mutableStateOf("") }
    fun snapshot() = listOf(course?.id, audience, student?.student_id, priority, title, content, allowComments).joinToString("|")
    var lastSaved by remember { mutableStateOf(if (draft != null) snapshot() else "") }
    fun currentDraft(): com.erns.alertauni.data.model.DraftEntity? =
        if (course == null || (title.isBlank() && content.isBlank())) null
        else com.erns.alertauni.data.model.DraftEntity(
            id = draftId, ownerKey = "", courseId = course!!.id,
            audience = if (audience == Audience.STUDENT) "STUDENT" else "COURSE",
            studentId = student?.student_id, studentFirstname = student?.firstname,
            studentSurname = student?.surname, priority = priority, title = title, content = content,
            allowComments = allowComments
        )

    // Debounce: LaunchedEffect se reinicia con cada cambio, asi solo guarda cuando el docente deja de escribir.
    LaunchedEffect(course, audience, student, priority, title, content, allowComments) {
        if (published) return@LaunchedEffect
        val d = currentDraft() ?: return@LaunchedEffect
        if (snapshot() == lastSaved) return@LaunchedEffect
        autosaveLabel = "Guardando borrador…"
        delay(AUTOSAVE_DELAY_MS)
        draftId = onSaveDraft(d)
        lastSaved = snapshot()
        autosaveLabel = "Borrador guardado automáticamente"
    }
    // Al salir (cerrar, deslizar o cambiar de pantalla) se guarda lo ultimo que se escribio.
    DisposableEffect(Unit) {
        onDispose {
            if (!published && snapshot() != lastSaved) currentDraft()?.let(onFlushDraft)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = Color(0xFF334155),
                width = 38.dp,
                height = 4.dp
            )
        }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (lockedAudience) {
                        Audience.COURSE -> "Anuncio al curso"
                        Audience.STUDENT -> "Mensaje a un estudiante"
                        null -> "Nuevo anuncio"
                    },
                    fontFamily = TPSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = SheetTitleColor
                )
                Surface(
                    shape = CircleShape,
                    color = CloseButtonBg,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = SectionLabelColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 1. Curso (al cambiarlo se reinicia el estudiante)
            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, FieldBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { courseMenu = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(22.dp)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text("Curso", fontSize = 12.sp, color = FieldLabelColor)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = course?.let { "${it.courseCode} · ${it.courseName}" } ?: "Seleccionar curso...",
                                fontSize = 15.sp,
                                color = if (course != null) InputTextColor else SectionLabelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF475569)
                        )
                    }
                }
                DropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                    courses.forEach {
                        DropdownMenuItem(
                            text = { Text("${it.courseCode} · ${it.courseName}") },
                            onClick = {
                                course = it; student = null; query = ""; courseMenu = false
                                loadStudents(it.id)
                            }
                        )
                    }
                }
            }

            // 2. Audiencia (solo en B; en C el formulario ya viene fijo)
            if (lockedAudience == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "¿Para quién?",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SectionLabelColor
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        border = BorderStroke(1.dp, FieldBorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AudiencePillOption(
                                text = "Todo el curso",
                                selected = audience == Audience.COURSE,
                                onClick = { audience = Audience.COURSE; student = null },
                                modifier = Modifier.weight(1f)
                            )
                            AudiencePillOption(
                                text = "Un estudiante",
                                selected = audience == Audience.STUDENT,
                                onClick = { audience = Audience.STUDENT },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Campo condicional: estudiante con busqueda, filtrado por curso
            AnimatedVisibility(visible = audience == Audience.STUDENT && course != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabeledInputBox(
                        label = "Estudiante",
                        value = query,
                        onValueChange = { query = it; student = null },
                        placeholder = "Buscar estudiante...",
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = FieldLabelColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    if (student == null) {
                        students.filter {
                            query.isBlank() || "${it.firstname} ${it.surname}".contains(query, ignoreCase = true)
                        }.forEach { s ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SelectedPillBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { student = s; query = "${s.firstname} ${s.surname}" }
                            ) {
                                Text(
                                    text = "${s.firstname} ${s.surname}",
                                    color = InputTextColor,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Titulo y contenido
            LabeledInputBox(
                label = "Título",
                value = title,
                onValueChange = { title = it },
                placeholder = "Escribe el título del anuncio...",
                singleLine = true
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LabeledInputBox(
                    label = "Contenido",
                    value = content,
                    onValueChange = { content = it.take(280) },
                    placeholder = "Escribe el contenido del anuncio...",
                    singleLine = false,
                    minLines = 4,
                    maxLines = 5,
                    modifier = Modifier.heightIn(min = 112.dp)
                )
                Text(
                    text = "${content.length} / 280",
                    fontSize = 12.sp,
                    color = FieldLabelColor,
                    modifier = Modifier.align(Alignment.End)
                )
            }

            // 5. Prioridad
            PriorityChips(priority) { priority = it }

            // 5b. Comentarios: el docente decide si los estudiantes podran comentar este anuncio
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Permitir comentarios", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = SectionLabelColor)
                    Text(
                        if (allowComments) "Los estudiantes podrán comentar" else "Comentarios desactivados",
                        fontSize = 12.sp, color = Color(0xFF64748B)
                    )
                }
                androidx.compose.material3.Switch(checked = allowComments, onCheckedChange = { allowComments = it })
            }

            // 6. Resumen de destinatario (ultima verificacion antes de enviar)
            course?.let { c ->
                val to = if (audience == Audience.COURSE) "a los estudiantes de ${c.courseCode}"
                else student?.let { "solo a: ${it.firstname} ${it.surname}" } ?: "— elija un estudiante —"
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (audience == Audience.STUDENT) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MyPrimaryColor,
                                modifier = Modifier.padding(end = 6.dp).size(18.dp)
                            )
                        }
                        Text("Se enviará $to", color = MyPrimaryColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }

            if (autosaveLabel.isNotEmpty()) {
                Text(autosaveLabel, color = FieldLabelColor, fontSize = 12.sp)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 24.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, FieldBorderColor),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF1E293B)
                    )
                ) {
                    Text("Cancelar", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                Button(
                    enabled = valid,
                    onClick = {
                        val c = course!!
                        // Ya no es borrador: pasa al buzon de salida (anuncio pendiente de envio).
                        published = true
                        if (draftId > 0) onDeleteDraft(draftId)
                        if (audience == Audience.COURSE) onPublishCourse(c, priority, title, content, allowComments)
                        else onPublishStudent(c, student!!, priority, title, content, allowComments)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentBlue,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFCBD5E1),
                        disabledContentColor = Color(0xFF94A3B8)
                    )
                ) {
                    Text("Publicar", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
    }
}
