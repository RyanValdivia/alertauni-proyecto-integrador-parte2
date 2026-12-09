package com.erns.alertauni.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.erns.alertauni.data.repository.NotificationRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Op. 2 de la actividad: sincroniza el centro de notificaciones (Room <-> backend)
 * aunque la app este cerrada. Se programa como trabajo periodico con restriccion de red.
 */
@HiltWorker
class SyncNotificationsWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: NotificationRepository
) : CoroutineWorker(context, params) {

    // Ejecuta la sincronización en segundo plano mediante CoroutineWorker y backoff exponencial
    override suspend fun doWork(): Result {
        Log.d(TAG, "Sync iniciada (intento ${runAttemptCount + 1})")
        return repository.refresh().fold(
            onSuccess = {
                Log.d(TAG, "Sync OK")
                Result.success()
            },
            onFailure = {
                Log.w(TAG, "Sync fallo: ${it.message}")
                // Backoff exponencial gestionado por WorkManager; se rinde tras 3 intentos.
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            }
        )
    }

    companion object {
        const val TAG = "BG-SyncNotifications"
    }
}
