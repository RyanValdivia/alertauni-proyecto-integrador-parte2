package com.erns.alertauni.screen.course

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CourseEnrollRequest
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import javax.inject.Inject

/** Filtra cursos matriculados por consulta de texto (sin tildes) y tipo de curso. */
internal fun filterEnrollments(
    enrollments: List<StudentEnrollment>,
    query: String,
    courseType: String?
): List<StudentEnrollment> {
    val q = normalizeSearchText(query.trim())
    return enrollments.filter { item ->
        val matchesType = courseType.isNullOrBlank() ||
            item.courseType.equals(courseType, ignoreCase = true)
        val matchesQuery = q.isEmpty() ||
            normalizeSearchText(item.courseCode).contains(q) ||
            normalizeSearchText(item.courseName).contains(q) ||
            normalizeSearchText("${item.firstname} ${item.surname}").contains(q) ||
            normalizeSearchText(item.email).contains(q) ||
            normalizeSearchText(item.semester).contains(q)
        matchesType && matchesQuery
    }.sortedWith(compareBy({ it.courseName.lowercase() }, { it.courseCode }))
}

private fun normalizeSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

@HiltViewModel
class CourseViewModel @Inject constructor(
    private val studentRepository: StudentRepository,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {
    private val TAG = "CourseViewModel"
    private val CO_TAG = "BG-Coroutines"

    // Estado independiente para carga, lista y errores de cursos matriculados
    sealed class CoursesUiState {
        object Loading : CoursesUiState()
        data class Success(val courses: List<StudentEnrollment>) : CoursesUiState()
        data class Error(val message: String) : CoursesUiState()
    }

    // Estado del diálogo de búsqueda y matrícula (Idle evita mostrar carga al abrir)
    sealed class CourseState {
        object Idle : CourseState()
        object Loading : CourseState()
        object Saved : CourseState()
        object UnSaved : CourseState()
        /** Emitido cuando findCourse no encuentra el código ingresado. */
        object CourseNotFound : CourseState()
    }

    private val _coursesUiState = MutableStateFlow<CoursesUiState>(CoursesUiState.Loading)
    val coursesUiState: StateFlow<CoursesUiState> = _coursesUiState.asStateFlow()

    private val _courseState = MutableStateFlow<CourseState>(CourseState.Idle)
    val courseState: StateFlow<CourseState> = _courseState.asStateFlow()

    private val _studentEnrollmentList = MutableStateFlow<List<StudentEnrollment>>(emptyList())
    val studentEnrollmentList: StateFlow<List<StudentEnrollment>> =
        _studentEnrollmentList.asStateFlow()

    // Consulta de búsqueda y filtro por tipo combinados reactivamente sobre la lista
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCourseType = MutableStateFlow<String?>(null)
    val selectedCourseType: StateFlow<String?> = _selectedCourseType.asStateFlow()

    // Tipos disponibles extraídos de los cursos matriculados; WhileSubscribed libera el flujo tras 5s sin vista
    val availableCourseTypes: StateFlow<List<String>> = _studentEnrollmentList
        .map { list -> list.map { it.courseType.trim() }.filter { it.isNotEmpty() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Lista filtrada observable por Compose; WhileSubscribed detiene la recolección al salir de la pantalla
    val filteredCourses: StateFlow<List<StudentEnrollment>> = combine(
        _studentEnrollmentList,
        _searchQuery,
        _selectedCourseType
    ) { list, query, type ->
        filterEnrollments(list, query, type)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _studentEnrollment = MutableStateFlow<StudentEnrollment?>(null)
    val studentEnrollment: StateFlow<StudentEnrollment?> =
        _studentEnrollment.asStateFlow()

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username.asStateFlow()

    init {
        loadUserInfo()
        refreshCourses()
    }

    private fun loadUserInfo() {
        viewModelScope.launch {
            // Lee nombre del usuario desde DataStore en Dispatchers.IO sin bloquear el hilo UI
            val fullName = withContext(Dispatchers.IO) {
                "${dataStoreHelper.getFirstname()} ${dataStoreHelper.getSurname()}".trim()
            }
            _username.value = fullName
        }
    }

    // Actualiza el texto de búsqueda en el ViewModel
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Alterna el filtro de tipo de curso (vuelve a Todos si se pulsa el mismo)
    fun setCourseTypeFilter(courseType: String?) {
        _selectedCourseType.value = if (_selectedCourseType.value == courseType) null else courseType
    }

    // Limpia búsqueda y filtro activos
    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCourseType.value = null
    }

    // Descarga cursos matriculados en Dispatchers.IO solo al abrir la vista o refrescar
    fun refreshCourses() {
        viewModelScope.launch {
            _coursesUiState.value = CoursesUiState.Loading
            val result = withContext(Dispatchers.IO) {
                studentRepository.getStudentEnrollment()
            }
            result.onSuccess { courses ->
                _studentEnrollmentList.value = courses
                _coursesUiState.value = CoursesUiState.Success(courses)
            }.onFailure { error ->
                Log.d(TAG, error.message.toString())
                _coursesUiState.value = CoursesUiState.Error(
                    error.message ?: "No se pudieron obtener tus cursos matriculados."
                )
            }
        }
    }

    // Op. 5: corrutinas ligadas al ViewModel. Un nuevo codigo (p. ej. otro QR escaneado)
    // cancela la busqueda anterior en vez de dejar varias consultas en paralelo.
    private var findJob: Job? = null

    fun findCourse(classCode: String) {
        findJob?.cancel()
        findJob = viewModelScope.launch {
            Log.d(CO_TAG, "findCourse($classCode) iniciado en ${Thread.currentThread().name}")
            // Resetear estado previo para que la UI limpie el error al nuevo intento
            _courseState.value = CourseState.Loading
            // La llamada de red va en IO; el resultado se publica en el StateFlow.
            val result = withContext(Dispatchers.IO) {
                Log.d(CO_TAG, "  consulta de red en ${Thread.currentThread().name}")
                studentRepository.findCourse(ClassCodeRequest(classCode = classCode))
            }
            result.onSuccess {
                Log.d(CO_TAG, "findCourse($classCode) OK -> ${it.courseName}")
                _studentEnrollment.value = it
                _courseState.value = CourseState.Idle
            }.onFailure {
                Log.d(TAG, it.message.toString())
                _studentEnrollment.value = null
                // Emitir estado de error visible para la UI
                _courseState.value = CourseState.CourseNotFound
            }
        }.also { job ->
            job.invokeOnCompletion { cause ->
                if (cause is CancellationException) Log.d(CO_TAG, "findCourse($classCode) CANCELADO")
            }
        }
    }

    // Al destruir el ViewModel, viewModelScope cancela automáticamente todas sus corrutinas activas
    override fun onCleared() {
        Log.d(CO_TAG, "CourseViewModel destruido: viewModelScope cancela sus corrutinas")
        super.onCleared()
    }

    fun clearEnrollment() {
        // Cancela búsqueda en curso si se cierra o reinicia el diálogo
        findJob?.cancel()
        _studentEnrollment.value = null
        _courseState.value = CourseState.Idle
    }

    // Restaura estado Idle tras mostrar el Snackbar de confirmación
    fun resetCourseState() {
        _courseState.value = CourseState.Idle
    }

    fun courseEnroll(courseCatalogId: String) {
        viewModelScope.launch {
            _courseState.value = CourseState.Loading
            // Ejecuta la matrícula en Dispatchers.IO y refresca la lista al completarse
            val result = withContext(Dispatchers.IO) {
                studentRepository.courseEnroll(CourseEnrollRequest(courseCatalogId = courseCatalogId))
            }
            result.onSuccess {
                Log.d(TAG, "Created " + it.created)
                refreshCourses()
                _studentEnrollment.value = null
                _courseState.value = CourseState.Saved
            }.onFailure {
                Log.d(TAG, it.message.toString())
                _courseState.value = CourseState.UnSaved
            }
        }
    }
}