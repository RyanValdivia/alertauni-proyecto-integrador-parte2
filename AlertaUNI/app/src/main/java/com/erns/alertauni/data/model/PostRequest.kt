package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

@Serializable
data class PostRequest(
    val course_catalog_id: String,
    val title: String,
    val content: String,
    val is_private: Boolean,
    val allow_comments: Boolean,
    val priority: String = "medium",
    /** Id generado en el dispositivo: el servidor lo usa para no crear dos veces el mismo anuncio. */
    val client_id: String? = null
)

@Serializable
data class PostIdRequest(val post_id: Int)

/** El docente archiva/desarchiva un anuncio y/o activa/desactiva sus comentarios (null = sin cambio). */
@Serializable
data class PostUpdateRequest(
    val post_id: Int,
    val archived: Boolean? = null,
    val allow_comments: Boolean? = null
)
