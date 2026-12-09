package com.erns.alertauni.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSummaryFormatterTest {

    @Test
    fun `formatTitle prepends course code only when missing`() {
        assertEquals("[1703121] Cambio de aula", NotificationSummaryFormatter.formatTitle("Cambio de aula", "1703121"))
        assertEquals("Aviso 1703121 urgente", NotificationSummaryFormatter.formatTitle("Aviso 1703121 urgente", "1703121"))
        assertEquals("[1703121] Nuevo anuncio", NotificationSummaryFormatter.formatTitle("  ", "1703121"))
    }

    @Test
    fun `formatBriefSummary strips attachments and urls and truncates long content`() {
        val fullAnnouncement = "Por mantenimiento del auditorio, la exposición final del proyecto se realizará " +
            "en el aula B-204. [adjunto: rubrica_final.pdf] Revisar https://unsa.edu.pe/aula/archivo.pdf antes del viernes."

        val summary = NotificationSummaryFormatter.formatBriefSummary(fullAnnouncement)

        assertTrue(summary.length <= NotificationSummaryFormatter.MAX_SUMMARY_LENGTH)
        assertFalse(summary.contains("https://"))
        assertFalse(summary.contains("rubrica_final.pdf"))
        assertTrue(summary.endsWith("…"))
    }

    @Test
    fun `formatBriefSummary uses fallback when content only had attachments`() {
        val onlyAttachment = "[archivo: guia.pdf] https://storage.example.com/guia.pdf"
        val summary = NotificationSummaryFormatter.formatBriefSummary(onlyAttachment)
        assertEquals("Tienes un nuevo anuncio disponible. Toca para abrir.", summary)
    }

    @Test
    fun `extractPostId supports postId and post_id keys`() {
        assertEquals(42, NotificationSummaryFormatter.extractPostId(mapOf("postId" to "42")))
        assertEquals(15, NotificationSummaryFormatter.extractPostId(mapOf("post_id" to "15")))
        assertNull(NotificationSummaryFormatter.extractPostId(mapOf("post_id" to "abc")))
    }

    @Test
    fun `parsePayload extracts title, summary, course and postId cleanly`() {
        val parsed = NotificationSummaryFormatter.parsePayload(
            notificationTitle = null,
            notificationBody = null,
            data = mapOf(
                "post_id" to "7",
                "cursoId" to "1703133",
                "title" to "Examen parcial",
                "summary" to "El examen será en el laboratorio 2 a las 10:00.",
                "notificationId" to "99"
            ),
            fallbackTimestamp = "2026-12-09 09:20"
        )

        assertEquals(7, parsed.postId)
        assertEquals("1703133", parsed.courseCode)
        assertEquals("[1703133] Examen parcial", parsed.title)
        assertEquals("El examen será en el laboratorio 2 a las 10:00.", parsed.briefSummary)
        assertEquals("2026-12-09 09:20", parsed.timestamp)
        assertEquals(99L, parsed.remoteNotificationId)
    }
}
