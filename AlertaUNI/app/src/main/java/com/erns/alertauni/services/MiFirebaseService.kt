package com.erns.alertauni.services

import android.util.Log
import com.erns.alertauni.data.local.AppDatabase
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Servicio receptor de Firebase Cloud Messaging (FCM).
 * Se ejecuta en segundo plano incluso con la app cerrada al llegar mensajes data-only de FCM.
 */
@AndroidEntryPoint
class MiFirebaseService : FirebaseMessagingService() {

    @Inject
    lateinit var dataStoreHelper: DataStoreHelper

    // Scope supervisado en Dispatchers.IO para persistir tokens y alertas sin bloquear el hilo principal
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Se invoca al rotar/generar el token FCM incluso con la app cerrada
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Nuevo token FCM recibido")
        // Guarda el token localmente en Dispatchers.IO
        serviceScope.launch {
            dataStoreHelper.saveFCMToken(token)
        }
        // Delega a WorkManager el envío al servidor con reintento automático si no hay conexión
        BackgroundWork.registerFcmToken(applicationContext, token)
    }

    // Se ejecuta al recibir un push FCM (en primer plano, segundo plano o app cerrada si usa payload data)
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        // Extrae solo título, resumen breve acotado e id del anuncio (descarta adjuntos/cuerpo completo)
        val parsed = NotificationSummaryFormatter.parsePayload(
            notificationTitle = remoteMessage.notification?.title,
            notificationBody = remoteMessage.notification?.body,
            data = remoteMessage.data,
            fallbackTimestamp = now
        )

        // Presenta la notificación Android con PendingIntent hacia MainActivity y el postId del anuncio
        AnnouncementNotificationHelper.showAnnouncementNotification(
            context = applicationContext,
            rawTitle = parsed.title,
            rawSummary = parsed.briefSummary,
            postId = parsed.postId,
            courseCode = parsed.courseCode
        )

        // Guarda el historial en Room en segundo plano (Dispatchers.IO) para el Centro de Alertas
        saveNotificationToDatabase(parsed)
    }

    // Inserta la notificación en Room usando serviceScope (Dispatchers.IO)
    private fun saveNotificationToDatabase(parsed: ParsedAnnouncementPush) {
        val dao = AppDatabase.getInstance(applicationContext).notificacionDao()
        val entity = NotificacionEntity(
            titulo = parsed.title,
            cursoId = parsed.courseCode,
            mensaje = parsed.briefSummary,
            fecha = parsed.timestamp,
            leida = false,
            remoteId = parsed.remoteNotificationId,
            postId = parsed.postId
        )

        serviceScope.launch {
            runCatching {
                dao.insertar(entity)
                Log.d(TAG, "Notificación guardada en Room: ${parsed.title} (postId=${parsed.postId})")
            }.onFailure { e ->
                Log.e(TAG, "Error al guardar notificación en Room", e)
            }
        }
    }

    // Libera el CoroutineScope del servicio cuando Android destruye MiFirebaseService
    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FCM-Service"
    }
}
