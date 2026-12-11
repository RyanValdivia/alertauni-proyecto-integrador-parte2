package com.erns.alertauni.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de public.notification tal como la devuelve service-notifications. */
@Serializable
data class NotificationItem(
    val id: Long,
    val title: String,
    val message: String,
    @SerialName("course_code") val courseCode: String = "",
    val read: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    // Id del anuncio relacionado en Supabase para abrirlo al pulsar la alerta
    @SerialName("post_id") val postId: Int? = null
)

@Serializable
data class NotificationActionRequest(
    val id: Long? = null,
    val read: Boolean? = null
)
