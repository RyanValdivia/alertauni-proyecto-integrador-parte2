package com.erns.alertauni.data.local

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.erns.alertauni.data.model.NotificacionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificacionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(notificacionEntity: NotificacionEntity)

    @Query("SELECT * FROM notificaciones ORDER BY fecha DESC, id DESC")
    fun getNotifications(): LiveData<List<NotificacionEntity>>

    @Query("SELECT * FROM notificaciones ORDER BY fecha DESC, id DESC")
    fun getAllNotificationsFlow(): Flow<List<NotificacionEntity>>

    @Query("UPDATE notificaciones SET leida = :leida WHERE id = :id")
    suspend fun marcarComoLeida(id: Int, leida: Boolean = true)

    @Query("UPDATE notificaciones SET leida = 1")
    suspend fun marcarTodasComoLeidas()

    @Query("DELETE FROM notificaciones WHERE id = :id")
    suspend fun eliminarPorId(id: Int)

    @Query("DELETE FROM notificaciones")
    suspend fun eliminarTodas()

    @Query("SELECT remoteId FROM notificaciones WHERE id = :id")
    suspend fun getRemoteId(id: Int): Long?

    @Query("DELETE FROM notificaciones WHERE remoteId IS NOT NULL AND remoteId NOT IN (:keep)")
    suspend fun eliminarRemotasFueraDe(keep: List<Long>)

    @Query("DELETE FROM notificaciones WHERE remoteId IS NOT NULL")
    suspend fun eliminarRemotas()

    // Actualiza notificación remota conservando también el postId asociado al anuncio
    @Query("UPDATE notificaciones SET leida = :leida, titulo = :titulo, mensaje = :mensaje, cursoId = :cursoId, fecha = :fecha, postId = COALESCE(:postId, postId) WHERE remoteId = :remoteId")
    suspend fun actualizarRemota(remoteId: Long, titulo: String, mensaje: String, cursoId: String, fecha: String, leida: Boolean, postId: Int? = null): Int
}
