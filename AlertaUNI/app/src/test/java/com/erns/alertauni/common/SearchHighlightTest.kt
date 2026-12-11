package com.erns.alertauni.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHighlightTest {

    private val testStyle = SpanStyle(
        background = Color(0xFFFFEDD5),
        color = Color(0xFF0F172A),
        fontWeight = FontWeight.Bold
    )

    @Test
    fun findMatchSpans_ignoresCaseAndAccents_andPreservesOriginalText() {
        val text = "Evaluación de Física y Programación"
        val annotated = buildHighlightedText(text, "evaluacion", testStyle)

        assertEquals(text, annotated.text)
        assertEquals(1, annotated.spanStyles.size)
        val span = annotated.spanStyles.first()
        assertEquals(0, span.start)
        assertEquals(10, span.end)
        assertEquals("Evaluación", annotated.text.substring(span.start, span.end))
    }

    @Test
    fun findMatchSpans_supportsMultipleOccurrencesAndCombiningMarks() {
        val text = "Practica\u0301 de práctica"
        val spans = findMatchSpans(text, "PRACTICA")

        assertEquals(2, spans.size)
        assertEquals("Practica\u0301", text.substring(spans[0].start, spans[0].endExclusive))
        assertEquals("práctica", text.substring(spans[1].start, spans[1].endExclusive))
    }

    @Test
    fun buildHighlightedText_blankQueryReturnsPlainAnnotatedString() {
        val text = "Aviso importante del curso"
        val annotated = buildHighlightedText(text, "   ", testStyle)

        assertEquals(text, annotated.text)
        assertTrue(annotated.spanStyles.isEmpty())
    }

    @Test
    fun hasHiddenMatch_detectsHiddenOrCutOffMatches() {
        val spans = listOf(MatchSpan(80, 90))

        assertFalse(hasHiddenMatch(spans, visibleEndExclusive = 100, hasVisualOverflow = false))
        assertFalse(hasHiddenMatch(spans, visibleEndExclusive = 90, hasVisualOverflow = true))
        assertTrue(hasHiddenMatch(spans, visibleEndExclusive = 85, hasVisualOverflow = true))
        assertTrue(hasHiddenMatch(spans, visibleEndExclusive = 60, hasVisualOverflow = true))
    }

    @Test
    fun hasHiddenMatch_falseWhenAtLeastOneMatchIsVisible() {
        val spans = listOf(MatchSpan(5, 12), MatchSpan(120, 127))

        assertFalse(hasHiddenMatch(spans, visibleEndExclusive = 70, hasVisualOverflow = true))
    }

    @Test
    fun extractContextualSnippet_extractsWindowWithEllipsisAndHighlights() {
        val longContent = "Estimados estudiantes, les recordamos que la próxima semana tendremos actividades académicas regulares. " +
            "Adicionalmente, el examen parcial de recuperación se realizará en el laboratorio 302 a las 10:00 AM.\nPor favor llegar puntual."

        val snippet = extractContextualSnippet(longContent, "recuperacion")
        assertNotNull(snippet)
        assertTrue(snippet!!.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertTrue(snippet.contains("recuperación"))
        assertFalse(snippet.contains("\n"))

        val highlighted = buildHighlightedText(snippet, "recuperacion", testStyle)
        assertEquals(1, highlighted.spanStyles.size)
        val span = highlighted.spanStyles.first()
        assertEquals("recuperación", highlighted.text.substring(span.start, span.end))
    }

    @Test
    fun extractContextualSnippet_returnsNullWhenNoMatch() {
        assertNull(extractContextualSnippet("Contenido cualquiera", "inexistente"))
    }
}
