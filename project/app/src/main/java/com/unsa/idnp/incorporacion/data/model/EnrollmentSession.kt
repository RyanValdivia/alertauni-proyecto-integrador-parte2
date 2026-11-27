package com.unsa.idnp.incorporacion.data.model

/**
 * Ventana de inscripción abierta por el docente para un curso.
 * [secret] es la semilla TOTP: el servidor la entrega solo al docente que abre la sesión.
 * [serverTimeMillis] permite corregir el desfase del reloj del dispositivo del docente.
 */
class EnrollmentSession(
    val sessionId: String,
    val course: Course,
    val secret: ByteArray,
    val openedAtMillis: Long,
    val expiresAtMillis: Long,
    val serverTimeMillis: Long
)

/** Resultado del paso 1: el código es válido; [ticket] permite inscribirse en el paso 2. */
class ValidatedCode(val course: Course, val ticket: String)

/** Motivos tipados por los que una inscripción no se completa (alimentan las pantallas de error). */
sealed interface EnrollmentFailure {
    data object InvalidCode : EnrollmentFailure

    /** El QR escaneado no es de inscripción (nunca llega al servidor). */
    data object InvalidQr : EnrollmentFailure
    data object CodeExpired : EnrollmentFailure
    data object SessionClosed : EnrollmentFailure
    data object SessionExpired : EnrollmentFailure

    /** El estudiante ya está en el curso; [course] permite mostrarlo. */
    data class AlreadyEnrolled(val course: Course?) : EnrollmentFailure
    data class TooManyAttempts(val retryAfterSeconds: Int) : EnrollmentFailure
    data class Unexpected(val message: String) : EnrollmentFailure
}

class EnrollmentException(val failure: EnrollmentFailure) : Exception(failure.toString())
