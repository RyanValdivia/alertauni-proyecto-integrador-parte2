package com.erns.alertauni.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.repository.PostRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Op. 3 de la actividad: publica un anuncio con reintento garantizado.
 * El anuncio viaja en el inputData (WorkManager lo persiste en disco), asi que
 * sobrevive al cierre de la app y a un reinicio del dispositivo. Corre cuando hay red.
 *
 * Nota: si la respuesta del servidor se pierde tras crear el anuncio, el reintento
 * podria duplicarlo; un id de idempotencia en el backend lo evitaria.
 */
@HiltWorker
class PublishPostWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: PostRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val request = PostRequest(
            course_catalog_id = inputData.getString(KEY_COURSE) ?: return Result.failure(),
            title = inputData.getString(KEY_TITLE) ?: return Result.failure(),
            content = inputData.getString(KEY_CONTENT) ?: return Result.failure(),
            is_private = false,
            allow_comments = true,
            priority = inputData.getString(KEY_PRIORITY) ?: "medium"
        )
        Log.d(TAG, "Publicando \"${request.title}\" (intento ${runAttemptCount + 1})")
        return repository.sendPost(request).fold(
            onSuccess = {
                Log.d(TAG, "Anuncio publicado, id=${it.post_id}")
                Result.success()
            },
            onFailure = {
                Log.w(TAG, "No se pudo publicar: ${it.message}")
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
            }
        )
    }

    companion object {
        const val TAG = "BG-PublishPost"
        const val MAX_RETRIES = 5
        private const val KEY_COURSE = "course"
        private const val KEY_TITLE = "title"
        private const val KEY_CONTENT = "content"
        private const val KEY_PRIORITY = "priority"

        fun inputFor(courseCatalogId: String, title: String, content: String, priority: String): Data =
            workDataOf(
                KEY_COURSE to courseCatalogId,
                KEY_TITLE to title,
                KEY_CONTENT to content,
                KEY_PRIORITY to priority
            )
    }
}
