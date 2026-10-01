package com.unsa.idnp.incorporacion.screen.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unsa.idnp.incorporacion.data.model.EnrollmentException
import com.unsa.idnp.incorporacion.data.model.EnrollmentFailure
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.domain.EnrollmentQrPayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estados del flujo "unirme a un curso" que ve el estudiante. */
sealed interface JoinUiState {
    data object Idle : JoinUiState
    data object Verifying : JoinUiState
    data class Success(val course: Course) : JoinUiState
    data class Failed(val failure: EnrollmentFailure) : JoinUiState
    data class LockedOut(val secondsLeft: Int) : JoinUiState
}

class JoinCourseViewModel constructor(
    private val enrollmentRepository: EnrollmentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<JoinUiState>(JoinUiState.Idle)
    val uiState: StateFlow<JoinUiState> = _uiState.asStateFlow()

    private var badAttempts = 0

    /** Código tecleado a mano (respaldo cuando no hay cámara). */
    fun submitCode(raw: String) = redeem(sessionId = null, code = raw)

    /** Texto leído por el escáner: debe ser un QR de inscripción de esta app. */
    fun submitQr(raw: String) {
        val payload = EnrollmentQrPayload.parse(raw)
        if (payload == null) {
            _uiState.value = JoinUiState.Failed(EnrollmentFailure.InvalidQr)
            return
        }
        redeem(payload.sessionId, payload.code)
    }

    fun reset() {
        if (_uiState.value !is JoinUiState.LockedOut) _uiState.value = JoinUiState.Idle
    }

    private fun redeem(sessionId: String?, code: String) {
        val current = _uiState.value
        if (current is JoinUiState.Verifying || current is JoinUiState.LockedOut) return
        if (EnrollmentCodeGenerator.normalize(code).length != EnrollmentCodeGenerator.CODE_LENGTH) {
            _uiState.value = JoinUiState.Failed(EnrollmentFailure.InvalidCode)
            return
        }

        _uiState.value = JoinUiState.Verifying
        viewModelScope.launch {
            enrollmentRepository.redeem(sessionId, code)
                .onSuccess {
                    badAttempts = 0
                    _uiState.value = JoinUiState.Success(it)
                }
                .onFailure { error ->
                    val failure = (error as? EnrollmentException)?.failure
                        ?: EnrollmentFailure.Unexpected(error.message.orEmpty())
                    if (failure is EnrollmentFailure.InvalidCode || failure is EnrollmentFailure.CodeExpired) {
                        badAttempts++
                    }
                    when {
                        failure is EnrollmentFailure.TooManyAttempts -> lockOut(failure.retryAfterSeconds)
                        badAttempts >= MAX_BAD_ATTEMPTS -> lockOut(LOCKOUT_SECONDS)
                        else -> _uiState.value = JoinUiState.Failed(failure)
                    }
                }
        }
    }

    /** Frena el adivinar códigos: tras varios intentos fallidos se bloquea el ingreso un rato. */
    private fun lockOut(seconds: Int) {
        badAttempts = 0
        viewModelScope.launch {
            for (left in seconds downTo 1) {
                _uiState.value = JoinUiState.LockedOut(left)
                delay(1000)
            }
            _uiState.value = JoinUiState.Idle
        }
    }

    private companion object {
        const val MAX_BAD_ATTEMPTS = 5
        const val LOCKOUT_SECONDS = 30
    }
}
