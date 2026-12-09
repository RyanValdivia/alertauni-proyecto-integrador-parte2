package com.erns.alertauni.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.erns.alertauni.data.model.PendingPostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingPostDao {
    // IGNORE: si por error se inserta dos veces el mismo clientId, la segunda se descarta.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(post: PendingPostEntity): Long

    @Query("SELECT * FROM pending_posts WHERE clientId = :clientId")
    suspend fun get(clientId: String): PendingPostEntity?

    @Query("SELECT * FROM pending_posts WHERE ownerKey = :owner ORDER BY createdAt DESC")
    fun observe(owner: String): Flow<List<PendingPostEntity>>

    @Query("UPDATE pending_posts SET status = :status, attempts = :attempts, lastError = :error, updatedAt = :now WHERE clientId = :clientId")
    suspend fun setStatus(clientId: String, status: String, attempts: Int, error: String?, now: Long)

    @Query("UPDATE pending_posts SET status = 'SENT', serverPostId = :serverId, lastError = NULL, sentAt = :now, updatedAt = :now WHERE clientId = :clientId")
    suspend fun markSent(clientId: String, serverId: Long?, now: Long)

    // Un SENDING que quedo asi (el proceso murio a mitad del envio) vuelve a PENDING al reintentar.
    @Query("UPDATE pending_posts SET status = 'PENDING', updatedAt = :now WHERE status = 'SENDING'")
    suspend fun resetInterrupted(now: Long)

    @Query("DELETE FROM pending_posts WHERE status = 'SENT' AND sentAt < :before")
    suspend fun deleteSentBefore(before: Long)

    @Query("DELETE FROM pending_posts WHERE clientId = :clientId AND ownerKey = :owner AND status != 'SENT'")
    suspend fun discard(clientId: String, owner: String)
}
