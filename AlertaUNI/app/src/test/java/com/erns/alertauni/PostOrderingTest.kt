package com.erns.alertauni

import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.data.model.PostEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PostOrderingTest {

    private fun post(id: Int, date: String, title: String = "Post $id") = PostEntity(
        id = id,
        authorName = "Docente",
        authorType = 1,
        courseCode = "1703133",
        courseName = "IDNP",
        title = title,
        content = "Contenido $id",
        allowComments = true,
        countComments = 0,
        isPrivate = false,
        date = date
    )

    @Test
    fun sortNewestFirst_ordersByDateDescending_andTieBreaksByIdDescending() {
        val input = listOf(
            post(1, "20/09/2026"),
            post(4, "25/09/2026"),
            post(2, "30/09/2026"),
            post(5, "25/09/2026")
        )

        val sorted = PostOrdering.sortNewestFirst(input)

        assertEquals(listOf(2, 5, 4, 1), sorted.map { it.id })
    }

    @Test
    fun mergeAnnouncement_insertsNewPostAtTopWithoutDuplicating() {
        val current = PostOrdering.sortNewestFirst(
            listOf(
                post(1, "20/09/2026"),
                post(2, "25/09/2026")
            )
        )

        val incoming = post(3, "30/09/2026", "Nuevo anuncio")
        val updated = PostOrdering.mergeAnnouncement(current, incoming)

        assertEquals(listOf(3, 2, 1), updated.map { it.id })
        assertEquals("Nuevo anuncio", updated.first().title)
    }

    @Test
    fun mergeAnnouncement_avoidsDuplicatesWhenSameIdArrivesTwice() {
        val current = listOf(
            post(2, "25/09/2026", "Original"),
            post(1, "20/09/2026", "Anterior")
        )

        val duplicateEvent = post(2, "25/09/2026", "Actualizado")
        val updated = PostOrdering.mergeAnnouncement(current, duplicateEvent)

        assertEquals(2, updated.size)
        assertEquals(listOf(2, 1), updated.map { it.id })
        assertEquals("Actualizado", updated.first().title)
    }

    @Test
    fun sortNewestFirst_supportsIsoTimestamps() {
        val input = listOf(
            post(10, "2026-09-29T10:00:00Z"),
            post(11, "2026-09-30T08:30:00Z"),
            post(12, "2026-09-30T14:15:00Z")
        )

        val sorted = PostOrdering.sortNewestFirst(input)

        assertEquals(listOf(12, 11, 10), sorted.map { it.id })
    }
}
