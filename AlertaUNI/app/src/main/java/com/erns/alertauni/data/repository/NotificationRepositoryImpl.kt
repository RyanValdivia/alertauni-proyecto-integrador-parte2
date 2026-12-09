package com.erns.alertauni.data.repository

import android.util.Log
import com.erns.alertauni.data.local.NotificacionDao
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.data.model.NotificationItem
import com.erns.alertauni.data.remote.NotificationDataSource
import kotlinx.coroutines.flow.Flow
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val notificacionDao: NotificacionDao,
    private val dataSource: NotificationDataSource
) : NotificationRepository {

    private val TAG = "NotificationRepo"

    override fun getNotifications(): Flow<List<NotificacionEntity>> {
        return notificacionDao.getAllNotificationsFlow()
    }

    override suspend fun saveNotification(notification: NotificacionEntity) {
        notificacionDao.insertar(notification)
    }

    override suspend fun markAsRead(id: Int, isRead: Boolean) {
        notificacionDao.marcarComoLeida(id, isRead)
        notificacionDao.getRemoteId(id)?.let { remote ->
            runCatching { dataSource.callReadEndpoint(remote, isRead) }
                .onFailure { Log.e(TAG, "No se pudo marcar en Supabase: ${it.message}") }
        }
    }

    override suspend fun markAllAsRead() {
        notificacionDao.marcarTodasComoLeidas()
        runCatching { dataSource.callReadEndpoint(null) }
            .onFailure { Log.e(TAG, "No se pudo marcar todas en Supabase: ${it.message}") }
    }

    override suspend fun deleteNotification(id: Int) {
        val remote = notificacionDao.getRemoteId(id)
        notificacionDao.eliminarPorId(id)
        remote?.let {
            runCatching { dataSource.callDeleteEndpoint(it) }
                .onFailure { Log.e(TAG, "No se pudo borrar en Supabase: ${it.message}") }
        }
    }

    override suspend fun clearAll() {
        notificacionDao.eliminarTodas()
        runCatching { dataSource.callDeleteEndpoint(null) }
            .onFailure { Log.e(TAG, "No se pudo vaciar en Supabase: ${it.message}") }
    }

    override suspend fun refresh(): Result<Unit> = runCatching {
        val items = dataSource.callNotificationsEndpoint().data
        if (items.isEmpty()) {
            notificacionDao.eliminarRemotas()
        } else {
            notificacionDao.eliminarRemotasFueraDe(items.map { it.id })
            items.forEach { upsertRemote(it) }
        }
    }.onFailure { Log.e(TAG, "refresh fallo: ${it.message}") }

    private suspend fun upsertRemote(item: NotificationItem) {
        val fecha = formatFecha(item.createdAt)
        val updated = notificacionDao.actualizarRemota(
            item.id, item.title, item.message, item.courseCode, fecha, item.read, item.postId
        )
        if (updated == 0) {
            notificacionDao.insertar(
                NotificacionEntity(
                    titulo = item.title,
                    cursoId = item.courseCode,
                    mensaje = item.message,
                    fecha = fecha,
                    leida = item.read,
                    remoteId = item.id,
                    // Conserva postId remoto para permitir navegación directa desde el historial
                    postId = item.postId
                )
            )
        }
    }

    private fun formatFecha(iso: String): String = try {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    } catch (e: Exception) {
        iso
    }
}
