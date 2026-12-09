package com.erns.alertauni.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notificaciones", indices = [Index(value = ["remoteId"], unique = true)])
data class NotificacionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val titulo: String = "",
    val cursoId: String = "",
    val mensaje: String,
    val fecha: String,
    val leida: Boolean = false,
    /** id en Supabase (public.notification); null = solo local (p.ej. push recibido). */
    val remoteId: Long? = null,
    // Identificador del anuncio asociado para navegar directo al detalle al tocar la notificación
    val postId: Int? = null
)