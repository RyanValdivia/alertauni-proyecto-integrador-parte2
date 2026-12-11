package com.erns.alertauni

import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.screen.proposal.applyCriteria
import org.junit.Assert.assertEquals
import org.junit.Test

class ArchivedFilterTest {
    private fun post(id: Int, isPrivate: Boolean = false, archived: Boolean = false) = PostEntity(
        id = id, authorName = "Docente", authorType = 1, courseCode = "QA", courseName = "Curso",
        title = "t$id", content = "c$id", allowComments = true, countComments = 0, isPrivate = isPrivate,
        date = "10/12/2026 22:00", archived = archived
    )

    private val posts = listOf(
        post(1), post(2, isPrivate = true), post(3, archived = true), post(4, isPrivate = true, archived = true)
    )

    private fun ids(vis: String) =
        applyCriteria(posts, "", "", vis, "recent", "", "").map { it.id }.sorted()

    @Test fun elMuroNormalOcultaLosArchivados() {
        assertEquals(listOf(1, 2), ids("all"))
    }

    @Test fun publicosYPrivadosTampocoMuestranArchivados() {
        assertEquals(listOf(1), ids("public"))
        assertEquals(listOf(2), ids("private"))
    }

    @Test fun archivadosMuestraSoloLosArchivados() {
        assertEquals(listOf(3, 4), ids("archived"))
    }

    @Test fun laBusquedaTambienRespetaElArchivado() {
        assertEquals(listOf(3), applyCriteria(posts, "t3", "", "archived", "recent", "", "").map { it.id })
        assertEquals(emptyList<Int>(), applyCriteria(posts, "t3", "", "all", "recent", "", "").map { it.id })
    }
}
