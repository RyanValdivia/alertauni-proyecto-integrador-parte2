package com.erns.alertauni.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.erns.alertauni.data.repository.AuthRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Op. 4 de la actividad: registra el token FCM en el backend. Si no hay red o el
 * servidor falla, WorkManager reintenta solo hasta que el registro se logre.
 */
@HiltWorker
class RegisterFcmTokenWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val authRepository: AuthRepository,
    private val dataStoreHelper: DataStoreHelper
) : CoroutineWorker(context, params) {

    // Envía el token FCM al backend en segundo plano garantizando reintentos con WorkManager
    override suspend fun doWork(): Result {
        val token = inputData.getString(KEY_TOKEN) ?: dataStoreHelper.getFCMToken()
        if (token.isBlank()) {
            Log.w(TAG, "Aun no hay token FCM; se reintenta")
            return Result.retry()
        }
        Log.d(TAG, "Registrando token ${token.take(8)}... (intento ${runAttemptCount + 1})")
        return authRepository.updateFcmToken(token).fold(
            onSuccess = {
                Log.d(TAG, "Token registrado en el backend")
                Result.success()
            },
            onFailure = {
                Log.w(TAG, "No se pudo registrar: ${it.message}")
                Result.retry()
            }
        )
    }

    companion object {
        const val TAG = "BG-RegisterFcmToken"
        const val KEY_TOKEN = "token"
    }
}
