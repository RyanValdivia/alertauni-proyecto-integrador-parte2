package com.unsa.idnp.incorporacion.screen.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.model.EnrollmentException
import com.unsa.idnp.incorporacion.data.model.EnrollmentFailure
import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.domain.EnrollmentQrPayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Cómo ingresó el código el estudiante; sirve para volver a la misma pantalla al reintentar. */
enum class JoinInput { Scan, Code }

/** Pasos del flujo "unirme a un curso" (uno por pantalla del diseño). */
sealed interface JoinStep {
    data object Method : JoinStep
    data object Scan : JoinStep
    data object EnterCode : JoinStep
    data class Validating(val enrolling: Boolean = false) : JoinStep
    data class Confirm(val course: Course) : JoinStep
    data class Success(val course: Course) : JoinStep
    data class Failed(val failure: EnrollmentFailure, val from: JoinInput) : JoinStep
    data class LockedOut(val secondsLeft: Int) : JoinStep
}

class JoinCourseViewModel(
    private val enrollmentRepository: EnrollmentRepository
) : ViewModel() {

    private val _step = MutableStateFlow<JoinStep>(JoinStep.Method)
    val step: StateFlow<JoinStep> = _step.asStateFlow()

    private var ticket: String? = null
    private var lastInput = JoinInput.Code
    private var badAttempts = 0

    fun chooseScan() {
        _step.value = JoinStep.Scan
    }

    fun chooseCode() {
        _step.value = JoinStep.EnterCode
    }

    /** Vuelve un paso. Devuelve false si ya estaba en el primero (la pantalla debe salir del flujo). */
    fun back(): Boolean {
        _step.value = when (val s = _step.value) {
            JoinStep.Scan, JoinStep.EnterCode, is JoinStep.Confirm -> JoinStep.Method
            is JoinStep.Failed -> if (s.from == JoinInput.Scan) JoinStep.Scan else JoinStep.EnterCode
            is JoinStep.Success -> JoinStep.Method
            JoinStep.Method, is JoinStep.Validating, is JoinStep.LockedOut -> return false
        }
        return true
    }

    /** Texto leído por el escáner: debe ser un QR de inscripción. */
    fun onQrScanned(raw: String) {
        if (_step.value != JoinStep.Scan) return
        val payload = EnrollmentQrPayload.parse(raw)
        if (payload == null) {
            _step.value = JoinStep.Failed(EnrollmentFailure.InvalidQr, JoinInput.Scan)
            return
        }
        validate(payload.sessionId, payload.code, JoinInput.Scan)
    }

    /** Código tecleado a mano (respaldo cuando no hay cámara). */
    fun submitCode(raw: String) {
        if (_step.value != JoinStep.EnterCode) return
        if (EnrollmentCodeGenerator.normalize(raw).length != EnrollmentCodeGenerator.CODE_LENGTH) return
        validate(null, raw, JoinInput.Code)
    }

    /** "Unirme al curso": segundo paso, con el ticket del primero. */
    fun confirm() {
        val t = ticket ?: return
        if (_step.value !is JoinStep.Confirm) return
        _step.value = JoinStep.Validating(enrolling = true)
        viewModelScope.launch {
            val result = withMinDelay { enrollmentRepository.enroll(t) }
            result
                .onSuccess {
                    ticket = null
                    _step.value = JoinStep.Success(it)
                }
                .onFailure { _step.value = JoinStep.Failed(failureOf(it), lastInput) }
        }
    }

    fun cancel() {
        ticket = null
        _step.value = JoinStep.Method
    }

    /** "Intentar nuevamente": regresa a la pantalla desde la que se ingresó el código. */
    fun retry() {
        val s = _step.value
        _step.value = if (s is JoinStep.Failed && s.from == JoinInput.Scan) JoinStep.Scan else JoinStep.EnterCode
    }

    fun reset() {
        if (_step.value !is JoinStep.LockedOut) _step.value = JoinStep.Method
        ticket = null
    }

    private fun validate(sessionId: String?, code: String, from: JoinInput) {
        lastInput = from
        _step.value = JoinStep.Validating(enrolling = false)
        viewModelScope.launch {
            val result = withMinDelay { enrollmentRepository.validate(sessionId, code) }
            result
                .onSuccess {
                    badAttempts = 0
                    ticket = it.ticket
                    _step.value = JoinStep.Confirm(it.course)
                }
                .onFailure { error ->
                    val failure = failureOf(error)
                    if (failure is EnrollmentFailure.InvalidCode || failure is EnrollmentFailure.CodeExpired) badAttempts++
                    when {
                        failure is EnrollmentFailure.TooManyAttempts -> lockOut(failure.retryAfterSeconds)
                        badAttempts >= MAX_BAD_ATTEMPTS -> lockOut(LOCKOUT_SECONDS)
                        else -> _step.value = JoinStep.Failed(failure, from)
                    }
                }
        }
    }

    private fun failureOf(error: Throwable): EnrollmentFailure =
        (error as? EnrollmentException)?.failure ?: EnrollmentFailure.Unexpected(error.message.orEmpty())

    /** Evita que la pantalla "Validando…" parpadee cuando el servidor responde al instante. */
    private suspend fun <T> withMinDelay(block: suspend () -> Result<T>): Result<T> {
        val start = System.currentTimeMillis()
        val result = block()
        val left = MIN_VALIDATING_MS - (System.currentTimeMillis() - start)
        if (left > 0) delay(left)
        return result
    }

    /** Frena el adivinar códigos: tras varios intentos fallidos se bloquea el ingreso un rato. */
    private fun lockOut(seconds: Int) {
        badAttempts = 0
        viewModelScope.launch {
            for (left in seconds downTo 1) {
                _step.value = JoinStep.LockedOut(left)
                delay(1000)
            }
            _step.value = JoinStep.EnterCode
        }
    }

    private companion object {
        const val MAX_BAD_ATTEMPTS = 5
        const val LOCKOUT_SECONDS = 30
        const val MIN_VALIDATING_MS = 700L
    }
}
