package com.erns.alertauni

import com.erns.alertauni.common.CommentMerge
import com.erns.alertauni.data.model.CommentEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class CommentMergeTest {
    private fun c(id: Int, text: String, mine: Boolean, date: String = "10/12/2026 22:36") =
        CommentEntity(id, 14, if (mine) "Tú" else "Otro", text, "", mine, date)

    @Test fun reemplazaLaCopiaLocalPorLaDelServidor() {
        val current = listOf(c(5, "hola", false), c(0, "gracias", true, "Ahora"))
        val remote = listOf(c(5, "hola", false), c(6, "gracias", true))
        val merged = CommentMerge.mergeRemote(current, remote)
        assertEquals(listOf(5, 6), merged.map { it.id })
        assertEquals(1, merged.count { it.content == "gracias" })
    }

    @Test fun agregaSoloLosNuevos() {
        val current = listOf(c(5, "hola", false))
        val merged = CommentMerge.mergeRemote(current, listOf(c(5, "hola", false), c(6, "nuevo", false)))
        assertEquals(listOf(5, 6), merged.map { it.id })
    }

    @Test fun sinNovedadesNoCambiaNada() {
        val current = listOf(c(5, "hola", false), c(0, "pendiente", true, "Ahora"))
        assertEquals(current, CommentMerge.mergeRemote(current, listOf(c(5, "hola", false))))
    }

    @Test fun dosComentariosPropiosIgualesSeReemplazanUnoPorUno() {
        val current = listOf(c(0, "ok", true, "Ahora"), c(0, "ok", true, "Ahora"))
        val merged = CommentMerge.mergeRemote(current, listOf(c(7, "ok", true)))
        assertEquals(listOf(0, 7), merged.map { it.id })
    }

    @Test fun noToqueComentariosAjenosConElMismoTexto() {
        val current = listOf(c(0, "ok", true, "Ahora"))
        val merged = CommentMerge.mergeRemote(current, listOf(c(8, "ok", false)))
        assertEquals(listOf(0, 8), merged.map { it.id })
    }
}
