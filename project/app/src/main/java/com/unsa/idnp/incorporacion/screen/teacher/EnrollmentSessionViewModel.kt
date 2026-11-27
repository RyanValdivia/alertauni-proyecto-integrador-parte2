package com.unsa.idnp.incorporacion.screen.teacher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unsa.idnp.incorporacion.data.model.EnrollmentSession
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.domain.EnrollmentQrPayload
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Estado de la pantalla del docente que muestra el QR rotativo. */
sealed interface EnrollmentSessionUiState {
    data object Hidden : EnrollmentSessionUiState
    data object Opening : EnrollmentSessionUiState
    data class Active(
        val course: Course,
        val code: String,
        val qrPayload: String,
        val secondsToNextCode: Int,
        val stepFractionLeft: Float,
        val sessionSecondsLeft: Long,
        val enrolledCount: Int
    ) : EnrollmentSessionUiState

    data class Ended(val course: Course, val enrolledCount: Int, val expired: Boolean) :
        EnrollmentSessionUiState

    data class Error(val message: String) : EnrollmentSessionUiState
}

class EnrollmentSessionViewModel constructor(
    private val enrollmentRepository: EnrollmentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<EnrollmentSessionUiState>(EnrollmentSessionUiState.Hidden)
    val uiState: StateFlow<EnrollmentSessionUiState> = _uiState.asStateFlow()

    private var session: EnrollmentSession? = null
    private var tickJob: Job? = null
    private var countJob: Job? = null
    private val enrolledCount = MutableStateFlow(0)

    fun open(course: Course) {
        stopTicking()
        _uiState.value = EnrollmentSessionUiState.Opening
        viewModelScope.launch {
            enrollmentRepository.openSession(course)
                .onSuccess { s ->
                    session = s
                    enrolledCount.value = 0
                    startTicking(s)
                }
                .onFailure {
                    _uiState.value = EnrollmentSessionUiState.Error(
                        "No se pudo abrir la inscripción. Verifica tu conexión e intenta de nuevo."
                    )
                }
        }
    }

    /** El docente cierra la ventana: los códigos emitidos dejan de aceptarse de inmediato. */
    fun close() {
        val s = session ?: return dismiss()
        viewModelScope.launch { enrollmentRepository.closeSession(s.sessionId) }
        end(s, expired = false)
    }

    /** Salir de la pantalla con la ventana aún abierta equivale a cerrarla: el QR ya no se muestra. */
    fun dismiss() {
        val s = session
        if (s != null && _uiState.value is EnrollmentSessionUiState.Active) {
            viewModelScope.launch { enrollmentRepository.closeSession(s.sessionId) }
        }
        stopTicking()
        session = null
        _uiState.value = EnrollmentSessionUiState.Hidden
    }

    private fun startTicking(s: EnrollmentSession) {
        // Corrige el reloj del dispositivo con la hora del servidor recibida al abrir.
        val clockOffset = s.serverTimeMillis - System.currentTimeMillis()

        countJob = viewModelScope.launch {
            enrollmentRepository.observeEnrolledCount(s.sessionId).collect { enrolledCount.value = it }
        }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis() + clockOffset
                if (now >= s.expiresAtMillis) {
                    end(s, expired = true)
                    return@launch
                }
                val code = EnrollmentCodeGenerator.codeAt(s.secret, now)
                _uiState.value = EnrollmentSessionUiState.Active(
                    course = s.course,
                    code = code,
                    qrPayload = EnrollmentQrPayload(s.sessionId, code).encode(),
                    secondsToNextCode = EnrollmentCodeGenerator.secondsUntilNext(now),
                    stepFractionLeft = EnrollmentCodeGenerator.remainingFraction(now),
                    sessionSecondsLeft = (s.expiresAtMillis - now) / 1000,
                    enrolledCount = enrolledCount.value
                )
                delay(TICK_MILLIS)
            }
        }
    }

    private fun end(s: EnrollmentSession, expired: Boolean) {
        stopTicking()
        _uiState.value = EnrollmentSessionUiState.Ended(s.course, enrolledCount.value, expired)
    }

    private fun stopTicking() {
        tickJob?.cancel()
        countJob?.cancel()
    }

    override fun onCleared() {
        stopTicking()
        super.onCleared()
    }

    private companion object {
        const val TICK_MILLIS = 250L
    }
}
