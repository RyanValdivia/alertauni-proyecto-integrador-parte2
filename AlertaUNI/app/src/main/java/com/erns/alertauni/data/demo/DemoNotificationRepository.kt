package com.erns.alertauni.data.demo

import com.erns.alertauni.data.local.NotificacionDao
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.data.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MODO DEMO: notificaciones solo sobre Room (sin Supabase). refresh() simula la
 * respuesta del servidor insertando un aviso, para que se vea el efecto del
 * Worker de sincronizacion en el centro de notificaciones.
 */
@Singleton
class DemoNotificationRepository @Inject constructor(
    private val dao: NotificacionDao
) : NotificationRepository {

    override fun getNotifications(): Flow<List<NotificacionEntity>> = dao.getAllNotificationsFlow()

    override suspend fun saveNotification(notification: NotificacionEntity) = dao.insertar(notification)

    override suspend fun markAsRead(id: Int, isRead: Boolean) = dao.marcarComoLeida(id, isRead)

    override suspend fun markAllAsRead() = dao.marcarTodasComoLeidas()

    override suspend fun deleteNotification(id: Int) = dao.eliminarPorId(id)

    override suspend fun clearAll() = dao.eliminarTodas()

    override suspend fun refresh(): Result<Unit> = runCatching {
        val ahora = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        dao.insertar(
            NotificacionEntity(
                titulo = "Cambio de aula para la exposición final",
                cursoId = "1703121",
                mensaje = "SyncNotificationsWorker: aula B-204 del pabellón de Ingeniería ($ahora)",
                fecha = ahora,
                // Asocia el anuncio de ejemplo (id=5) para poder abrirlo desde el historial
                postId = 5
            )
        )
    }
}
