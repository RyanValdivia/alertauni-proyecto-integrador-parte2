package com.unsa.idnp.incorporacion.data

import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.model.EnrollmentSession
import kotlinx.coroutines.flow.Flow

/**
 * Incorporación de estudiantes a un curso mediante código rotativo (QR o alfanumérico).
 * Las fallas de negocio llegan como [com.unsa.idnp.incorporacion.data.model.EnrollmentException].
 * La UI solo conoce esta interfaz; la implementación habla con `server/server.py`.
 */
interface EnrollmentRepository {
    /** ¿Responde el servidor? */
    suspend fun ping(): Boolean

    /** Cursos que dicta el docente. */
    suspend fun getTeacherCourses(): Result<List<Course>>

    /** Cursos en los que está inscrito este estudiante. */
    suspend fun getStudentCourses(): Result<List<Course>>

    /** Docente: abre la ventana de inscripción de un curso. */
    suspend fun openSession(course: Course): Result<EnrollmentSession>

    /** Docente: cierra la ventana antes de que expire. */
    suspend fun closeSession(sessionId: String): Result<Unit>

    /** Docente: cantidad de estudiantes incorporados en esta ventana. */
    fun observeEnrolledCount(sessionId: String): Flow<Int>

    /**
     * Estudiante: valida el código (de QR o tecleado) y lo incorpora al curso.
     * [sessionId] viene del QR; es null cuando se tecleó solo el código.
     */
    suspend fun redeem(sessionId: String?, code: String): Result<Course>
}
