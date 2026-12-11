package com.erns.alertauni.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/** Punto unico para programar el trabajo en segundo plano de AlertaUNI. */
object BackgroundWork {
    private const val UNIQUE_PERIODIC_SYNC = "sync-notifications-periodic"
    private const val UNIQUE_SYNC_NOW = "sync-notifications-now"
    private const val UNIQUE_FCM_TOKEN = "register-fcm-token"

    private val needsNetwork = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Op. 2: cada 15 min (minimo de WorkManager) y solo con red. */
    fun schedulePeriodicSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncNotificationsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(UNIQUE_PERIODIC_SYNC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Op. 2: una sincronizacion inmediata (p. ej. al iniciar la app). */
    fun syncNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncNotificationsWorker>()
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_SYNC_NOW, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Parte 3 (3.3): envio garantizado de UN anuncio pendiente. El nombre unico por clientId evita
     * que el mismo anuncio tenga dos trabajos a la vez (KEEP); [replace] solo para el reintento manual.
     */
    fun sendPending(context: Context, clientId: String, replace: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<SendPendingPostWorker>()
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .setInputData(workDataOf(SendPendingPostWorker.KEY_CLIENT_ID to clientId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "send-pending-$clientId",
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }

    /** Op. 4: registro garantizado del token (con reintento y backoff exponencial). */
    fun registerFcmToken(context: Context, token: String? = null) {
        val request = OneTimeWorkRequestBuilder<RegisterFcmTokenWorker>()
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .apply { token?.let { setInputData(workDataOf(RegisterFcmTokenWorker.KEY_TOKEN to it)) } }
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_FCM_TOKEN, ExistingWorkPolicy.REPLACE, request)
    }

    // Programa en WorkManager una notificación push de prueba con retardo para validar recepción con app cerrada
    fun scheduleDemoAnnouncementPush(context: Context, delaySeconds: Long = 4L, postId: Int = -1) {
        val request = OneTimeWorkRequestBuilder<DemoPushNotificationWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setInputData(workDataOf(DemoPushNotificationWorker.KEY_POST_ID to postId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("demo-announcement-push", ExistingWorkPolicy.REPLACE, request)
    }
}
