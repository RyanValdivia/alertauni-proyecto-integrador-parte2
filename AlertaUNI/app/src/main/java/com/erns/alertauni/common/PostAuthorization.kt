package com.erns.alertauni.common

import com.erns.alertauni.data.model.PostEntity

/**
 * Contexto mínimo de sesión del usuario autenticado para evaluar
 * la autorización de visualización de anuncios (públicos y privados).
 */
data class UserSessionContext(
    val userId: String = "",
    val email: String = "",
    val fullName: String = "",
    val userType: String = "",
    val allowedCourseCodes: Set<String> = emptySet()
) {
    val isAuthenticated: Boolean
        get() = userType.isNotBlank() && (userId.isNotBlank() || email.isNotBlank() || fullName.isNotBlank())

    val sessionKey: String
        get() = "$userId|$email|$fullName|$userType"
}

/**
 * Reglas de autorización para anuncios (Punto 5):
 * - Usuarios no autenticados no pueden visualizar anuncios.
 * - Si se especifican cursos permitidos ([UserSessionContext.allowedCourseCodes]),
 *   el anuncio debe pertenecer a uno de ellos.
 * - Los anuncios privados solo son visibles para el docente autorizado/autor
 *   o para el estudiante destinatario exacto (`receiverPrivate`).
 */
object PostAuthorization {

    fun canViewPost(
        post: PostEntity,
        session: UserSessionContext,
        authorId: String? = null
    ): Boolean {
        if (!session.isAuthenticated) return false

        if (session.allowedCourseCodes.isNotEmpty() &&
            post.courseCode.isNotBlank() &&
            post.courseCode !in session.allowedCourseCodes
        ) {
            return false
        }

        if (!post.isPrivate) return true

        return when (session.userType.uppercase()) {
            "PROFESSOR" -> {
                if (!authorId.isNullOrBlank() && session.userId.isNotBlank()) {
                    authorId == session.userId
                } else {
                    true
                }
            }
            "STUDENT" -> {
                val receiver = post.receiverPrivate?.trim().orEmpty()
                if (receiver.isEmpty()) return false
                val candidates = listOf(session.userId, session.email, session.fullName)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                candidates.any { it.equals(receiver, ignoreCase = true) }
            }
            else -> false
        }
    }

    fun filterAuthorizedPosts(
        posts: List<PostEntity>,
        session: UserSessionContext
    ): List<PostEntity> = posts.filter { canViewPost(it, session) }
}
