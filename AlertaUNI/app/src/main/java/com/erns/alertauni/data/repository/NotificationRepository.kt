package com.erns.alertauni.data.repository

import com.erns.alertauni.data.model.NotificacionEntity
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun getNotifications(): Flow<List<NotificacionEntity>>
    suspend fun saveNotification(notification: NotificacionEntity)
    suspend fun markAsRead(id: Int, isRead: Boolean = true)
    suspend fun markAllAsRead()
    suspend fun deleteNotification(id: Int)
    suspend fun clearAll()

    /** Sincroniza con Supabase (service-notifications). Falla en silencio si no hay sesion/red. */
    suspend fun refresh(): Result<Unit>
}
