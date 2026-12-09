package com.erns.alertauni.common

import com.erns.alertauni.data.model.PostEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Utilidades puras para el ordenamiento cronológico inverso y la fusión
 * incremental sin duplicados de los anuncios del muro.
 */
object PostOrdering {

    private val dateTimeFormatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.US),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
    )

    private val dateFormatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US),
        DateTimeFormatter.ISO_LOCAL_DATE
    )

    /**
     * Convierte la fecha del anuncio a epoch millis para comparar cronológicamente.
     * Soporta tanto el formato `dd/MM/yyyy` usado en UI/Edge Functions como ISO-8601.
     */
    fun parseTimestampMillis(dateText: String): Long {
        val raw = dateText.trim()
        if (raw.isEmpty()) return 0L

        runCatching { return Instant.parse(raw).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        runCatching {
            return LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }

        for (fmt in dateTimeFormatters) {
            runCatching {
                return LocalDateTime.parse(raw, fmt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }

        val datePart = raw.take(10)
        for (fmt in dateFormatters) {
            runCatching {
                return LocalDate.parse(datePart, fmt).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }

        return 0L
    }

    /**
     * Comparador cronológico inverso (más reciente primero).
     * Si dos anuncios comparten el mismo día (sin hora explícita), desempata por `id` descendente.
     */
    val newestFirstComparator: Comparator<PostEntity> =
        compareByDescending<PostEntity> { parseTimestampMillis(it.date) }
            .thenByDescending { it.id }

    fun sortNewestFirst(posts: List<PostEntity>): List<PostEntity> =
        posts.sortedWith(newestFirstComparator)

    fun sortOldestFirst(posts: List<PostEntity>): List<PostEntity> =
        posts.sortedWith(newestFirstComparator.reversed())

    /**
     * Incorpora un anuncio entrante a la lista actual sin duplicados (clave `id`)
     * y manteniendo el orden cronológico inverso.
     */
    fun mergeAnnouncement(current: List<PostEntity>, incoming: PostEntity): List<PostEntity> {
        val withoutDuplicate = current.filterNot { it.id == incoming.id }
        return (listOf(incoming) + withoutDuplicate).sortedWith(newestFirstComparator)
    }

    /**
     * Fusiona una colección de anuncios preservando los elementos más recientes
     * y evitando duplicados por `id`.
     */
    fun mergeAll(current: List<PostEntity>, incoming: List<PostEntity>): List<PostEntity> {
        val byId = LinkedHashMap<Int, PostEntity>(current.size + incoming.size)
        current.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return byId.values.sortedWith(newestFirstComparator)
    }
}
