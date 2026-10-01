package com.erns.alertauni.data.repository

import com.erns.alertauni.data.local.NotificacionDao
import com.erns.alertauni.data.model.NotificacionEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val notificacionDao: NotificacionDao
) : NotificationRepository {

    override fun getNotifications(): Flow<List<NotificacionEntity>> {
        return notificacionDao.getAllNotificationsFlow()
    }

    override suspend fun saveNotification(notification: NotificacionEntity) {
        notificacionDao.insertar(notification)
    }

    override suspend fun markAsRead(id: Int, isRead: Boolean) {
        notificacionDao.marcarComoLeida(id, isRead)
    }

    override suspend fun markAllAsRead() {
        notificacionDao.marcarTodasComoLeidas()
    }

    override suspend fun deleteNotification(id: Int) {
        notificacionDao.eliminarPorId(id)
    }

    override suspend fun clearAll() {
        notificacionDao.eliminarTodas()
    }
}
