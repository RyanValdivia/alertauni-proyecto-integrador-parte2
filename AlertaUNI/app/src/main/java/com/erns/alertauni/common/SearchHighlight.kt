package com.erns.alertauni.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import java.text.Normalizer

/**
 * Rango de coincidencia en índices del texto original ([start] inclusive, [endExclusive] exclusivo).
 */
internal data class MatchSpan(
    val start: Int,
    val endExclusive: Int
)

private data class NormalizedTextMap(
    val normalized: String,
    val origStartIndices: IntArray,
    val origEndIndices: IntArray
)

private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
private val WHITESPACE_COLLAPSE_REGEX = Regex("[\\r\\n\\t]+")

internal fun normalizeSearchTerm(text: String): String {
    if (text.isEmpty()) return ""
    return Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS_REGEX, "")
        .lowercase()
}

private fun buildNormalizedTextMap(original: String): NormalizedTextMap {
    if (original.isEmpty()) {
        return NormalizedTextMap("", IntArray(0), IntArray(0))
    }
    val sb = StringBuilder(original.length)
    val starts = ArrayList<Int>(original.length)
    val ends = ArrayList<Int>(original.length)

    for (i in original.indices) {
        val normChar = normalizeSearchTerm(original[i].toString())
        if (normChar.isEmpty()) {
            // Marca diacrítica combinante: extiende el fin del carácter base anterior.
            if (ends.isNotEmpty()) {
                ends[ends.lastIndex] = i + 1
            }
        } else {
            for (c in normChar) {
                sb.append(c)
                starts.add(i)
                ends.add(i + 1)
            }
        }
    }

    return NormalizedTextMap(
        normalized = sb.toString(),
        origStartIndices = starts.toIntArray(),
        origEndIndices = ends.toIntArray()
    )
}

/**
 * Encuentra todas las coincidencias no solapadas de [query] dentro de [text],
 * ignorando mayúsculas/minúsculas y tildes, devolviendo índices exactos en [text].
 */
internal fun findMatchSpans(text: String, query: String): List<MatchSpan> {
    val normQuery = normalizeSearchTerm(query.trim())
    if (normQuery.isEmpty() || text.isEmpty()) return emptyList()

    val map = buildNormalizedTextMap(text)
    if (map.normalized.length < normQuery.length) return emptyList()

    val spans = mutableListOf<MatchSpan>()
    var searchFrom = 0
    while (searchFrom <= map.normalized.length - normQuery.length) {
        val idx = map.normalized.indexOf(normQuery, startIndex = searchFrom)
        if (idx < 0) break
        val lastNormIdx = idx + normQuery.length - 1
        spans.add(
            MatchSpan(
                start = map.origStartIndices[idx],
                endExclusive = map.origEndIndices[lastNormIdx]
            )
        )
        searchFrom = idx + normQuery.length
    }
    return spans
}

internal fun buildHighlightedText(
    text: String,
    spans: List<MatchSpan>,
    highlightStyle: SpanStyle
): AnnotatedString {
    if (text.isEmpty() || spans.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        for (span in spans) {
            val start = span.start.coerceIn(0, text.length)
            val end = span.endExclusive.coerceIn(start, text.length)
            if (start < end) {
                addStyle(highlightStyle, start = start, end = end)
            }
        }
    }
}

internal fun buildHighlightedText(
    text: String,
    query: String,
    highlightStyle: SpanStyle
): AnnotatedString {
    if (query.isBlank() || text.isEmpty()) return AnnotatedString(text)
    val spans = findMatchSpans(text, query)
    return buildHighlightedText(text, spans, highlightStyle)
}

/**
 * Indica si existen coincidencias en el texto pero ninguna queda completamente visible
 * dentro del límite [visibleEndExclusive] cuando el texto presenta desbordamiento visual.
 */
internal fun hasHiddenMatch(
    spans: List<MatchSpan>,
    visibleEndExclusive: Int?,
    hasVisualOverflow: Boolean
): Boolean {
    if (spans.isEmpty() || !hasVisualOverflow || visibleEndExclusive == null) return false
    return spans.none { it.endExclusive <= visibleEndExclusive }
}

/**
 * Extrae un fragmento contextual alrededor de la primera coincidencia de [query] en [text],
 * ajustado a límites de palabra cuando es posible y con elipsis si se recorta.
 */
internal fun extractContextualSnippet(
    text: String,
    query: String,
    contextCharsBefore: Int = 36,
    contextCharsAfter: Int = 56
): String? {
    val spans = findMatchSpans(text, query)
    val first = spans.firstOrNull() ?: return null

    var rawStart = (first.start - contextCharsBefore).coerceAtLeast(0)
    if (rawStart > 0) {
        val maxSnap = minOf(rawStart + 16, first.start)
        for (i in rawStart until maxSnap) {
            if (text[i].isWhitespace()) {
                rawStart = i + 1
                break
            }
        }
    }

    var rawEnd = (first.endExclusive + contextCharsAfter).coerceAtMost(text.length)
    if (rawEnd < text.length) {
        val minSnap = maxOf(first.endExclusive, rawEnd - 16)
        for (i in (rawEnd - 1) downTo minSnap) {
            if (text[i].isWhitespace()) {
                rawEnd = i
                break
            }
        }
    }

    val slice = text.substring(rawStart, rawEnd)
        .replace(WHITESPACE_COLLAPSE_REGEX, " ")
        .trim()
    if (slice.isEmpty()) return null

    val prefix = if (rawStart > 0) "…" else ""
    val suffix = if (rawEnd < text.length) "…" else ""
    return "$prefix$slice$suffix"
}
