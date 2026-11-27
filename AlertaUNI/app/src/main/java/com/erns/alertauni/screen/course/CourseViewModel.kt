package com.erns.alertauni.screen.course

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CourseCatalogEntity
import com.erns.alertauni.data.model.CourseEnrollRequest
import com.erns.alertauni.data.model.GoogleAccountRequest
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.repository.CourseRepository
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.screen.post.PostViewModel.PostState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class CourseViewModel @Inject constructor(
    private val studentRepository: StudentRepository,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {
    private val TAG = "CourseViewModel"
    private val CO_TAG = "BG-Coroutines"

    sealed class CourseState {
        object Loading : CourseState()
        object Saved : CourseState()
        object UnSaved : CourseState()
        /** Emitido cuando findCourse no encuentra el código ingresado. */
        object CourseNotFound : CourseState()
    }

    private val _courseState = MutableStateFlow<CourseState>(CourseState.Loading)
    val courseState: StateFlow<CourseState> = _courseState
    private val _studentEnrollmentList = MutableStateFlow<List<StudentEnrollment>>(emptyList())
    val studentEnrollmentList: StateFlow<List<StudentEnrollment>> =
        _studentEnrollmentList.asStateFlow()
    private val _studentEnrollment = MutableStateFlow<StudentEnrollment?>(null)
    val studentEnrollment: StateFlow<StudentEnrollment?> =
        _studentEnrollment.asStateFlow()
    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

    init {
        loadUserInfo()
        getCourses()
    }

    private fun loadUserInfo() {
        viewModelScope.launch {
            _username.value = dataStoreHelper.getFirstname() + " " + dataStoreHelper.getSurname()
        }
    }

    private fun getCourses() {
        viewModelScope.launch {
            studentRepository.getStudentEnrollment()
                .onSuccess {
                    _studentEnrollmentList.value = it

                }.onFailure {
                    Log.d(TAG, it.message.toString())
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

    override fun onCleared() {
        Log.d(CO_TAG, "CourseViewModel destruido: viewModelScope cancela sus corrutinas")
        super.onCleared()
    }

    fun clearEnrollment() {
        _studentEnrollment.value = null
        _courseState.value = CourseState.Loading
    }

    fun courseEnroll(courseCatalogId: String) {
        viewModelScope.launch {
            studentRepository.courseEnroll(CourseEnrollRequest(courseCatalogId = courseCatalogId))
                .onSuccess {
                    Log.d(TAG, "Created " + it.created)
                    getCourses()
                    _courseState.value = CourseState.Saved
                }.onFailure {
                    Log.d(TAG, it.message.toString())
                    _courseState.value = CourseState.UnSaved
                }
        }
    }
}