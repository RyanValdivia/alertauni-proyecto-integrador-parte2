package com.erns.alertauni.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.erns.alertauni.data.repository.Delivery
import com.erns.alertauni.data.repository.OutboxRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Parte 3, punto 3.3: envia UN anuncio pendiente (identificado por clientId).
 * Corre solo con red, sobrevive al cierre de la app y se reintenta con backoff exponencial.
 * La logica de entrega y la prevencion de duplicados viven en [OutboxRepository.deliver].
 */
@HiltWorker
class SendPendingPostWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val outbox: OutboxRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val clientId = inputData.getString(KEY_CLIENT_ID) ?: return Result.failure()
        return when (outbox.deliver(clientId)) {
            Delivery.Done -> Result.success()
            Delivery.Retry -> Result.retry()
            Delivery.GiveUp -> {
                Log.w(TAG, "Se agotaron los reintentos de ${clientId.take(8)}")
                Result.failure()
            }
        }
    }

    companion object {
        const val TAG = "BG-SendPending"
        const val KEY_CLIENT_ID = "clientId"
    }
}
