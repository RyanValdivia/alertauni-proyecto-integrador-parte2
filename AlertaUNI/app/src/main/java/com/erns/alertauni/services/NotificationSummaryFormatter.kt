package com.erns.alertauni.services

import org.json.JSONObject

/** Datos mínimos extraídos de una notificación push FCM sin adjuntos ni cuerpo completo. */
data class ParsedAnnouncementPush(
    val postId: Int?,
    val courseCode: String,
    val title: String,
    val briefSummary: String,
    val timestamp: String,
    val remoteNotificationId: Long?
)

/**
 * Formatea y acota título y resumen breve de notificaciones de anuncios.
 * Garantiza que nunca se muestre ni propague contenido completo ni referencias a adjuntos.
 */
object NotificationSummaryFormatter {

    const val MAX_SUMMARY_LENGTH = 110
    private val URL_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
    private val ATTACHMENT_TAG_REGEX = Regex("\\[(adjunto|archivo|imagen|pdf|video|audio)[^\\]]*]", RegexOption.IGNORE_CASE)
    private val MULTISPACE_REGEX = Regex("\\s+")

    // Construye un título corto anteponiendo el código de curso si no está incluido
    fun formatTitle(rawTitle: String?, courseCode: String = ""): String {
        val cleanTitle = rawTitle.orEmpty().replace(MULTISPACE_REGEX, " ").trim()
        val cleanCourse = courseCode.trim()
        val baseTitle = cleanTitle.ifBlank { "Nuevo anuncio" }
        return if (cleanCourse.isNotEmpty() && !baseTitle.contains(cleanCourse, ignoreCase = true)) {
            "[$cleanCourse] $baseTitle"
        } else {
            baseTitle
        }
    }

    // Genera un resumen breve eliminando URLs/etiquetas de adjuntos y recortando al límite máximo
    fun formatBriefSummary(rawContent: String?, maxLength: Int = MAX_SUMMARY_LENGTH): String {
        val sanitized = rawContent.orEmpty()
            .replace(ATTACHMENT_TAG_REGEX, " ")
            .replace(URL_REGEX, " ")
            .replace(MULTISPACE_REGEX, " ")
            .trim()
        if (sanitized.isEmpty()) return "Tienes un nuevo anuncio disponible. Toca para abrir."
        if (sanitized.length <= maxLength) return sanitized
        val cut = sanitized.take(maxLength - 1)
        val lastSpace = cut.lastIndexOf(' ')
        val trimmed = if (lastSpace > maxLength / 2) cut.substring(0, lastSpace) else cut
        return "${trimmed.trimEnd('.', ',', ';', ':')}…"
    }

    // Extrae el identificador del anuncio desde el mapa data de FCM
    fun extractPostId(data: Map<String, String>): Int? {
        return (data["postId"] ?: data["post_id"] ?: data["id"])?.toIntOrNull()
    }

    // Parsea el payload FCM (campos directos o JSON legado) priorizando título y resumen breve
    fun parsePayload(
        notificationTitle: String?,
        notificationBody: String?,
        data: Map<String, String>,
        fallbackTimestamp: String
    ): ParsedAnnouncementPush {
        var courseCode = data["cursoId"] ?: data["courseCode"] ?: data["course_code"] ?: ""
        var postId = extractPostId(data)
        var fecha = data["fechahora"] ?: data["created_at"] ?: ""
        var rawTitle = notificationTitle ?: data["title"] ?: data["titulo"]
        var rawSummary = data["summary"] ?: data["resumen"] ?: notificationBody ?: data["body"] ?: data["mensaje"] ?: ""

        val trimmedBody = rawSummary.trim()
        if (trimmedBody.startsWith("{")) {
            runCatching {
                val json = JSONObject(trimmedBody)
                if (json.has("summary")) rawSummary = json.optString("summary", rawSummary)
                else if (json.has("mensaje")) rawSummary = json.optString("mensaje", rawSummary)
                if (json.has("title")) rawTitle = json.optString("title", rawTitle ?: "")
                if (json.has("fechahora")) fecha = json.optString("fechahora", fecha)
                if (json.has("cursoId")) courseCode = json.optString("cursoId", courseCode)
                if (postId == null && json.has("postId")) postId = json.optInt("postId").takeIf { it > 0 }
                if (postId == null && json.has("post_id")) postId = json.optInt("post_id").takeIf { it > 0 }
            }
        }

        return ParsedAnnouncementPush(
            postId = postId,
            courseCode = courseCode.trim(),
            title = formatTitle(rawTitle, courseCode),
            briefSummary = formatBriefSummary(rawSummary),
            timestamp = fecha.ifBlank { fallbackTimestamp },
            remoteNotificationId = data["notificationId"]?.toLongOrNull()
        )
    }
}
