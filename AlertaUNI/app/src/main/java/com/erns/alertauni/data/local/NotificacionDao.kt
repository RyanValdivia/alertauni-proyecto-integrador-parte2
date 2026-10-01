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

    @Query("SELECT * FROM notificaciones ORDER BY id DESC")
    fun getNotifications(): LiveData<List<NotificacionEntity>>

    @Query("SELECT * FROM notificaciones ORDER BY id DESC")
    fun getAllNotificationsFlow(): Flow<List<NotificacionEntity>>

    @Query("UPDATE notificaciones SET leida = :leida WHERE id = :id")
    suspend fun marcarComoLeida(id: Int, leida: Boolean = true)

    @Query("UPDATE notificaciones SET leida = 1")
    suspend fun marcarTodasComoLeidas()

    @Query("DELETE FROM notificaciones WHERE id = :id")
    suspend fun eliminarPorId(id: Int)

    @Query("DELETE FROM notificaciones")
    suspend fun eliminarTodas()
}

