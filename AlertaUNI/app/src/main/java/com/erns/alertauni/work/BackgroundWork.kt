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
import java.util.UUID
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

    /** Op. 3: publicacion garantizada de un anuncio (cola persistente, con red, backoff). Devuelve el id del trabajo. */
    fun publishPost(
        context: Context,
        courseCatalogId: String,
        title: String,
        content: String,
        priority: String
    ): UUID {
        val request = OneTimeWorkRequestBuilder<PublishPostWorker>()
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .setInputData(PublishPostWorker.inputFor(courseCatalogId, title, content, priority))
            .build()
        WorkManager.getInstance(context).enqueue(request)
        return request.id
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
}
