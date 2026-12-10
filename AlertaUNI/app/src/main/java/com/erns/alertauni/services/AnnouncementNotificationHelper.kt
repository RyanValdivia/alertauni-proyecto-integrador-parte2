package com.erns.alertauni.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.erns.alertauni.MainActivity
import com.erns.alertauni.R

/**
 * Construye y muestra notificaciones locales personalizadas y profesionales del sistema Android para AlertaUNI.
 * Incluye colores de marca, subtítulos institucionales, estilo expandido (BigTextStyle) y botones de acción rápida.
 */
object AnnouncementNotificationHelper {

    const val CHANNEL_ID = "alertauni_announcements_v2"
    const val CHANNEL_NAME = "Anuncios y Alertas AlertaUNI"
    const val EXTRA_POST_ID = "extra_post_id"
    const val EXTRA_COURSE_CODE = "extra_course_code"

    // El logo se decodifica una sola vez y se reutiliza en todas las notificaciones
    private var cachedLargeIcon: Bitmap? = null

    private fun largeIcon(context: Context): Bitmap? =
        cachedLargeIcon ?: BitmapFactory
            .decodeResource(context.resources, R.drawable.logo_alerta_uni)
            ?.also { cachedLargeIcon = it }

    // Registra el canal de notificaciones con alta prioridad, vibración y luz LED personalizada
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Canal oficial de alertas y anuncios académicos de AlertaUNI"
            enableVibration(true)
            enableLights(true)
            lightColor = Color.BLUE
            vibrationPattern = longArrayOf(0, 250, 250, 250)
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
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Presenta una notificación push altamente personalizada, elegante y no genérica para AlertaUNI
    fun showAnnouncementNotification(
        context: Context,
        rawTitle: String?,
        rawSummary: String?,
        postId: Int?,
        courseCode: String = ""
    ) {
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

        // Subtítulo institucional personalizado para la app
        val subText = if (courseCode.isNotBlank()) "AlertaUNI • Curso $courseCode" else "AlertaUNI • Anuncio Oficial"

        // Configuración avanzada de la notificación con estilo personalizado
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle(title)
            .setContentText(summary)
            .setSubText(subText)
            .setColor(Color.parseColor("#1E3A8A")) // Color institucional azul AlertaUNI
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(summary)
                    .setBigContentTitle(title)
                    .setSummaryText(subText)
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)

        // Si el anuncio tiene ID de post, añadimos un botón de acción directa "Ver anuncio"
        if (postId != null && postId > 0) {
            val actionIntent = createAnnouncementPendingIntent(context, postId, courseCode, notificationId + 1000)
            val action = NotificationCompat.Action.Builder(
                R.drawable.ic_notification,
                "Ver anuncio",
                actionIntent
            ).build()
            builder.addAction(action)
        }

        manager.notify(notificationId, builder.build())
    }
}
