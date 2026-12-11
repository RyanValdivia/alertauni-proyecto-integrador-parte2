package com.erns.alertauni.data.repository

import android.content.Context
import android.util.Log
import com.erns.alertauni.data.local.PendingPostDao
import com.erns.alertauni.data.model.PendingPostEntity
import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Resultado de un intento de entrega, que el Worker traduce a success / retry / failure. */
sealed class Delivery {
    object Done : Delivery()
    object Retry : Delivery()
    object GiveUp : Delivery()
}

/**
 * Buzon de salida de anuncios (Room + WorkManager).
 *
 * Flujo: Publicar -> se guarda como PENDING en Room -> un Worker por anuncio lo envia cuando hay red
 * -> al confirmar el servidor pasa a SENT. Se evita publicar dos veces el mismo anuncio con 3 capas:
 *  1. clientId unico: un solo trabajo por anuncio (enqueueUniqueWork KEEP).
 *  2. Estado en Room: un anuncio ya SENT nunca se vuelve a enviar.
 *  3. Antes de reintentar, se consulta al servidor si el anuncio ya llego (respuesta perdida).
 */
@Singleton
class OutboxRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: PendingPostDao,
    private val dataStore: DataStoreHelper,
    private val postRepository: PostRepository,
    private val announceRepository: AnnounceRepository
) {
    private suspend fun owner(): String = "${dataStore.getEmail()}|${dataStore.getUserType().orEmpty()}"

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<List<PendingPostEntity>> = flow { emit(owner()) }.flatMapLatest { dao.observe(it) }

    suspend fun enqueuePublic(
        courseId: String, title: String, content: String, priority: String, allowComments: Boolean = true
    ): String =
        enqueue(
            PendingPostEntity(
                clientId = UUID.randomUUID().toString(), ownerKey = owner(), courseId = courseId,
                audience = "COURSE", priority = priority, title = title, content = content, allowComments = allowComments
            )
        )

    suspend fun enqueuePrivate(
        courseId: String, receiverId: String, receiverName: String,
        title: String, content: String, priority: String, allowComments: Boolean = true
    ): String = enqueue(
        PendingPostEntity(
            clientId = UUID.randomUUID().toString(), ownerKey = owner(), courseId = courseId,
            audience = "STUDENT", receiverId = receiverId, receiverName = receiverName,
            priority = priority, title = title, content = content, allowComments = allowComments
        )
    )

    private suspend fun enqueue(row: PendingPostEntity): String {
        dao.deleteSentBefore(System.currentTimeMillis() - SENT_RETENTION_MS)
        dao.insert(row)                                   // 1) primero queda guardado en el dispositivo
        BackgroundWork.sendPending(context, row.clientId)  // 2) luego se programa el envio
        Log.d(TAG, "Anuncio ${row.clientId.take(8)} guardado como PENDING: \"${row.title}\"")
        return row.clientId
    }

    /** Reintento manual de un anuncio que agoto los reintentos automaticos. */
    suspend fun retry(clientId: String) {
        dao.setStatus(clientId, PendingPostEntity.STATUS_PENDING, 0, null, System.currentTimeMillis())
        BackgroundWork.sendPending(context, clientId, replace = true)
    }

    suspend fun discard(clientId: String) = dao.discard(clientId, owner())

    /** Un intento de entrega. Lo llama el Worker; no depende de ninguna pantalla. */
    suspend fun deliver(clientId: String): Delivery {
        val row = dao.get(clientId) ?: return Delivery.Done                 // descartado por el usuario
        if (row.status == PendingPostEntity.STATUS_SENT) return Delivery.Done // capa 2: ya enviado

        val attempt = row.attempts + 1
        // El intento se registra ANTES de enviar: si el proceso muere a mitad, el siguiente
        // intento sabe que pudo haber llegado al servidor y lo comprueba (capa 3).
        dao.setStatus(clientId, PendingPostEntity.STATUS_SENDING, attempt, row.lastError, System.currentTimeMillis())
        Log.d(TAG, "Enviando ${clientId.take(8)} (intento $attempt)")

        if (row.attempts > 0 && alreadyOnServer(row)) {
            Log.d(TAG, "${clientId.take(8)} ya estaba en el servidor: se marca SENT sin reenviar")
            dao.markSent(clientId, null, System.currentTimeMillis())
            return Delivery.Done
        }

        val result: Result<Long?> = if (row.audience == "COURSE") {
            postRepository.sendPost(
                PostRequest(row.courseId, row.title, row.content, is_private = false, allow_comments = row.allowComments, priority = row.priority, client_id = row.clientId)
            ).map { it.post_id.toLong() }
        } else {
            announceRepository.addPostPrivate(
                PostPrivateRequest(row.courseId, row.title, row.content, row.receiverId.orEmpty(), row.allowComments, row.priority, row.clientId)
            ).map { null }
        }

        return result.fold(
            onSuccess = { serverId ->
                dao.markSent(clientId, serverId, System.currentTimeMillis())
                Log.d(TAG, "${clientId.take(8)} confirmado por el servidor (id=$serverId) -> SENT")
                Delivery.Done
            },
            onFailure = { e ->
                val now = System.currentTimeMillis()
                if (attempt >= MAX_ATTEMPTS) {
                    dao.setStatus(clientId, PendingPostEntity.STATUS_FAILED, attempt, e.message, now)
                    Log.w(TAG, "${clientId.take(8)} FAILED tras $attempt intentos: ${e.message}")
                    Delivery.GiveUp
                } else {
                    dao.setStatus(clientId, PendingPostEntity.STATUS_PENDING, attempt, e.message, now)
                    Log.w(TAG, "${clientId.take(8)} fallo (${e.message}); WorkManager reintentara")
                    Delivery.Retry
                }
            }
        )
    }

    /**
     * Capa 3: el servidor no recibe un identificador del cliente, asi que se busca en su lista un anuncio
     * igual (curso, tipo, titulo y contenido) publicado desde que el docente pulso Publicar.
     * Limite conocido: dos anuncios identicos creados el mismo dia podrian confundirse en un reintento.
     */
    private suspend fun alreadyOnServer(row: PendingPostEntity): Boolean {
        val courseCode = postRepository.getCourseCatalog().getOrNull()
            ?.firstOrNull { it.id == row.courseId }?.courseCode ?: return false
        val posts = postRepository.getPosts().getOrNull() ?: return false
        val since = dayStart(row.createdAt)
        return posts.any {
            it.title == row.title && it.content == row.content && it.courseCode == courseCode &&
                it.isPrivate == row.isPrivate && (parseDay(it.date)?.let { d -> d >= since } ?: true)
        }
    }

    private fun dayStart(millis: Long): Long =
        parseDay(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(millis)) ?: millis

    private fun parseDay(text: String): Long? {
        val day = text.trim().take(10)
        for (pattern in listOf("dd/MM/yyyy", "yyyy-MM-dd")) {
            runCatching { return SimpleDateFormat(pattern, Locale.US).parse(day)?.time }
        }
        return null
    }

    companion object {
        private const val TAG = "BG-Outbox"
        const val MAX_ATTEMPTS = 8
        private const val SENT_RETENTION_MS = 24L * 60 * 60 * 1000
    }
}
