package com.unsa.idnp.incorporacion.data

import android.content.Context
import java.util.UUID

/**
 * Ajustes locales del dispositivo: dirección del servidor y un identificador anónimo del
 * estudiante (el prototipo no tiene login; el servidor lo usa para saber quién ya está inscrito).
 */
class ServerSettings(context: Context) {
    private val prefs = context.getSharedPreferences("incorporacion", Context.MODE_PRIVATE)

    /** Por defecto, el PC anfitrión visto desde el emulador de Android. */
    var baseUrl: String
        get() = prefs.getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_URL, normalize(value)).apply()

    val studentId: String
        get() = prefs.getString(KEY_STUDENT, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_STUDENT, it).apply()
        }

    companion object {
        const val DEFAULT_URL = "http://10.0.2.2:8080"
        private const val KEY_URL = "server_url"
        private const val KEY_STUDENT = "student_id"

        fun normalize(raw: String): String {
            val t = raw.trim().trimEnd('/')
            return if (t.startsWith("http://") || t.startsWith("https://")) t else "http://$t"
        }
    }
}
