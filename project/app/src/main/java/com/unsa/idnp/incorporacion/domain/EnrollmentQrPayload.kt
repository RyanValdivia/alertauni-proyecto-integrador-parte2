package com.unsa.idnp.incorporacion.domain

/**
 * Contenido del QR: `unsa-curso://enroll?s=<sessionId>&c=<CODIGO>`.
 * No incluye el secreto TOTP, solo el código vigente, por eso una captura
 * del QR deja de servir al rotar.
 */
data class EnrollmentQrPayload(val sessionId: String, val code: String) {

    fun encode(): String = "$PREFIX?s=$sessionId&c=$code"

    companion object {
        private const val PREFIX = "unsa-curso://enroll"

        /** null si el texto no es un QR de inscripción de esta app. */
        fun parse(raw: String): EnrollmentQrPayload? {
            val text = raw.trim()
            if (!text.startsWith("$PREFIX?")) return null
            val params = text.substringAfter('?').split('&')
                .mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
                .toMap()
            val session = params["s"]?.takeIf { it.isNotBlank() } ?: return null
            val code = EnrollmentCodeGenerator.normalize(params["c"].orEmpty())
            if (code.length != EnrollmentCodeGenerator.CODE_LENGTH) return null
            return EnrollmentQrPayload(session, code)
        }
    }
}
