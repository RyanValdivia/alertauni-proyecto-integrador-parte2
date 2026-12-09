package com.erns.alertauni.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.erns.alertauni.MainActivity
import com.erns.alertauni.R

/**
 * Construye y muestra notificaciones locales del sistema Android para nuevos anuncios.
 * Crea el canal en Android 8+, adjunta PendingIntent al anuncio y limita el texto a título + resumen breve.
 */
object AnnouncementNotificationHelper {

    const val CHANNEL_ID = "alertauni_announcements"
    const val CHANNEL_NAME = "Nuevos anuncios"
    const val EXTRA_POST_ID = "extra_post_id"
    const val EXTRA_COURSE_CODE = "extra_course_code"

    // Registra el canal de notificaciones de alta prioridad requerido desde Android 8 (API 26+)
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas con título y resumen breve de nuevos anuncios académicos"
        }
        manager.createNotificationChannel(channel)
    }

    // Construye el PendingIntent que abre MainActivity apuntando directamente al anuncio recibido
    fun createAnnouncementPendingIntent(
        context: Context,
        postId: Int?,
        courseCode: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            // SINGLE_TOP + CLEAR_TOP reutilizan la Activity abierta y disparan onNewIntent
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (postId != null && postId > 0) {
                putExtra(EXTRA_POST_ID, postId)
            }
            if (courseCode.isNotBlank()) {
                putExtra(EXTRA_COURSE_CODE, courseCode)
            }
        }
        // FLAG_IMMUTABLE es obligatorio desde Android 12+; FLAG_UPDATE_CURRENT refresca los extras
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Presenta la notificación push en la barra de estado usando solo título y resumen breve
    fun showAnnouncementNotification(
        context: Context,
        rawTitle: String?,
        rawSummary: String?,
        postId: Int?,
        courseCode: String = ""
    ) {
        // Verifica el permiso POST_NOTIFICATIONS en Android 13+ antes de notificar al sistema
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val title = NotificationSummaryFormatter.formatTitle(rawTitle, courseCode)
        val summary = NotificationSummaryFormatter.formatBriefSummary(rawSummary)
        val notificationId = postId?.takeIf { it > 0 } ?: System.currentTimeMillis().toInt()
        val pendingIntent = createAnnouncementPendingIntent(context, postId, courseCode, notificationId)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(summary)
            // BigTextStyle muestra el resumen completo (ya acotado a <=110 caracteres, sin adjuntos)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(notificationId, notification)
    }
}
