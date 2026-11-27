package com.erns.alertauni.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.room.Room
import com.erns.alertauni.R
import com.erns.alertauni.data.local.AppDatabase
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject

@AndroidEntryPoint
class MiFirebaseService : FirebaseMessagingService() {

    @Inject
    lateinit var dataStoreHelper: DataStoreHelper

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "Nuevo token: $token")
        CoroutineScope(Dispatchers.IO).launch {
            dataStoreHelper.saveFCMToken(token)
        }
        // Token renovado (puede pasar con la app cerrada): registro garantizado con WorkManager.
        BackgroundWork.registerFcmToken(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val titulo = remoteMessage.notification?.title 
            ?: remoteMessage.data["title"] 
            ?: remoteMessage.data["titulo"] 
            ?: "AlertaUNI"
        val body = remoteMessage.notification?.body 
            ?: remoteMessage.data["body"] 
            ?: remoteMessage.data["mensaje"] 
            ?: ""

        var cursoId = remoteMessage.data["cursoId"] ?: ""
        var mensaje = body
        var fechahora = remoteMessage.data["fechahora"] ?: ""

        if (body.isNotEmpty()) {
            try {
                if (body.trim().startsWith("{")) {
                    val json = JSONObject(body)
                    if (json.has("mensaje")) {
                        mensaje = json.getString("mensaje")
                    }
                    if (json.has("fechahora")) {
                        fechahora = json.getString("fechahora")
                    }
                    if (json.has("cursoId")) {
                        cursoId = json.getString("cursoId")
                    }
                }
            } catch (e: Exception) {
                Log.e("FCM", "Error parseando contenido JSON de notificación", e)
            }
        }

        if (fechahora.isEmpty()) {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            fechahora = sdf.format(java.util.Date())
        }

        mostrarNotificacion(titulo, mensaje)
        saveNotificationToDatabase(titulo, cursoId, mensaje, fechahora, remoteMessageId = remoteMessage.data["notificationId"]?.toLongOrNull())
    }

    private fun mostrarNotificacion(titulo: String, mensaje: String) {
        val canalId = "moodle_notificaciones"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        val canal = NotificationChannel(
            canalId,
            "Actualizaciones Moodle",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(canal)

        val notificacion = NotificationCompat.Builder(this, canalId)
            .setContentTitle(titulo)
            .setContentText(mensaje)
            .setSmallIcon(R.drawable.ic_launcher_background)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notificacion)
    }

    private fun saveNotificationToDatabase(titulo: String, cursoId: String, mensaje: String, fechaHora: String, remoteMessageId: Long? = null) {
        val dao = AppDatabase.getInstance(applicationContext).notificacionDao()
        val notificacionEntity = NotificacionEntity(
            titulo = titulo,
            cursoId = cursoId,
            mensaje = mensaje,
            fecha = fechaHora,
            leida = false,
            remoteId = remoteMessageId
        )

        CoroutineScope(Dispatchers.IO).launch {
            try {
                dao.insertar(notificacionEntity)
                Log.d("FCM", "Notificación guardada en Room exitosamente: $titulo")
            } catch (e: Exception) {
                Log.e("FCM", "Error al guardar notificación en Room", e)
            }
        }
    }
}
