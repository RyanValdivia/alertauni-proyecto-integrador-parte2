package com.erns.alertauni.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Anuncio pendiente de envio (buzon de salida). Se crea cuando el docente pulsa Publicar,
 * a diferencia del borrador ([DraftEntity]), que todavia no fue enviado por el docente.
 *
 * Estados: PENDING -> SENDING -> SENT, o FAILED si se agotan los reintentos.
 * [clientId] se genera una sola vez al pulsar Publicar y sirve para no enviar dos veces el mismo anuncio.
 */
@Entity(tableName = "pending_posts")
data class PendingPostEntity(
    @PrimaryKey val clientId: String,
    val ownerKey: String,
    val courseId: String,
    val audience: String,            // "COURSE" (publico) | "STUDENT" (privado)
    val receiverId: String? = null,
    val receiverName: String? = null,
    val priority: String = "medium",
    val title: String,
    val content: String,
    /** El docente puede crear el anuncio con los comentarios desactivados. */
    val allowComments: Boolean = true,
    val status: String = STATUS_PENDING,
    val attempts: Int = 0,
    val serverPostId: Long? = null,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sentAt: Long? = null
) {
    val isPrivate: Boolean get() = audience == "STUDENT"

    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_SENDING = "SENDING"
        const val STATUS_SENT = "SENT"
        const val STATUS_FAILED = "FAILED"
    }
}
