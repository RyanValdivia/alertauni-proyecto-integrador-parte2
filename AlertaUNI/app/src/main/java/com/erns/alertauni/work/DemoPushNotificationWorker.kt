package com.erns.alertauni.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.erns.alertauni.data.demo.DemoStore
import com.erns.alertauni.data.local.NotificacionDao
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.services.AnnouncementNotificationHelper
import com.erns.alertauni.services.NotificationSummaryFormatter
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Worker de demostración/prueba que simula la llegada de una notificación push de nuevo anuncio
 * incluso después de cerrar la app, aplicando título + resumen breve y navegación al postId.
 */
@HiltWorker
class DemoPushNotificationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val notificacionDao: NotificacionDao,
    private val demoStore: DemoStore
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Selecciona un anuncio existente en DemoStore (el último o el indicado por inputData)
        val requestedId = inputData.getInt(KEY_POST_ID, -1)
        val post = demoStore.posts.firstOrNull { it.id == requestedId } ?: demoStore.posts.firstOrNull()
        val postId = post?.id ?: 5
        val courseCode = post?.courseCode ?: "1703121"
        val title = NotificationSummaryFormatter.formatTitle(
            post?.title ?: "Nuevo anuncio académico",
            courseCode
        )
        // Acota el contenido completo a un resumen breve sin adjuntos ni cuerpo extenso
        val summary = NotificationSummaryFormatter.formatBriefSummary(post?.content)
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

        // Persiste la alerta en Room dentro de Dispatchers.IO sin bloquear el hilo principal
        withContext(Dispatchers.IO) {
            notificacionDao.insertar(
                NotificacionEntity(
                    titulo = title,
                    cursoId = courseCode,
                    mensaje = summary,
                    fecha = now,
                    leida = false,
                    postId = postId
                )
            )
        }

        // Emite la notificación Android en la barra de estado con PendingIntent directo al anuncio
        AnnouncementNotificationHelper.showAnnouncementNotification(
            context = applicationContext,
            rawTitle = title,
            rawSummary = summary,
            postId = postId,
            courseCode = courseCode
        )
        Log.d(TAG, "Push simulado emitido en segundo plano para postId=$postId")
        return Result.success()
    }

    companion object {
        const val TAG = "BG-DemoPush"
        const val KEY_POST_ID = "post_id"
    }
}
